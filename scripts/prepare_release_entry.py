#!/usr/bin/env python3
"""
校验插件清单 v2（含 9.4 节 `dependencies` -> `requiresApi >= 15` 门禁），
计算 `.dex` / `.apk` / `.jar` 产物的真实 `sha256` 与 `size`，并生成双写（v1 + v2 兼容）的
`oh-my-hita/registry` 分片清单（`manifests/{dex,ui,desktop}/<id>.json`）与历史版本合并逻辑。
"""

from __future__ import annotations

import argparse
import hashlib
import json
import sys
from pathlib import Path
from typing import Any, Dict, List, Optional, Sequence

VALID_PLUGIN_TYPES = ("dex", "ui", "jar")
SHARD_CHANNEL_MAP = {
    "dex": "dex",
    "ui": "ui",
    "jar": "desktop",
}
INDEX_BUCKET_MAP = {
    "dex": "plugins",
    "ui": "uiPlugins",
    "jar": "desktopPlugins",
}
VALID_TRUST_TIERS = ("official", "verified", "community")
DEFAULT_OFFICIAL_REPO_URL = "https://github.com/oh-my-hita/official-plugins"
OPTIONAL_PASSTHROUGH_FIELDS = ("description", "author", "tags", "homepage", "license")


def shard_rel_path(plugin_type: str, plugin_id: str) -> str:
    """将插件类型与 ID 映射为 oh-my-hita/registry 分片清单相对路径。"""
    if plugin_type not in SHARD_CHANNEL_MAP:
        raise ValueError(f"不支持的插件类型: {plugin_type!r}（仅支持 {', '.join(VALID_PLUGIN_TYPES)}）")
    if (
        not isinstance(plugin_id, str)
        or not plugin_id.strip()
        or "/" in plugin_id
        or "\\" in plugin_id
        or ".." in plugin_id
        or any(ch.isspace() for ch in plugin_id)
    ):
        raise ValueError(f"非法插件 ID（不可为空或包含路径分隔符/空白）: {plugin_id!r}")
    channel = SHARD_CHANNEL_MAP[plugin_type]
    return f"manifests/{channel}/{plugin_id}.json"


def validate_v2_manifest(manifest: Dict[str, Any]) -> List[str]:
    errors: List[str] = []
    if manifest.get("schema") != 2:
        errors.append(f"schema 必须为 2，实际为 {manifest.get('schema')!r}")

    plugin_type = manifest.get("type")
    if plugin_type not in VALID_PLUGIN_TYPES:
        errors.append(f"type 必须为 {' / '.join(VALID_PLUGIN_TYPES)}，实际为 {plugin_type!r}")

    for field in ("id", "name", "version", "entryClass"):
        val = manifest.get(field)
        if not isinstance(val, str) or not val.strip():
            errors.append(f"缺少必填非空字符串字段: {field}")

    plugin_id = manifest.get("id")
    if isinstance(plugin_id, str) and plugin_id.strip():
        if "/" in plugin_id or "\\" in plugin_id or ".." in plugin_id or any(ch.isspace() for ch in plugin_id):
            errors.append(f"id 不得包含路径分隔符或空白字符: {plugin_id!r}")

    requires_api = manifest.get("requiresApi")
    if not isinstance(requires_api, int) or isinstance(requires_api, bool) or requires_api < 1:
        errors.append(f"requiresApi 必须为正整数，实际为 {requires_api!r}")

    if plugin_type == "ui":
        compose_ver = manifest.get("composeVersion")
        if not isinstance(compose_ver, str) or not compose_ver.strip():
            errors.append("ui 插件缺少 composeVersion 字段")

    deps = manifest.get("dependencies") or []
    if not isinstance(deps, list):
        errors.append("dependencies 必须是数组")
        deps = []

    if isinstance(requires_api, int) and not isinstance(requires_api, bool):
        if deps and requires_api < 15:
            errors.append(f"第 9.4 节门禁违约：声明 dependencies 时 requiresApi >= 15 才能通过（当前 {requires_api}）")

    provides = manifest.get("provides")
    if provides is not None:
        if not isinstance(provides, list) or not all(isinstance(item, str) and item.strip() for item in provides):
            errors.append("provides 必须是非空字符串数组")

    return errors


def compute_sha256_and_size(artifact_path: Path) -> Dict[str, Any]:
    if not artifact_path.is_file():
        raise FileNotFoundError(f"找不到构建产物: {artifact_path}")
    h = hashlib.sha256()
    size = 0
    with open(artifact_path, "rb") as fp:
        while True:
            chunk = fp.read(64 * 1024)
            if not chunk:
                break
            h.update(chunk)
            size += len(chunk)
    return {"sha256": h.hexdigest(), "size": size}


