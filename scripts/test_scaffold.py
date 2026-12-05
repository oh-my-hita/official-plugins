#!/usr/bin/env python3
"""
单元测试：验证 official-plugins Monorepo 脚手架的清单目录、增量检测、迁移脚本、
v2 清单校验（含 9.4 节 dependencies->requiresApi>=15 门禁）、trustTier/repo/分片路径映射、
sha256 计算、分片与索引历史版本合并，以及全部 GitHub Actions 工作流 YAML 解析。
"""

from __future__ import annotations

import json
import pathlib
import subprocess
import sys
import tempfile
import unittest
import yaml

SCAFFOLD_ROOT = pathlib.Path(__file__).resolve().parents[1]
SCRIPTS_DIR = SCAFFOLD_ROOT / "scripts"
if str(SCRIPTS_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPTS_DIR))

from detect_changed_plugins import detect_changed_plugins, load_plugins, to_github_matrix  # noqa: E402
from migrate_repos import archive_command, build_v2_manifest_from_catalog, select_plugins, subtree_commands  # noqa: E402
from prepare_release_entry import (  # noqa: E402
    DEFAULT_OFFICIAL_REPO_URL,
    build_registry_entry,
    merge_into_registry_index,
    merge_shard_entry,
    shard_rel_path,
    validate_v2_manifest,
    write_shard_file,
)


