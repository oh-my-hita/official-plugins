# Compose UI 插件离线渲染回归与单测接入指南

> 适用于 `oh-my-hita/official-plugins` 中任意 `ui/*` Compose 运行时插件（包括既有复刻插件与 `ui-next-*` 原创整合包）。无需真机或 Android 模拟器，即可在本地与 GitHub Actions CI 中通过 `./gradlew :<project>:testDebugUnitTest` 验证组合渲染与主题兼容性。

---

## 一、架构与 Release APK 隔离原理

T2 UI 插件要求 Compose 与 `plugin-sdk` 严格保持 `compileOnly`（运行时由宿主 App 统一提供），因此不能将测试依赖混入 Release 构建。本仓通过两层共享脚手架保证隔离：

1. **`libs/ui-test-harness`**（`:ui-test-harness`）：提供 `FakePluginUiHost`、`FakeThemeController`、`PluginContractAssertions`、`PluginComposeTestHarness` 及 Robolectric + `compose-ui-test-junit4` 依赖，**仅通过 `testImplementation` 挂载**。
2. **`gradle/official-ui-test.gradle`**：统一配置：
   - `android.testOptions.unitTests.includeAndroidResources = true` 与 `returnDefaultValues = true`；
   - `debugImplementation` 侧挂载 Compose 运行时 AAR 与 `ui-test-manifest`（供 AGP 在 `testDebugUnitTest` 时生成 `R$id` 与 `ComponentActivity` 测试清单）；
   - `testImplementation project(':ui-test-harness')`。

> **Release APK 产物边界**：`assembleRelease` / `packageUiDist` 构建 `release` 变体，**完全不消费** `debugImplementation` 与 `testImplementation`。打包出的 `build/dist/<slug>.apk` 不包含任何 Compose 运行时、`plugin-sdk`、`ui-test-harness`、Robolectric 或 `ComponentActivity` 字节码。

---

## 二、5 行代码快速接入任意 `ui/*` 插件

### 第 1 步：在插件 `build.gradle` 末尾追加一行

在 `ui/<slug>/build.gradle` 或 `ui/<slug>/ui-plugin/build.gradle` 末尾添加：

```groovy
apply from: rootProject.file('gradle/official-ui-test.gradle')
```

### 第 2 步：编写离线 Compose 渲染回归测试

在 `src/test/java/.../` 下新建测试类（建议固定 `@Config(sdk = [33])`，确保在 Windows / Linux / JDK 17 / JDK 21 下稳定运行）：

```kotlin
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MyPluginOfflineTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun entryContractAndManifestMatch() {
        val plugin = MyUiPlugin()
        PluginContractAssertions.assertEntryContract(plugin, expectedId = "com.stupidtree.hita.ui.my")
        PluginContractAssertions.assertManifestConsistency(plugin)
    }

    @Test
    fun serviceUnavailableStateRendersCleanly() {
        val host = FakePluginUiHost.empty()
        composeRule.setPluginContent(plugin = MyUiPlugin(), host = host)
        composeRule.onNodeWithText("服务不可用").assertIsDisplayed()
    }

    @Test
    fun rendersInLightAndDarkThemes() {
        composeRule.assertLightAndDarkPlugin(
            plugin = MyUiPlugin(),
            hostFactory = { isDark ->
                FakePluginUiHost.create {
                    registerService(ThemeController.KEY, FakeThemeController(initialNightMode = isDark))
                    // registerService(YourService.KEY, fakeService)
                }
            },
        ) {
            onNodeWithText("核心标题").assertIsDisplayed()
        }
    }
}
```

### 第 3 步：本地验证测试与 Release 打包

```bash
# 运行离线单测并打包 Release APK
./gradlew :ui-<slug>:testDebugUnitTest :ui-<slug>:packageUiDist --console=plain

# 校验 v2 插件清单门禁
python -B scripts/prepare_release_entry.py \
  --manifest ui/<slug>/build/dist/plugin.json \
  --verify-only
```

---

## 三、核心辅助 API 一览

| 辅助类 / 函数 | 用途 |
| :--- | :--- |
| `FakePluginUiHost` | 轻量 `PluginUiHost` 替身：支持 `registerService` / `unregisterService` / `empty()`，并记录 `requestedServiceKeys` 与 `closeCount` / `isClosed` |
| `FakeThemeController` | 轻量 `ThemeController` 替身：支持预设与动态变更 `nightMode` / `colorPreset` / `themeStyle` / `fontScale` / `ThemeTokens` |
| `PluginContractAssertions` | 纯 JVM 校验 `ComposeUiPlugin` 入口字段与 `src/main/assets/plugin.json` v2 清单一致性（`schema=2`、`entryClass`、`composeVersion`、`dependencies -> requiresApi>=15`） |
| `composeRule.setPluginContent(...)` | 通过真实入口 `plugin.createView(context, host)` 挂载插件并支持指定 `darkTheme` |
| `composeRule.assertLightAndDarkPlugin(...)` | 单用例内依次以浅色与深色系统配置挂载 `plugin.createView(...)` 并执行断言 |
| `composeRule.assertLightAndDarkCompose(...)` | 单用例内依次以浅色与深色配置渲染任意 `@Composable` 并执行断言 |

---

## 四、标杆参考实现

- 既有复刻 UI 插件范例：[`ui/ui-score/ui-plugin/src/test/java/com/stupidtree/hita/ui/score/ScoreUiPluginOfflineTest.kt`](../ui/ui-score/ui-plugin/src/test/java/com/stupidtree/hita/ui/score/ScoreUiPluginOfflineTest.kt)（覆盖服务缺失关闭、加载态、未登录态、错误重试态、空成绩态与深浅色正常成绩态）
- `oh-my-hita-next` 原创插件范例：[`ui/ui-next-today/src/test/java/com/stupidtree/hita/ui/next/today/NextTodayUiPluginOfflineTest.kt`](../ui/ui-next-today/src/test/java/com/stupidtree/hita/ui/next/today/NextTodayUiPluginOfflineTest.kt)（覆盖 API 15 强一致清单、课表核心缺失、加载骨架、无课表空态、同步错误横幅与深浅色切换）

---

## 五、CI 增量触发规则

- 修改单个插件的测试或源码 -> 仅触发该插件的 `testDebugUnitTest` + `packageUiDist`；
- 修改 `gradle/official-ui-test.gradle` 或 `libs/ui-test-harness/**` -> 自动触发 `:ui-test-harness:testDebugUnitTest` 以及**所有已接入该测试脚手架的 `ui/*` 插件**（由 `scripts/detect_changed_plugins.py` 自动识别，不盲目重编未接入的存量插件）。
