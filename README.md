# OH-MY-HITA Official Plugins Monorepo

> 汇聚 OH-MY-HITA 全部 **32 个官方 T1/T2 插件**（`core/*` 纯逻辑 dex + `ui/*` Compose 界面 APK），与宿主仓 [`kajimi16/OH-MY-HITA`](https://github.com/kajimi16/OH-MY-HITA) 共享同一套社区协作机制。

## 协作方式（同宿主一模一样）

1. 在 [Issues](../../issues) 或 [社区任务大厅](https://kajimi16.github.io/OH-MY-HITA/) 挑选带 `状态: 可认领` 的插件任务，评论 `/认领`（或 `/claim`）即可自动分配。
2. 只需 `git clone` 本仓一次即可修改任意插件；SDK 公开托管于 [`oh-my-hita/plugin-sdk`](https://github.com/oh-my-hita/plugin-sdk)，无需任何 Private Token。
3. PR 仅触发**被修改目录**的增量编译、v2 清单校验与隐私门禁；合入 `main` 后 CI 自动打独立 Tag Release 并向 [`oh-my-hita/registry`](https://github.com/oh-my-hita/registry) 同步分片清单（`manifests/{dex,ui}/<plugin-id>.json`）PR。

## 独立社区插件发布与离线 UI 测试

- 如果你希望在自己的外部 GitHub 仓库开发第三方 T1（`.dex`）或 T2（`.apk`）插件、本地侧载测试并一键上架至官方市场，请阅读 [社区插件开发、侧载测试与一键上架指南](docs/community-plugin-publishing.md)（支持直接调用本仓的 `.github/workflows/reusable-community-plugin-release.yml` Reusable Workflow）。
- 如果你正在开发或维护 `ui/*` Compose UI 插件，请阅读 [Compose UI 插件离线渲染回归与单测接入指南](docs/ui-plugin-testing.md)，仅需 1 行 Gradle 配置即可接入零真机/零模拟器的离线组合与深浅色回归测试。

## 目录结构

- `core/<slug>/`：T1 纯逻辑 `.dex` 插件（`eas-core`、`timetable-core`、`todo-core`、`campus-core` 等 7 个）
- `ui/<slug>/`：T2 Compose 界面 `.apk` 插件（`ui-score`、`ui-appearance`、`ui-eas`、`ui-next-*` 等）
- `libs/`：共享基础库（`next-design` 设计系统原语、`ui-test-harness` 离线 UI 测试支撑库）
- `catalog/plugins-manifest.json`：官方插件全量目录清单
- `gradle/`：统一 `.dex`（`packageDexDist`）、`.apk`（`packageUiDist`）与离线 UI 测试（`official-ui-test.gradle`）构建约定
- `scripts/`：增量变更检测、发版条目生成与隐私防泄露检查