def resolve_repo_url(
    manifest: Dict[str, Any],
    trust_tier: str,
    repo_url: Optional[str] = None,
) -> str:
    if trust_tier not in VALID_TRUST_TIERS:
        raise ValueError(f"无效的 trustTier: {trust_tier!r}（仅支持 {', '.join(VALID_TRUST_TIERS)}）")

    raw_repo = repo_url if repo_url is not None else manifest.get("repo")
    resolved = raw_repo.strip() if isinstance(raw_repo, str) else ""
    if not resolved and trust_tier == "official":
        resolved = DEFAULT_OFFICIAL_REPO_URL

    if not resolved or not resolved.startswith("https://"):
        raise ValueError(
            f"trustTier={trust_tier!r} 必须提供有效的 https:// 源码仓库 URL（请传入 --repo-url 或在 plugin.json 中设置 repo）"
        )
    return resolved


def validate_trust_tier_rules(manifest: Dict[str, Any], trust_tier: str) -> List[str]:
    errors: List[str] = []
    if trust_tier not in VALID_TRUST_TIERS:
        errors.append(f"无效的 trustTier: {trust_tier!r}")
        return errors

    if trust_tier == "community":
        declared: List[str] = []
        for key in ("provides", "capabilities"):
            vals = manifest.get(key)
            if isinstance(vals, list):
                declared.extend(v for v in vals if isinstance(v, str))
        reserved = sorted({cap for cap in declared if cap.startswith("hita.")})
        if reserved:
            errors.append(
                f"community 插件禁止声明保留命名空间能力（hita.*）: {', '.join(reserved)}；"
                "请使用自定义命名空间，或申请 verified 信任等级"
            )
    return errors


def build_version_record(
    manifest: Dict[str, Any],
    sha256: str,
    size: int,
    download_url: str,
) -> Dict[str, Any]:
    requires_api = manifest["requiresApi"]
    min_sdk = (manifest.get("platform") or {}).get("minSdk", 23)
    record: Dict[str, Any] = {
        "schema": 2,
        "id": manifest["id"],
        "type": manifest["type"],
        "version": manifest["version"],
        "requiresApi": requires_api,
        "apiVersion": requires_api,
        "minHostApi": requires_api,
        "minSdk": min_sdk,
        "entryClass": manifest["entryClass"],
        "provides": manifest.get("provides", []),
        "dependencies": manifest.get("dependencies", []),
        "permissions": manifest.get("permissions", []),
        "url": download_url,
        "sha256": sha256,
        "size": size,
        "artifact": {
            "url": download_url,
            "sha256": sha256,
            "size": size,
        },
        "yanked": False,
    }
    if manifest["type"] == "ui":
        record["composeVersion"] = manifest["composeVersion"]
        record["capabilities"] = manifest.get("provides", [])
    return record


def build_registry_entry(
    manifest: Dict[str, Any],
    artifact_path: Path,
    download_url: str,
    trust_tier: str = "official",
    repo_url: Optional[str] = None,
) -> Dict[str, Any]:
    errors = validate_v2_manifest(manifest)
    errors.extend(validate_trust_tier_rules(manifest, trust_tier))
    if errors:
        raise ValueError("清单校验失败：\n- " + "\n- ".join(errors))

    resolved_repo = resolve_repo_url(manifest, trust_tier, repo_url)
    meta = compute_sha256_and_size(artifact_path)
    ver = build_version_record(manifest, meta["sha256"], meta["size"], download_url)

    entry: Dict[str, Any] = {
        "schema": 2,
        "id": manifest["id"],
        "type": manifest["type"],
        "name": manifest["name"],
        "version": manifest["version"],
        "trustTier": trust_tier,
        "repo": resolved_repo,
        "requiresApi": manifest["requiresApi"],
        "apiVersion": manifest["requiresApi"],
        "minHostApi": manifest["requiresApi"],
        "minSdk": ver["minSdk"],
        "entryClass": manifest["entryClass"],
        "provides": ver["provides"],
        "dependencies": ver["dependencies"],
        "permissions": ver["permissions"],
        "url": download_url,
        "sha256": meta["sha256"],
        "size": meta["size"],
        "artifact": ver["artifact"],
        "yanked": False,
        "versions": [ver],
    }
    if manifest["type"] == "ui":
        entry["composeVersion"] = manifest["composeVersion"]
        entry["capabilities"] = ver["provides"]

    for field in OPTIONAL_PASSTHROUGH_FIELDS:
        val = manifest.get(field)
        if val is not None and val != "" and val != []:
            entry[field] = val

    return entry


def merge_shard_entry(
    existing_shard: Optional[Dict[str, Any]],
    new_entry: Dict[str, Any],
) -> Dict[str, Any]:
    """将单个插件新版本条目幂等合并到其分片清单，保留历史 versions[] 与已有元数据字段。"""
    if existing_shard is None:
        result = dict(new_entry)
        result["versions"] = list(new_entry.get("versions", []))
        return result

    existing_id = existing_shard.get("id")
    if existing_id is not None and existing_id != new_entry["id"]:
        raise ValueError(f"分片 ID 不匹配：已有 {existing_id!r}，待合并 {new_entry['id']!r}")

    new_version = new_entry["version"]
    new_ver_record = new_entry["versions"][0]
    merged = dict(existing_shard)
    merged.update(new_entry)
    history = [v for v in existing_shard.get("versions", []) if v.get("version") != new_version]
    merged["versions"] = [new_ver_record] + history
    return merged


