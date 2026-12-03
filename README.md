# OH-MY-HITA Official Plugins Monorepo

> 汇聚 OH-MY-HITA 全部 **32 个官方 T1/T2 插件**（`core/*` 纯逻辑 dex + `ui/*` Compose 界面 APK），与宿主仓 [`kajimi16/OH-MY-HITA`](https://github.com/kajimi16/OH-MY-HITA) 共享同一套社区协作机制。

## 协作方式（同宿主一模一样）

1. 在 [Issues](../../issues) 或 [社区任务大厅](https://kajimi16.github.io/OH-MY-HITA/) 挑选带 `状态: 可认领` 的插件任务，评论 `/认领`（或 `/claim`）即可自动分配。
2. 只需 `git clone` 本仓一次即可修改任意插件；SDK 公开托管于 [`oh-my-hita/plugin-sdk`](https://github.com/oh-my-hita/plugin-sdk)，无需任何 Private Token。
3. PR 仅触发**被修改目录**的增量编译、v2 清单校验与隐私门禁；合入 `main` 后 CI 自动打独立 Tag Release 并向 [`oh-my-hita/registry`](https://github.com/oh-my-hita/registry) 提交索引更新 PR。

## 目录结构

- `core/<slug>/`：T1 纯逻辑 `.dex` 插件（`eas-core`、`timetable-core`、`todo-core`、`campus-core` 等 7 个）
- `ui/<slug>/`：T2 Compose 界面 `.apk` 插件（`ui-score`、`ui-appearance`、`ui-eas`、`ui-community` 等 25 个）
- `catalog/plugins-manifest.json`：32 个官方插件全量目录清单
- `gradle/`：统一 `.dex`（`packageDexDist`）与 `.apk`（`packageUiDist`）构建约定
- `scripts/`：增量变更检测、发版条目生成与隐私防泄露检查
