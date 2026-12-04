# 社区插件开发、侧载测试与一键上架指南

> 适用于在**独立外部 GitHub 仓库**开发 OH-MY-HITA 运行时插件（T1 纯逻辑 `.dex` 或 T2 Compose 界面 `.apk`），并通过分片注册表 [`oh-my-hita/registry`](https://github.com/oh-my-hita/registry) 上架至官方插件市场的开发者。

---

## 一、信任分级与命名空间规则

`oh-my-hita/registry` 采用三级信任策略（`trustTier`），宿主 App 市场会展示对应徽章并对社区插件弹出安装确认：

| `trustTier` | 适用对象 | 能力命名空间限制 |
| :--- | :--- | :--- |
| `official` | 官方仓 `oh-my-hita/official-plugins` 发布的 32 个官方插件 | 允许声明官方 `hita.*` 能力 |
| `verified` | 经维护者审核并登记在 `registry/policy/trusted-providers.json` 的社区核心提供方（例如其他校区的 `hita.core.eas`） | 仅允许声明白名单授权的 `hita.*` 能力 |
| `community` | 所有外部独立社区插件（默认） | **禁止**声明 `hita.*` 保留能力；**自由允许**依赖 `hita.core.*` / `hita.host.*` 或声明自定义命名空间能力（如 `com.example.myplugin`），且必须提供 `https://` 公开仓库链接 |

---

## 二、第 1 步：基于 `oh-my-hita/plugin-sdk` 搭建独立插件

SDK 公开托管于 [`oh-my-hita/plugin-sdk`](https://github.com/oh-my-hita/plugin-sdk)，无需任何 Private Token。

### 1. 配置公开 Maven 仓库（`settings.gradle`）

```groovy
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://raw.githubusercontent.com/oh-my-hita/plugin-sdk/master/maven") }
    }
}
```

### 2. 引用 `plugin-sdk` 与 Compose（必须 `compileOnly`）

- **T2 UI 插件（`.apk`）**：宿主在运行时提供 `plugin-sdk` 与 Compose 运行时（与宿主 `compose-bom:2025.10.01` 对齐），**严禁**把它们打进插件 APK：

```groovy
dependencies {
    compileOnly 'io.github.kajimi16.ohmyhita:plugin-sdk:14'
    compileOnly 'androidx.compose.runtime:runtime:1.9.4'
    compileOnly 'androidx.compose.ui:ui:1.9.4'
    compileOnly 'androidx.compose.foundation:foundation:1.9.4'
    compileOnly 'androidx.compose.material3:material3:1.4.0'

    testImplementation 'junit:junit:4.13.2'
    testImplementation 'io.github.kajimi16.ohmyhita:plugin-sdk:14'
    testImplementation 'androidx.compose.runtime:runtime:1.9.4'
}
```

- **T1 纯逻辑插件（`.dex`）**：同样使用 `compileOnly 'io.github.kajimi16.ohmyhita:plugin-sdk:14'`，业务内部依赖可用 `implementation`（参考本仓 [`gradle/official-dex-plugin.gradle`](../gradle/official-dex-plugin.gradle) 与 [`gradle/official-ui-plugin.gradle`](../gradle/official-ui-plugin.gradle) 配置 `packageDexDist` / `packageUiDist` 打包任务，产出 `build/dist/<slug>.apk` 或 `.dex` 以及 `build/dist/plugin.json`）。

### 3. 编写 v2 插件清单（`src/main/assets/plugin.json`）

以一个依赖教务核心能力的 T2 社区 UI 插件为例：

```json
{
  "schema": 2,
  "id": "com.example.hita.ui.gpa_planner",
  "type": "ui",
  "name": "绩点规划助手",
  "version": "0.1.0",
  "description": "基于当前已修成绩模拟后续学期目标绩点。",
  "author": "your-github-handle",
  "entryClass": "com.example.hita.ui.gpa.GpaPlannerUiPlugin",
  "apiVersion": 15,
  "requiresApi": 15,
  "composeVersion": "1.9.4",
  "provides": ["com.example.hita.gpa_planner"],
  "dependencies": [
    {
      "capability": "hita.core.eas",
      "version": "^0.3.0",
      "reason": "读取当前课程成绩与学分"
    }
  ]
}
```

> **v2 门禁提示**：
> - 凡声明了 `dependencies`，`requiresApi` 必须 `>= 15`；
> - `type == "ui"` 必须声明 `composeVersion`；
> - `community` 插件的 `provides` 不得以 `hita.` 开头。

---

## 三、第 2 步：本地构建与 Android 侧载测试

1. 本地打包产物：

   ```bash
   # T2 UI 插件
   ./gradlew :ui-plugin:testDebugUnitTest :ui-plugin:packageUiDist

   # 或 T1 DEX 插件
   ./gradlew :plugin:testDebugUnitTest :plugin:packageDexDist
   ```

   确认 `build/dist/`（或 `ui-plugin/build/dist/`、`plugin/build/dist/`）下已生成 `plugin.json` 和对应的 `.apk` / `.dex`。

2. **在手机上直接侧载实测**：
   - 将 `.apk` 或 `.dex` 传到 Android 设备；
   - 打开 OH-MY-HITA 宿主 App -> **插件市场** -> 点击 **本地导入 (.apk / .dex)**；
   - 宿主会自动解析清单、校验 `requiresApi` 与 SHA-256 并弹出确认弹窗，确认后即可完成安装并立即调试（本地侧载插件会标记为 `local` 来源，不会被市场一键更新误覆盖）。
   - 如果需要测试远程多源聚合安装流程，也可将自建 `index.json` 托管到 GitHub Pages，在插件市场 **来源管理** 中作为自定义源添加并启用。

---

## 四、第 3 步：接入一键发布工作流

在你的插件仓库新增 `.github/workflows/release.yml`，直接调用本仓提供的 Reusable Workflow：

```yaml
name: Release Plugin

on:
  push:
    tags:
      - 'v*'
  workflow_dispatch:

permissions:
  contents: write

jobs:
  release:
    uses: oh-my-hita/official-plugins/.github/workflows/reusable-community-plugin-release.yml@main
    with:
      plugin_type: ui                     # ui（T2 APK）或 dex（T1 DEX）
      gradle_task: ':ui-plugin:packageUiDist' # 可留空自动探测
      dist_dir: ''                        # 留空自动探测 ui-plugin/build/dist、plugin/build/dist、build/dist
      trust_tier: community               # 默认 community；已获认证的核心提供方可改为 verified
      run_tests: true                     # 打包前先跑 testDebugUnitTest
```

推送版本 Tag 即可触发全自动构建与发版：

```bash
git tag v0.1.0
git push origin v0.1.0
```

工作流会自动完成：
1. 配置 JDK 17 与 Android SDK 35/36，运行单测并打包产物；
2. 使用 `scripts/prepare_release_entry.py` 校验 `plugin.json` v2 规则与信任等级限制；
3. 计算真实 `sha256` 与 `size`，在你的仓库发布 GitHub Release 并上传 `.apk` / `.dex` 资产；
4. 生成可直接提交的分片清单 `manifests/<channel>/<plugin-id>.json`，上传为 Workflow Artifact（`registry-manifest-<plugin-id>`），并在 **Job Summary** 中打印完整 JSON 与提交命令。

---

## 五、第 4 步：向 `oh-my-hita/registry` 提交单文件 PR

`oh-my-hita/registry` 已采用**分片清单架构**，你只需新增/更新 **1 个 JSON 文件**，完全无需手工编辑 `registry/index.json`（避免合并冲突）：

- T2 UI 插件：`manifests/ui/<plugin-id>.json`
- T1 DEX 插件：`manifests/dex/<plugin-id>.json`

按发布工作流 Job Summary 提示执行：

```bash
gh repo fork oh-my-hita/registry --clone
cd registry
git checkout -b plugin/com.example.hita.ui.gpa_planner-v0.1.0

# 将发布 Run 的 Artifact（registry-manifest-<plugin-id>）解压覆盖到仓库根目录
# （若是版本升级，请保留已有分片中历史 versions[] 条目或将新版本记录插入 versions[] 头部）

git add manifests/ui/com.example.hita.ui.gpa_planner.json
git commit -m "feat(registry): add com.example.hita.ui.gpa_planner v0.1.0"
git push -u origin HEAD

gh pr create --repo oh-my-hita/registry --base main \
  --title "feat(registry): com.example.hita.ui.gpa_planner v0.1.0" \
  --body "提交社区插件 com.example.hita.ui.gpa_planner v0.1.0，已在真机侧载验证通过。"
```

PR 提交后，`oh-my-hita/registry` 的自动检查会验证：
- 分片路径与 `id`、`type` 一致且无重名；
- `trustTier` 与命名空间策略合规；
- 下载 URL HTTP 200 可达且真实 `sha256` / `size` 与清单字节一致；
- 合并进 `main` 后，自动工作流会重新编译并发布最新的 `registry/index.json`，随后即可在 OH-MY-HITA 插件市场中搜索安装。

> **申请 `verified`（认证社区核心提供方）**：如果你正在适配其他校区的教务/校园核心（例如需要声明 `hita.core.eas`），请在 PR 中说明适配校区、开源仓库及测试方式，请维护者评估后将其登记至 `oh-my-hita/registry` 的 `policy/trusted-providers.json`。

---

## 六、上架前检查清单

- [ ] 源码、提交历史与测试夹具中不含任何真实学号、密码、Cookie、Token 或个人课表数据；
- [ ] `plugin-sdk` 与 Compose 依赖均使用 `compileOnly`，未将宿主库重复打包进插件；
- [ ] 已在 Android 设备通过「插件市场 -> 本地导入」实测安装、打开与核心功能；
- [ ] Release 资产已公开可下载，分片清单中的 `repo` 指向公开源码仓库。
