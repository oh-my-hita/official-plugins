#!/usr/bin/env python3
"""
根据变更文件路径列表或 Git diff，计算需要增量构建与发版的插件 Matrix JSON（`{"include": [...]}`）。

规则：
- 改动位于 `core/<slug>/` 或 `ui/<slug>/` -> 仅触发对应插件；
- 改动 `gradle/official-dex-plugin.gradle` -> 触发全部 `dex` 插件；
- 改动 `gradle/official-ui-plugin.gradle` -> 触发全部 `ui` 插件；
- 改动 `gradle/official-ui-test.gradle` 或 `libs/ui-test-harness/` -> 仅触发已接入离线 UI 测试脚手架的 `ui` 插件；
- 改动 `libs/next-design/` -> 仅触发 `ui-next-*` 原创整合包 UI 插件（不触发既有复刻插件）；
- 改动根级 `build.gradle` / `gradle.properties` -> 触发全部插件；
- 改动 `settings.gradle` / `catalog/plugins-manifest.json` / 文档 -> 由脚手架与共享库构建校验，不盲目重编全量既有插件；
- 支持 `--only <slug>` 手动点发单个插件；
- 仅改动文档或无关文件 -> 输出空 Matrix `{"include": []}`。
"""

from __future__ import annotations

import argparse
import json
import os
import subprocess
import sys
from typing import Any, Dict, List, Optional, Sequence


REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_MANIFEST = os.path.join(
    REPO_ROOT,
    "catalog",
    "plugins-manifest.json",
)


def load_plugins(manifest_path: str = DEFAULT_MANIFEST) -> List[Dict[str, Any]]:
    with open(manifest_path, "r", encoding="utf-8") as fp:
        return json.load(fp).get("plugins", [])


def uses_ui_test_scaffold(plugin: Dict[str, Any], repo_root: str = REPO_ROOT) -> bool:
    if plugin.get("type") != "ui":
        return False
    plugin_dir = os.path.join(repo_root, plugin["dir"])
    for candidate in (
        os.path.join(plugin_dir, "ui-plugin", "build.gradle"),
        os.path.join(plugin_dir, "build.gradle"),
    ):
        if os.path.isfile(candidate):
            with open(candidate, "r", encoding="utf-8") as fp:
                content = fp.read()
            if "official-ui-test.gradle" in content or ":ui-test-harness" in content:
                return True
    return False


def detect_changed_plugins(
    changed_files: Sequence[str],
    plugins: Sequence[Dict[str, Any]],
    only_slug: Optional[str] = None,
    repo_root: str = REPO_ROOT,
) -> List[Dict[str, Any]]:
    if only_slug:
        wanted = {s.strip() for s in only_slug.split(",") if s.strip()}
        matched = [p for p in plugins if p["slug"] in wanted]
        if not matched:
            raise ValueError(f"未在清单中找到插件: {only_slug}")
        return matched

    norm_files = [f.replace("\\", "/").lstrip("./") for f in changed_files if f.strip()]
    trigger_all = any(
        f in {"build.gradle", "gradle.properties"}
        for f in norm_files
    )
    if trigger_all:
        return list(plugins)

    trigger_all_dex = "gradle/official-dex-plugin.gradle" in norm_files
    trigger_all_ui = "gradle/official-ui-plugin.gradle" in norm_files
    trigger_ui_test_consumers = (
        "gradle/official-ui-test.gradle" in norm_files
        or any(f.startswith("libs/ui-test-harness/") for f in norm_files)
    )
    trigger_next_ui = any(f.startswith("libs/next-design/") for f in norm_files)

    selected: List[Dict[str, Any]] = []
    seen = set()
    for p in plugins:
        prefix = p["dir"].rstrip("/") + "/"
        is_next_ui = p["type"] == "ui" and p["slug"].startswith("ui-next-")
        hit = (
            (trigger_all_dex and p["type"] == "dex")
            or (trigger_all_ui and p["type"] == "ui")
            or (trigger_ui_test_consumers and uses_ui_test_scaffold(p, repo_root=repo_root))
            or (trigger_next_ui and is_next_ui)
            or any(f.startswith(prefix) for f in norm_files)
        )
        if hit and p["slug"] not in seen:
            seen.add(p["slug"])
            selected.append(p)
    return selected


def to_github_matrix(selected: Sequence[Dict[str, Any]]) -> Dict[str, List[Dict[str, Any]]]:
    items = []
    for p in selected:
        items.append({
            "slug": p["slug"],
            "dir": p["dir"],
            "gradleProject": p["gradleProject"],
            "type": p["type"],
            "gradleDistTask": p["gradleDistTask"],
            "artifactExt": p["artifactExt"],
            "id": p["id"],
        })
    return {"include": items}


def git_changed_files(base: str, head: str) -> List[str]:
    out = subprocess.check_output(["git", "diff", "--name-only", f"{base}...{head}"], text=True)
    return [ln.strip() for ln in out.splitlines() if ln.strip()]


def main() -> int:
    parser = argparse.ArgumentParser(description="Detect changed plugins for incremental Monorepo CI")
    parser.add_argument("--manifest", default=DEFAULT_MANIFEST)
    parser.add_argument("--base", help="Base git ref/SHA")
    parser.add_argument("--head", default="HEAD", help="Head git ref/SHA")
    parser.add_argument("--files", nargs="*", help="Explicit list of changed relative file paths")
    parser.add_argument("--only", help="Explicit comma-separated plugin slugs (workflow_dispatch)")
    args = parser.parse_args()

    plugins = load_plugins(args.manifest)
    if args.only:
        selected = detect_changed_plugins([], plugins, only_slug=args.only)
    elif args.files is not None:
        selected = detect_changed_plugins(args.files, plugins)
    elif args.base:
        files = git_changed_files(args.base, args.head)
        selected = detect_changed_plugins(files, plugins)
    else:
        selected = []

    print(json.dumps(to_github_matrix(selected), ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