class ScaffoldTests(unittest.TestCase):
    def setUp(self) -> None:
        self.manifest_path = SCAFFOLD_ROOT / "catalog" / "plugins-manifest.json"
        self.plugins = load_plugins(str(self.manifest_path))

    def test_catalog_contains_all_official_plugins_with_valid_v2_gate(self) -> None:
        dex_plugins = [p for p in self.plugins if p["type"] == "dex"]
        ui_plugins = [p for p in self.plugins if p["type"] == "ui"]
        self.assertEqual(7, len(dex_plugins))
        self.assertEqual(31, len(ui_plugins))
        self.assertEqual(38, len({p["slug"] for p in self.plugins}))
        self.assertEqual(38, len({p["id"] for p in self.plugins}))

        for p in self.plugins:
            v2_doc = build_v2_manifest_from_catalog(p)
            self.assertEqual([], validate_v2_manifest(v2_doc), msg=f"Failed v2 validation for {p['slug']}")

        next_plugins = [p for p in self.plugins if p["slug"].startswith("ui-next-")]
        self.assertEqual(
            ["ui-next-today", "ui-next-timetable", "ui-next-study", "ui-next-todo", "ui-next-profile", "ui-next-life"],
            [p["slug"] for p in next_plugins],
        )
        for p in next_plugins:
            embedded_path = SCAFFOLD_ROOT / p["dir"] / "src" / "main" / "assets" / "plugin.json"
            self.assertTrue(embedded_path.is_file(), msg=f"Missing embedded plugin.json for {p['slug']}")
            embedded = json.loads(embedded_path.read_text(encoding="utf-8"))
            self.assertEqual([], validate_v2_manifest(embedded), msg=f"Invalid embedded plugin.json for {p['slug']}")
            self.assertEqual(p["id"], embedded["id"])
            self.assertEqual(p["entryClass"], embedded["entryClass"])
            self.assertEqual(15, embedded["requiresApi"])
            self.assertEqual(p["provides"], embedded["provides"])
            self.assertEqual(p["provides"], embedded["capabilities"])
            self.assertEqual(p["dependencies"], embedded["dependencies"])

    def test_detect_changed_plugins_incremental_and_shared_rules(self) -> None:
        # 仅改一个 UI 插件
        only_score = detect_changed_plugins(
            ["ui/ui-score/src/main/kotlin/ScoreScreen.kt"],
            self.plugins,
        )
        self.assertEqual(["ui-score"], [p["slug"] for p in only_score])

        # 仅改一个 core dex 插件
        only_eas = detect_changed_plugins(
            ["core/eas-core/src/main/kotlin/EasCorePlugin.kt"],
            self.plugins,
        )
        self.assertEqual(["eas-core"], [p["slug"] for p in only_eas])

        # 改共享 dex gradle -> 只触发 7 个 dex 插件
        shared_dex = detect_changed_plugins(["gradle/official-dex-plugin.gradle"], self.plugins)
        self.assertEqual(7, len(shared_dex))
        self.assertTrue(all(p["type"] == "dex" for p in shared_dex))

        # 改共享 ui gradle -> 只触发 31 个 ui 插件
        shared_ui = detect_changed_plugins(["gradle/official-ui-plugin.gradle"], self.plugins)
        self.assertEqual(31, len(shared_ui))
        self.assertTrue(all(p["type"] == "ui" for p in shared_ui))

        # 改文档 -> 返回空 matrix
        docs_only = detect_changed_plugins(["README.md", "docs/guide.md"], self.plugins)
        self.assertEqual({"include": []}, to_github_matrix(docs_only))

        # 改 settings.gradle 或 catalog/plugins-manifest.json -> 不触发全量既有插件无效重编
        settings_only = detect_changed_plugins(
            ["settings.gradle", "catalog/plugins-manifest.json"],
            self.plugins,
        )
        self.assertEqual([], settings_only)

        # 改 libs/next-design/** -> 仅触发 6 个 ui-next-* 插件，绝不触发既有复刻 ui-* 或 core/* 插件
        next_lib_hit = detect_changed_plugins(
            ["libs/next-design/src/main/java/com/stupidtree/hita/ui/next/design/NextTheme.kt"],
            self.plugins,
        )
        self.assertEqual(
            ["ui-next-today", "ui-next-timetable", "ui-next-study", "ui-next-todo", "ui-next-profile", "ui-next-life"],
            [p["slug"] for p in next_lib_hit],
        )

        # 改 gradle/official-ui-test.gradle 或 libs/ui-test-harness/** -> 仅触发已接入测试脚手架的 UI 插件
        ui_test_script_hit = detect_changed_plugins(
            ["gradle/official-ui-test.gradle"],
            self.plugins,
        )
        ui_test_harness_hit = detect_changed_plugins(
            ["libs/ui-test-harness/src/main/java/com/stupidtree/hita/ui/testing/FakePluginUiHost.kt"],
            self.plugins,
        )
        self.assertEqual(ui_test_script_hit, ui_test_harness_hit)
        self.assertTrue(len(ui_test_script_hit) >= 2)
        self.assertTrue(all(p["type"] == "ui" for p in ui_test_script_hit))
        hit_slugs = {p["slug"] for p in ui_test_script_hit}
        self.assertIn("ui-score", hit_slugs)
        self.assertIn("ui-next-today", hit_slugs)
        self.assertNotIn("eas-core", hit_slugs)

    def test_ui_test_scaffold_preserves_release_compile_only_isolation(self) -> None:
        ui_test_gradle = SCAFFOLD_ROOT / "gradle" / "official-ui-test.gradle"
        self.assertTrue(ui_test_gradle.is_file(), "Missing gradle/official-ui-test.gradle")
        text = ui_test_gradle.read_text(encoding="utf-8")
        self.assertIn("testImplementation project(':ui-test-harness')", text)
        self.assertIn("includeAndroidResources = true", text)
        for line in text.splitlines():
            stripped = line.strip()
            if stripped.startswith("//"):
                continue
            self.assertFalse(
                stripped.startswith("implementation ") or stripped.startswith("api "),
                msg=f"official-ui-test.gradle must never leak release dependency: {stripped}",
            )

        for p in self.plugins:
            if p["type"] != "ui":
                continue
            for rel in ("ui-plugin/build.gradle", "build.gradle"):
                build_file = SCAFFOLD_ROOT / p["dir"] / rel
                if not build_file.is_file():
                    continue
                for line in build_file.read_text(encoding="utf-8").splitlines():
                    stripped = line.strip()
                    if ":ui-test-harness" in stripped and not stripped.startswith("//"):
                        self.assertTrue(
                            stripped.startswith("testImplementation"),
                            msg=f"{build_file} must only depend on :ui-test-harness via testImplementation",
                        )

    def test_migrate_commands_and_only_filter(self) -> None:
        catalog = {"plugins": self.plugins}
        selected = select_plugins(catalog, "timetable-core,ui-mudpig")
        self.assertEqual(2, len(selected))
        self.assertEqual(
            [["git", "subtree", "add", "--prefix=core/timetable-core", "https://github.com/oh-my-hita/timetable-core.git", "main"]],
            subtree_commands(selected[0]),
        )
        self.assertEqual(
            ["gh", "repo", "archive", "oh-my-hita/ui-mudpig", "--yes"],
            archive_command(selected[1]),
        )

    def test_validate_v2_manifest_enforces_section_9_4_gate(self) -> None:
        bad_consumer = {
            "schema": 2,
            "id": "com.stupidtree.hita.ui.score",
            "type": "ui",
            "name": "成绩分析",
            "version": "0.1.3",
            "requiresApi": 14,
            "composeVersion": "1.9.4",
            "entryClass": "com.stupidtree.hita.ui.score.ScoreUiPlugin",
            "provides": ["hita.ui.score"],
            "dependencies": [{"capability": "hita.core.eas", "version": "^0.3.0"}],
        }
        errors = validate_v2_manifest(bad_consumer)
        self.assertTrue(any("requiresApi >= 15" in e for e in errors))

        missing_compose = dict(bad_consumer, requiresApi=15)
        del missing_compose["composeVersion"]
        self.assertTrue(any("composeVersion" in e for e in validate_v2_manifest(missing_compose)))

    def test_shard_path_mapping_and_validation(self) -> None:
        self.assertEqual("manifests/dex/com.stupidtree.hitax.eas.json", shard_rel_path("dex", "com.stupidtree.hitax.eas"))
        self.assertEqual("manifests/ui/com.stupidtree.hita.ui.score.json", shard_rel_path("ui", "com.stupidtree.hita.ui.score"))
        self.assertEqual("manifests/desktop/com.example.hita.desktop.notes.json", shard_rel_path("jar", "com.example.hita.desktop.notes"))

        with self.assertRaises(ValueError):
            shard_rel_path("unknown", "com.example.demo")
        with self.assertRaises(ValueError):
            shard_rel_path("ui", "../evil")
        with self.assertRaises(ValueError):
            shard_rel_path("dex", "bad/id")

    def test_prepare_release_entry_computes_sha256_and_merges_preserving_history(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            tmp = pathlib.Path(td)
            dex_file = tmp / "eas-core.dex"
            dex_file.write_bytes(b"dex\n035\x00dummy-bytecode")
            apk_file = tmp / "ui-score.apk"
            apk_file.write_bytes(b"PK\x03\x04dummy-apk")

            dex_manifest = build_v2_manifest_from_catalog(next(p for p in self.plugins if p["slug"] == "eas-core"))
            dex_manifest["version"] = "0.4.0"
            dex_entry = build_registry_entry(
                dex_manifest,
                dex_file,
                "https://github.com/oh-my-hita/official-plugins/releases/download/eas-core-v0.4.0/eas-core.dex",
            )
            self.assertEqual(len(dex_entry["sha256"]), 64)
            self.assertEqual(dex_entry["size"], len(b"dex\n035\x00dummy-bytecode"))
            self.assertEqual(14, dex_entry["apiVersion"])
            self.assertEqual(["hita.core.eas", "hita.core.courseCatalog"], dex_entry["provides"])
            self.assertEqual("official", dex_entry["trustTier"])
            self.assertEqual(DEFAULT_OFFICIAL_REPO_URL, dex_entry["repo"])

            ui_manifest = build_v2_manifest_from_catalog(next(p for p in self.plugins if p["slug"] == "ui-score"))
            ui_manifest["version"] = "0.2.0"
            ui_entry = build_registry_entry(
                ui_manifest,
                apk_file,
                "https://github.com/oh-my-hita/official-plugins/releases/download/ui-score-v0.2.0/ui-score.apk",
            )
            self.assertEqual("1.9.4", ui_entry["composeVersion"])
            self.assertEqual("official", ui_entry["trustTier"])

            index_data = {
                "plugins": [
                    {
                        "id": "com.stupidtree.hitax.eas",
                        "version": "0.3.5",
                        "versions": [{"version": "0.3.5", "sha256": "oldhash"}],
                    }
                ],
                "uiPlugins": [],
            }
            merged = merge_into_registry_index(index_data, dex_entry)
            merged = merge_into_registry_index(merged, ui_entry)
            eas_after = merged["plugins"][0]
            self.assertEqual("0.4.0", eas_after["version"])
            self.assertEqual(["0.4.0", "0.3.5"], [v["version"] for v in eas_after["versions"]])
            self.assertEqual(["com.stupidtree.hita.ui.score"], [p["id"] for p in merged["uiPlugins"]])

    def test_trust_tier_repo_url_and_shard_version_history_cli(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            tmp = pathlib.Path(td)
            apk_v1 = tmp / "gpa-planner-v1.apk"
            apk_v1.write_bytes(b"PK\x03\x04community-v1")
            apk_v2 = tmp / "gpa-planner-v2.apk"
            apk_v2.write_bytes(b"PK\x03\x04community-v2-bytes")

            community_manifest = {
                "schema": 2,
                "id": "com.example.hita.ui.gpa_planner",
                "type": "ui",
                "name": "绩点规划助手",
                "version": "0.1.0",
                "description": "模拟后续学期绩点",
                "requiresApi": 15,
                "composeVersion": "1.9.4",
                "entryClass": "com.example.hita.ui.gpa.GpaPlannerUiPlugin",
                "provides": ["com.example.hita.gpa_planner"],
                "dependencies": [{"capability": "hita.core.eas", "version": "^0.3.0"}],
            }

            # community 缺少 repo_url 必须拒绝
            with self.assertRaises(ValueError):
                build_registry_entry(
                    community_manifest,
                    apk_v1,
                    "https://github.com/example/gpa-planner/releases/download/v0.1.0/gpa-planner.apk",
                    trust_tier="community",
                )

            # community 声明 hita.* 保留能力必须拒绝
            reserved_cap_manifest = dict(community_manifest, provides=["hita.core.eas"])
            with self.assertRaises(ValueError):
                build_registry_entry(
                    reserved_cap_manifest,
                    apk_v1,
                    "https://github.com/example/gpa-planner/releases/download/v0.1.0/gpa-planner.apk",
                    trust_tier="community",
                    repo_url="https://github.com/example/gpa-planner",
                )

            # verified 可声明受限 hita.* 能力（交由 registry 侧 allowlist 审核）
            verified_entry = build_registry_entry(
                reserved_cap_manifest,
                apk_v1,
                "https://github.com/campus-org/hitwh-eas/releases/download/v0.1.0/hitwh-eas.apk",
                trust_tier="verified",
                repo_url="https://github.com/campus-org/hitwh-eas",
            )
            self.assertEqual("verified", verified_entry["trustTier"])
            self.assertEqual("https://github.com/campus-org/hitwh-eas", verified_entry["repo"])

            # 桌面端 jar 插件分片路径与条目生成
            jar_file = tmp / "desktop-notes.jar"
            jar_file.write_bytes(b"PK\x03\x04desktop-jar")
            jar_manifest = {
                "schema": 2,
                "id": "com.example.hita.desktop.notes",
                "type": "jar",
                "name": "桌面课程笔记",
                "version": "0.1.0",
                "requiresApi": 15,
                "entryClass": "com.example.hita.desktop.NotesPlugin",
                "provides": ["com.example.hita.desktop.notes"],
                "dependencies": [],
            }
            jar_entry = build_registry_entry(
                jar_manifest,
                jar_file,
                "https://github.com/example/desktop-notes/releases/download/v0.1.0/desktop-notes.jar",
                trust_tier="community",
                repo_url="https://github.com/example/desktop-notes",
            )
            written_jar = write_shard_file(tmp / "reg-out", jar_entry)
            self.assertEqual(tmp / "reg-out" / "manifests" / "desktop" / "com.example.hita.desktop.notes.json", written_jar)

            # CLI 端到端验证：--shard-path 与 --write-shard-root 保留历史 versions[] 及已有元数据
            manifest_path = tmp / "plugin.json"
            manifest_path.write_text(json.dumps(community_manifest, ensure_ascii=False), encoding="utf-8")
            script = str(SCRIPTS_DIR / "prepare_release_entry.py")

            shard_proc = subprocess.run(
                [sys.executable, "-B", script, "--manifest", str(manifest_path), "--shard-path", "--trust-tier", "community"],
                capture_output=True,
                text=True,
                check=True,
            )
            self.assertEqual("manifests/ui/com.example.hita.ui.gpa_planner.json", shard_proc.stdout.strip())

            reg_root = tmp / "registry"
            subprocess.run(
                [
                    sys.executable,
                    "-B",
                    script,
                    "--manifest",
                    str(manifest_path),
                    "--artifact",
                    str(apk_v1),
                    "--download-url",
                    "https://github.com/example/gpa-planner/releases/download/v0.1.0/gpa-planner.apk",
                    "--trust-tier",
                    "community",
                    "--repo-url",
                    "https://github.com/example/gpa-planner",
                    "--write-shard-root",
                    str(reg_root),
                ],
                capture_output=True,
                text=True,
                check=True,
            )

            shard_file = reg_root / "manifests" / "ui" / "com.example.hita.ui.gpa_planner.json"
            self.assertTrue(shard_file.is_file())
            doc_v1 = json.loads(shard_file.read_text(encoding="utf-8"))
            self.assertEqual("community", doc_v1["trustTier"])
            self.assertEqual("https://github.com/example/gpa-planner", doc_v1["repo"])
            # 模拟注册表已有策划字段（如 tags）
            doc_v1["tags"] = ["community", "study"]
            shard_file.write_text(json.dumps(doc_v1, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

            # 发布 0.2.0，验证保留 0.1.0 历史版本与 tags 元数据
            community_manifest_v2 = dict(community_manifest, version="0.2.0")
            manifest_path.write_text(json.dumps(community_manifest_v2, ensure_ascii=False), encoding="utf-8")
            subprocess.run(
                [
                    sys.executable,
                    "-B",
                    script,
                    "--manifest",
                    str(manifest_path),
                    "--artifact",
                    str(apk_v2),
                    "--download-url",
                    "https://github.com/example/gpa-planner/releases/download/v0.2.0/gpa-planner.apk",
                    "--trust-tier",
                    "community",
                    "--repo-url",
                    "https://github.com/example/gpa-planner",
                    "--write-shard-root",
                    str(reg_root),
                ],
                capture_output=True,
                text=True,
                check=True,
            )

            doc_v2 = json.loads(shard_file.read_text(encoding="utf-8"))
            self.assertEqual("0.2.0", doc_v2["version"])
            self.assertEqual(["0.2.0", "0.1.0"], [v["version"] for v in doc_v2["versions"]])
            self.assertEqual(["community", "study"], doc_v2["tags"])

            # 幂等重发 0.2.0 不应产生重复版本记录
            merged_again = merge_shard_entry(doc_v2, build_registry_entry(
                community_manifest_v2,
                apk_v2,
                "https://github.com/example/gpa-planner/releases/download/v0.2.0/gpa-planner.apk",
                trust_tier="community",
                repo_url="https://github.com/example/gpa-planner",
            ))
            self.assertEqual(["0.2.0", "0.1.0"], [v["version"] for v in merged_again["versions"]])

    def test_workflow_templates_are_valid_yaml(self) -> None:
        workflows_dir = SCAFFOLD_ROOT / ".github" / "workflows"
        workflow_files = sorted(workflows_dir.glob("*.yml"))
        self.assertGreaterEqual(len(workflow_files), 3)

        loaded = {}
        for wf in workflow_files:
            doc = yaml.safe_load(wf.read_text(encoding="utf-8"))
            self.assertIsInstance(doc, dict, msg=f"{wf.name} must parse to a mapping")
            self.assertIn("jobs", doc, msg=f"{wf.name} missing top-level jobs")
            loaded[wf.name] = doc

        self.assertIn("reusable-community-plugin-release.yml", loaded)
        reusable = loaded["reusable-community-plugin-release.yml"]
        on_block = reusable.get("on") or reusable.get(True)
        self.assertIsInstance(on_block, dict)
        self.assertIn("workflow_call", on_block)
        inputs = on_block["workflow_call"]["inputs"]
        for expected_input in ("plugin_type", "gradle_task", "dist_dir", "trust_tier"):
            self.assertIn(expected_input, inputs)

        release_wf = loaded["release-plugins.yml"]
        sync_steps = release_wf["jobs"]["sync-registry-pr"]["steps"]
        self.assertTrue(any(step.get("id") == "auth" for step in sync_steps))

        ci_wf = loaded["ci.yml"]
        self.assertIn("verify_ui_test_harness", ci_wf["jobs"]["detect"]["outputs"])
        self.assertIn("verify-shared-libs", ci_wf["jobs"])


if __name__ == "__main__":
    unittest.main()