def write_shard_file(registry_root: Path, new_entry: Dict[str, Any]) -> Path:
    """将条目写入 `<registry_root>/manifests/<channel>/<id>.json`，若已存在则保留历史版本合并。"""
    rel_path = shard_rel_path(new_entry["type"], new_entry["id"])
    target = registry_root / rel_path
    existing: Optional[Dict[str, Any]] = None
    if target.is_file():
        existing = json.loads(target.read_text(encoding="utf-8"))
    merged = merge_shard_entry(existing, new_entry)
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(merged, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return target


def merge_into_registry_index(index_data: Dict[str, Any], new_entry: Dict[str, Any]) -> Dict[str, Any]:
    """把单个插件新版本条目幂等合并到 registry/index.json，保留历史 versions[] 记录。"""
    bucket_key = INDEX_BUCKET_MAP[new_entry["type"]]
    bucket: List[Dict[str, Any]] = list(index_data.get(bucket_key, []))

    replaced = False
    updated_bucket: List[Dict[str, Any]] = []
    for old in bucket:
        if old.get("id") != new_entry["id"]:
            updated_bucket.append(old)
            continue
        replaced = True
        updated_bucket.append(merge_shard_entry(old, new_entry))

    if not replaced:
        updated_bucket.append(new_entry)

    updated_bucket.sort(key=lambda item: item.get("id", ""))
    result = dict(index_data)
    result[bucket_key] = updated_bucket
    return result


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="Validate v2 plugin.json and prepare sharded registry manifest entry")
    parser.add_argument("--manifest", required=True, help="Path to built plugin.json")
    parser.add_argument("--verify-only", action="store_true", help="Only validate plugin.json schema & v2 rules")
    parser.add_argument("--shard-path", action="store_true", help="Print relative shard path manifests/<channel>/<id>.json")
    parser.add_argument("--artifact", help="Path to built .dex, .apk, or .jar artifact")
    parser.add_argument("--download-url", help="Public GitHub Release download URL for artifact")
    parser.add_argument(
        "--trust-tier",
        choices=VALID_TRUST_TIERS,
        default="official",
        help="Registry trust tier (official | verified | community, default: official)",
    )
    parser.add_argument(
        "--repo-url",
        default=None,
        help=f"Public https:// source repository URL (defaults to {DEFAULT_OFFICIAL_REPO_URL} for official tier)",
    )
    parser.add_argument(
        "--write-shard-root",
        help="Registry root directory to write/merge manifests/<channel>/<id>.json (preserving versions[] history)",
    )
    parser.add_argument("--merge-index", help="Legacy: path to registry/index.json to update in place")
    args = parser.parse_args(argv)

    with open(args.manifest, "r", encoding="utf-8") as fp:
        manifest = json.load(fp)

    errors = validate_v2_manifest(manifest)
    if args.verify_only or args.shard_path:
        errors.extend(validate_trust_tier_rules(manifest, args.trust_tier))
    if errors:
        print("清单校验失败：\n- " + "\n- ".join(errors), file=sys.stderr)
        return 1

    if args.shard_path:
        print(shard_rel_path(manifest["type"], manifest["id"]))
        return 0

    if args.verify_only:
        print(
            f"MANIFEST_OK id={manifest['id']} type={manifest['type']} "
            f"version={manifest['version']} requiresApi={manifest['requiresApi']} "
            f"shard={shard_rel_path(manifest['type'], manifest['id'])}"
        )
        return 0

    if not args.artifact or not args.download_url:
        raise SystemExit("发布模式必须同时传入 --artifact 与 --download-url")

    entry = build_registry_entry(
        manifest,
        Path(args.artifact),
        args.download_url,
        trust_tier=args.trust_tier,
        repo_url=args.repo_url,
    )

    wrote_output = False
    if args.write_shard_root:
        target = write_shard_file(Path(args.write_shard_root), entry)
        rel = shard_rel_path(entry["type"], entry["id"])
        print(
            f"SHARD_WRITTEN path={rel} target={target} id={entry['id']} "
            f"version={entry['version']} trustTier={entry['trustTier']} sha256={entry['sha256'][:12]}..."
        )
        wrote_output = True

    if args.merge_index:
        index_path = Path(args.merge_index)
        with open(index_path, "r", encoding="utf-8") as fp:
            index_data = json.load(fp)
        merged = merge_into_registry_index(index_data, entry)
        with open(index_path, "w", encoding="utf-8") as fp:
            json.dump(merged, fp, ensure_ascii=False, indent=2)
            fp.write("\n")
        print(f"REGISTRY_MERGED id={entry['id']} version={entry['version']} sha256={entry['sha256'][:12]}...")
        wrote_output = True

    if not wrote_output:
        print(json.dumps(entry, ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
