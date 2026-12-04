# OH-MY-HITA Next 设计系统规范 (`:next-design`)

> **适用范围**：`oh-my-hita-next`（OH-MY-HITA 原创整合包）旗下全部 `ui/ui-next-*` 官方界面插件（`#8` `ui-next-today`、`#9` `ui-next-timetable`、`#10` `ui-next-study`、`#11` `ui-next-todo`、`#12` `ui-next-profile`）。  
> **非目标边界**：既有上游复刻插件（`ui-score`、`ui-eas`、`ui-timetable` 等）保持独立，不得混改。

---

## 1. 视觉主张：Refined Academic Editorial / Quiet Craft

`oh-my-hita-next` 摒弃杂乱高饱和色块与厚重投影，采用**静谧学院期刊（Academic Editorial）**视觉语言：

1. **纸墨微层差（Paper & Obsidian Surfaces）**：浅色模式以暖白宣纸 `#F7F8FA` 衬托纯白 `#FFFFFF` 内容卡片；深色模式以墨黑夜空 `#0B0F17` 承载深石板蓝 `#131A26` / `#1B2433` 容器，杜绝刺眼纯黑与脏灰投影。
2. **1dp 极细边线（Crisp Hairline Borders）**：所有卡片、胶囊、分段器均以 `1.dp` 低对比边线（浅色 `#E2E8F0` / 深色 `#222D40`）勾勒边界，层次干净利落。
3. **钴蓝靛主色 + 四套可选主题色（Selectable Accent Presets）**：默认采用标志性钴蓝靛（浅色 `#2F5BFF` / 深色 `#7DA2FF`），并完整映射宿主 `ThemeController.colorPreset()` 的 `classic` / `fresh` / `focus` / `high_contrast` 四套色板。
4. **矿物墨色 8 色课表色板（8-Color Pastel-Ink Course Palette）**：浅色温润柔和、深色通透醒目，全部 16 组深浅色搭配均通过 **WCAG AA（≥ 4.5:1）** 对比度单测。
5. **等宽数字排版（Tabular Numerals `tnum`）**：所有时间、倒计时、GPA、学分、成绩与徽标计数默认启用 `fontFeatureSettings = "tnum"`，纵向对齐严丝合缝。

---

## 2. 色彩系统 (`NextColors` & `NextCoursePalette`)

### 2.1 基础表面与墨色阶梯

| Token 字段 | 浅色模式 (Warm Alabaster) | 深色模式 (Ink Obsidian) | 用途说明 |
| :--- | :--- | :--- | :--- |
| `canvas` | `#F7F8FA` | `#0B0F17` | 页面根级背景画布（`NextPageContainer`） |
| `surface` | `#FFFFFF` | `#131A26` | 标准卡片表面（`NextCard`） |
| `surfaceElevated` | `#FCFCFD` | `#182130` | 模态抽屉与浮层表面 |
| `surfaceSubtle` | `#EFF2F7` | `#1B2433` | 内凹分段槽、次级筛选底色 |
| `surfaceMuted` | `#E6EBF3` | `#243044` | 骨架屏色块、禁用态底色 |
| `inkPrimary` | `#0F172A` | `#F1F5F9` | 一级标题与核心正文（对比度 > 12:1） |
| `inkSecondary` | `#475569` | `#94A3B8` | 二级描述、教室/教师元信息（对比度 ≥ 4.5:1） |
| `inkMuted` | `#5B6B82` | `#8596AD` | 时间戳、眉题说明、辅助标注（对比度 ≥ 4.5:1） |
| `hairlineBorder` | `#E2E8F0` | `#222D40` | 标准 `1.dp` 卡片与胶囊细边线 |
| `outlineStrong` | `#CBD5E1` | `#334155` | 次按钮描边、强调分隔线 |

### 2.2 主题强调色预设 (`NextAccentPreset`)

自动对接 `ThemeController.colorPreset()`：

| 预设枚举 | `hostKey` | 名称 | 浅色 `primary` | 深色 `primary` |
| :--- | :--- | :--- | :--- | :--- |
| `NextAccentPreset.CLASSIC` | `classic` | 钴蓝靛 · Cobalt | `#2F5BFF` | `#7DA2FF` |
| `NextAccentPreset.FRESH` | `fresh` | 青瓷松绿 · Celadon | `#0B7A64` | `#5EEAD4` |
| `NextAccentPreset.FOCUS` | `focus` | 鸢尾暮紫 · Iris | `#6D28D9` | `#C4B5FD` |
| `NextAccentPreset.HIGH_CONTRAST` | `high_contrast` | 曜石浓墨 · Obsidian | `#0F172A` | `#F8FAFC` |

### 2.3 语义状态色 (`NextTone`) 与业务映射

| `NextTone` | 浅色 (`container` / `content`) | 深色 (`container` / `content`) | 典型校园业务语义 |
| :--- | :--- | :--- | :--- |
| `PRIMARY` | `#EBF0FF` / `#1E40AF` | `#17254A` / `#A5C0FF` | 正在上课、当前周、成绩良好（80–89） |
| `SUCCESS` | `#E6F7F0` / `#065F46` | `#102E25` / `#6EE7B7` | 成绩优秀（≥90）、课程通过、空闲教室、账号已连接 |
| `WARNING` | `#FEF4E2` / `#92400E` | `#33240E` / `#FCD34D` | 本周内截止 DDL、成绩及格（60–79）、会话即将过期 |
| `DANGER` | `#FEECEB` / `#991B1B` | `#381619` / `#FCA5A5` | 已逾期 / 24h 内紧急 DDL、挂科预警（<60）、冲突/拉取失败 |
| `NEUTRAL` | `#EEF2F6` / `#334155` | `#1C2534` / `#CBD5E1` | 已结束课程、已完成待办、未连接可选服务 |

内置纯 JVM 映射工具：
- `NextScoreTier.fromScore(score)`：`≥90` -> `EXCELLENT (SUCCESS)`、`80..89` -> `GOOD (PRIMARY)`、`60..79` -> `PASS (WARNING)`、`<60` -> `FAIL (DANGER)`。
- `NextUrgencyLevel.fromDueAt(dueAtMillis, nowMillis, completed)`：自动划分 `OVERDUE` / `URGENT_24H` / `THIS_WEEK` / `UPCOMING` / `NO_DEADLINE` / `COMPLETED`。

### 2.4 8 色课表矿物墨色板 (`NextCoursePalette`)

通过确定性 FNV-1a 哈希 `NextCoursePalette.swatchFor(subjectId.ifBlank { courseName }, isDark)` 映射，保证同一门课在 `#8 今日` 与 `#9 课表` 中颜色恒定一致：

| 序号 | 名称 | 浅色 (`container` / `content` / `accentBar`) | 深色 (`container` / `content` / `accentBar`) |
| :---: | :--- | :--- | :--- |
| `0` | 群青 · Cobalt | `#EBF1FF` / `#1D3FA8` / `#2F5BFF` | `#182647` / `#B4CAFF` / `#7DA2FF` |
| `1` | 青瓷 · Celadon | `#E6F6F1` / `#0B5D4B` / `#109878` | `#122E28` / `#7AEBD1` / `#34D399` |
| `2` | 杏珀 · Ochre | `#FEF3DF` / `#8A4508` / `#E58A13` | `#332512` / `#FCD678` / `#FBBF24` |
| `3` | 鸢尾 · Iris | `#F2ECFF` / `#5528A8` / `#7C4DFF` | `#271E45` / `#D7C6FF` / `#A78BFA` |
| `4` | 丹霞 · Coral | `#FFECEA` / `#9C2222` / `#E5484D` | `#381B20` / `#FFB4B8` / `#F87171` |
| `5` | 晴岚 · Cerulean | `#E5F5FC` / `#0B5578` / `#0EA5E9` | `#132B3B` / `#8CE0FF` / `#38BDF8` |
| `6` | 竹青 · Sage | `#ECF6E8` / `#285C22` / `#469A3C` | `#1A2E1B` / `#A3EA9C` / `#68D362` |
| `7` | 桑葚 · Mulberry | `#FBEAF6` / `#802060` / `#C83E9B` | `#331B30` / `#F7B5E8` / `#E879F9` |

---

## 3. 间距、圆角与排版规范 (`NextSpacing` / `NextRadii` / `NextTypography`)

- **间距栅格 (`NextDesign.spacing`)**：严格遵循 `4 / 8 / 12 / 16 / 20 / 24 dp` 阶梯。
  - 页面左右留白：`pageHorizontal = 16.dp`
  - 模块间距：`sectionGap = 16.dp`，列表卡片间距：`itemGap = 12.dp`
  - 底部悬浮 Dock 避让余量：`dockClearance = 88.dp`（用于 `LazyColumn(contentPadding = PaddingValues(bottom = NextDesign.spacing.dockClearance))`）
- **圆角层级 (`NextDesign.radii` & `NextDesign.shapes`)**：
  - `12.dp` (`shapes.chip`)：筛选胶囊、课表网格课程块、小按钮
  - `16.dp` (`shapes.compactCard`)：分段器外框、KPI 指标砖块、异常横幅
  - `20.dp` (`shapes.card`)：标准业务卡片（`NextCard`）
  - `24.dp` (`shapes.hero`)：顶部焦点主卡（`NextHeroCard`）
  - `28.dp` (`shapes.sheet` / `shapes.sheetTop`)：模态详情抽屉顶部圆角
- **排版与等宽数字 (`NextDesign.typography`)**：
  - 专用 `tnum` 样式：`eyebrow` (`11.sp`)、`metricHero` (`30.sp Bold`)、`metricLarge` (`22.sp Bold`)、`metricMedium` (`17.sp SemiBold`)、`timeCode` (`12.sp Medium`)、`badgeLabel` (`11.sp SemiBold`)。
  - 扩展函数：`MaterialTheme.typography.bodyMedium.tabularNums()`。

---

## 4. 共享组件库接入指南 (`:next-design`)

### 4.1 `ui/ui-next-<slug>/build.gradle` 标准依赖模板

**严守红线**：`:next-design` 通过 `implementation project(':next-design')` 引入（仅约 20 KB 纯业务原语字节码），而 Compose、`plugin-sdk:14` 与 Coroutines **必须保持 `compileOnly`**，严禁把 Compose 运行时打进插件 APK！

```groovy
plugins {
    id 'com.android.application'
    id 'kotlin-android'
    id 'org.jetbrains.kotlin.plugin.compose'
}

android {
    namespace 'com.stupidtree.hita.ui.next.today' // 按插件替换
    defaultConfig {
        applicationId 'com.stupidtree.hita.ui.next.today'
        minSdkVersion 23
        targetSdk 33
        compileSdk 36
        versionCode 1
        versionName '0.1.0'
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility JavaVersion.VERSION_1_8
        targetCompatibility JavaVersion.VERSION_1_8
    }
    kotlinOptions { jvmTarget = '1.8' }
}

dependencies {
    implementation project(':next-design')

    compileOnly 'io.github.kajimi16.ohmyhita:plugin-sdk:14'
    compileOnly "androidx.compose.runtime:runtime:1.9.4"
    compileOnly "androidx.compose.runtime:runtime-livedata:1.9.4"
    compileOnly "androidx.compose.ui:ui:1.9.4"
    compileOnly "androidx.compose.foundation:foundation:1.9.4"
    compileOnly "androidx.compose.material3:material3:1.4.0"
    compileOnly "org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3"
    compileOnly "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3"

    testImplementation 'junit:junit:4.13.2'
    testImplementation 'io.github.kajimi16.ohmyhita:plugin-sdk:14'
    testImplementation "androidx.compose.runtime:runtime:1.9.4"
}
```

### 4.2 核心原语清单与用法速览 (`com.stupidtree.hita.ui.next.design.*`)

| 组件 / API | 用途与关键参数 |
| :--- | :--- |
| `NextTheme(host = host) { ... }` | 根级主题入口，自动联动深浅色与宿主 `ThemeController.KEY`（预设色、`apple_glass` 透明度、圆角间距 Token） |
| `NextPageContainer { ... }` | 全屏宣纸/墨黑画布底色容器 |
| `NextEditorialHeader(...)` | 期刊风页面顶栏（支持 `eyebrow` 眉题、`title`、`subtitle`、左返回动作与右侧胶囊动作区） |
| `NextHeroCard(...)` | 渐变微光泽焦点主卡（今日当前课程 Hero、学分总进度、个人身份卡） |
| `NextCard(...)` | 标准 `1.dp` 细边卡片（支持可选 `onClick`） |
| `NextSectionHeader(...)` | 分节标题栏（支持 `countText` 等宽计数徽章与右侧 `actionLabel` 跳转按钮） |
| `NextPillBadge(...)` | 语义胶囊徽章（`tone = NextTone.*`、`showDot = true`、等宽数字） |
| `NextFilterChipRow(...)` | 横向滚动筛选胶囊条（支持单选/多选与计数后缀） |
| `NextSegmentedTabs(...)` | 内凹轨道分段切换器（如 `成绩与 GPA \| 培养方案 \| 空教室`） |
| `NextKpiStatTile(...)` | `tnum` 等宽大字指标砖块（用于 2x2 GPA / 学分统计面板） |
| `NextEmptyState(...)` | 零死胡同空状态引导卡（支持主次双 CTA 按钮） |
| `NextErrorBanner(...)` | 异常与服务降级提示条（含状态点与 `onRetry` 重试动作） |
| `NextLoadingSkeleton(...)` | 平静呼吸动画骨架屏（可配置 `showHero`、`cardCount`、`linesPerCard`） |
| `NextBottomSheetHeader(...)` | 模态详情抽屉顶栏（支持左侧 `accentColor` 课程色条、徽标与关闭按钮） |

```kotlin
ComposeView(context).apply {
    setContent {
        NextTheme(host = host) {
            NextPageContainer {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = NextDesign.spacing.dockClearance),
                    verticalArrangement = Arrangement.spacedBy(NextDesign.spacing.sectionGap),
                ) {
                    item {
                        NextEditorialHeader(
                            eyebrow = "12月4日 · 周五 · 第14周",
                            title = "今日日程",
                        )
                    }
                    item {
                        NextHeroCard(
                            modifier = Modifier.padding(horizontal = NextDesign.spacing.pageHorizontal),
                            eyebrow = "正在进行 · 剩余 28 分钟",
                            title = "操作系统原理",
                            subtitle = "正心楼 304 · 李教授",
                            badge = { NextPillBadge(label = "08:00–09:45", tone = NextTone.PRIMARY, showDot = true) },
                        )
                    }
                }
            }
        }
    }
}
```

---

## 5. 4-Tab 信息架构与 `oh-my-hita-next` Preset 规范

完整的 4-Tab 路由分工、5 个 `ui-next-*` 插件的 `plugin.json` 清单契约（含宿主 `UiPluginManager.mainTabs()` 必填的 `mainTabs` 声明）以及可直接合入 `oh-my-hita/registry/presets/presets.json` 的标准 JSON 草案，请同时参阅同级架构规范文档：[`docs/oh-my-hita-next-spec.md`](oh-my-hita-next-spec.md)。
