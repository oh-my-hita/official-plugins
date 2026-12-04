# OH-MY-HITA Next 原创整合包架构与 Preset 规范 (`oh-my-hita-next`)

> 配套共享视觉系统与 `:next-design` 组件库说明见 [`docs/oh-my-hita-next-design-system.md`](oh-my-hita-next-design-system.md)。

---

## 1. 设计定位与兼容边界

- **整合包标识**：`oh-my-hita-next`（名称：`OH-MY-HITA Next`，最低宿主契约：`minHostApi: 15`）。
- **核心理念**：完全复用既有 T1 Core DEX 数据服务（`hita.core.timetable`、`hita.core.eas`、`hita.core.todo`、`hita.core.user`、`hita.core.resource`），以全新的 **4-Tab 精简底栏 + 二级聚合中心** 与统一的 `:next-design` Material 3 视觉语言打造原生体验。
- **共存红线**：绝不修改服务于 `hita-android-3.3.1`、`hita-l-1.5.3`、`hita-cute-1.6.0` 等历史复刻整合包的既有 `ui-*` 或 `core/*` 插件；所有新界面插件均使用独立命名空间 `com.stupidtree.hita.ui.next.<slug>` 与目录 `ui/ui-next-<slug>/`。

---

## 2. 4-Tab 信息架构（Information Architecture）

底栏固定为 **4 个主入口**，辅以 1 个按需唤起的作业与实验聚合二级中心（`ui-next-todo`）：

| 底栏顺序 | Tab 标题 | 插件目录 / Gradle 路径 | 插件 ID | 宿主内置图标 (`BuiltinTabIcons`) | 核心职责与跨插件联动 |
| :---: | :--- | :--- | :--- | :--- | :--- |
| **0** | **今日** | `ui/ui-next-today` (`:ui-ui-next-today`) | `com.stupidtree.hita.ui.next.today` | `builtin:today` | 正在进行/下一节课焦点 Hero 卡、今日课表时间线、临近 DDL 速览（联动 `hita.ui.next.todo`）、近期考试条、AI 助手快捷提问词（联动 `hita.ui.ai`） |
| **1** | **课表** | `ui/ui-next-timetable` (`:ui-ui-next-timetable`) | `com.stupidtree.hita.ui.next.timetable` | `builtin:timetable` | 现代周课表网格（`HorizontalPager` 手势切周、8 色矿物墨色课程块、重叠冲突角标、今日实时时间线、底部课程详情抽屉） |
| **2** | **学习** | `ui/ui-next-study` (`:ui-ui-next-study`) | `com.stupidtree.hita.ui.next.study` | `builtin:blog` | 校园与教务仪表盘：内嵌教务登录状态栏、`成绩与 GPA / 培养方案 / 空教室` 三段式工作台，顶栏直达 `hita.ui.next.todo` 作业与实验中心 |
| **3** | **我的** | `ui/ui-next-profile` (`:ui-ui-next-profile`) | `com.stupidtree.hita.ui.next.profile` | `builtin:navigation` | 社区/个人账号资料卡、外观与主题色板中心（深色开关、4 套配色预设、7 种主题风格、字体缩放预览）、核心服务自检与插件市场快捷入口 |
| *(二级页)* | *作业与实验* | `ui/ui-next-todo` (`:ui-ui-next-todo`) | `com.stupidtree.hita.ui.next.todo` | *(非底栏 Tab)* | 聚合 `Grader` 与 `GeniusTA` 作业实验：双源连接折叠条、按紧急度分组列表（逾期/24h/本周/长期/已完成）、一键联动课程资料检索（`ResourceDataService` / `HostUiService`） |

> **图标契约提示**：宿主 `BuiltinTabIcons.kt` 仅内置 `today`、`timetable`、`check`、`toys`、`blog`、`navigation`、`plugin` 共 **7** 个合法键名，严禁填写未注册的 `builtin:*` 名称。  
> **手势防冲突约定**：当预设声明 `"shell": "oh-my-hita-next"` 运行在 `PresetShellActivity` 时，`ui-next-timetable` 内部使用 `HorizontalPager` 消费横向滑动手势，子组件优先消费触摸事件即可自然屏蔽外层 Tab 切页手势，并预留 `NextDesign.spacing.dockClearance` (`88.dp`) 底部内边距避让悬浮 Dock。

---

## 3. 插件清单契约与状态降级矩阵（API 15 / Schema v2）

### 3.1 全部 5 个 `ui-next-*` 插件映射表

| Issue | Slug | 插件 ID (`ComposeUiPlugin.id`) | `entryClass` | `provides` & `capabilities` | `dependencies` (v2) | 是否声明 `mainTabs` |
| :---: | :--- | :--- | :--- | :--- | :--- | :---: |
| **#8** | `ui-next-today` | `com.stupidtree.hita.ui.next.today` | `com.stupidtree.hita.ui.next.today.NextTodayUiPlugin` | `["hita.ui.next.today"]` | `hita.core.timetable` (`^0.2.0`, required)<br>`hita.core.todo` (`^0.1.0`, optional)<br>`hita.core.eas` (`^0.3.0`, optional) | **是** (`order: 0`) |
| **#9** | `ui-next-timetable` | `com.stupidtree.hita.ui.next.timetable` | `com.stupidtree.hita.ui.next.timetable.NextTimetableUiPlugin` | `["hita.ui.next.timetable"]` | `hita.core.timetable` (`^0.2.0`, required) | **是** (`order: 1`) |
| **#10** | `ui-next-study` | `com.stupidtree.hita.ui.next.study` | `com.stupidtree.hita.ui.next.study.NextStudyUiPlugin` | `["hita.ui.next.study"]` | `hita.core.eas` (`^0.3.0`, required) | **是** (`order: 2`) |
| **#11** | `ui-next-todo` | `com.stupidtree.hita.ui.next.todo` | `com.stupidtree.hita.ui.next.todo.NextTodoUiPlugin` | `["hita.ui.next.todo"]` | `hita.core.todo` (`^0.1.0`, required)<br>`hita.core.resource` (`^0.1.0`, optional) | **否**（模态二级页） |
| **#12** | `ui-next-profile` | `com.stupidtree.hita.ui.next.profile` | `com.stupidtree.hita.ui.next.profile.NextProfileUiPlugin` | `["hita.ui.next.profile"]` | `hita.core.user` (`^0.1.0`, optional) | **是** (`order: 3`) |

### 3.2 `src/main/assets/plugin.json` 双兼容必填约定

每个 `ui-next-*` 插件的 `plugin.json` 必须满足以下三条校验门禁：
1. **v2 门禁**：`"schema": 2`、`"type": "ui"`、`"requiresApi": 15`、`"apiVersion": 15`、`"composeVersion": "1.9.4"`。
2. **能力双写且全小写**：`"provides"` 与 `"capabilities"` 数组内容必须**完全一致**且全小写（如 `["hita.ui.next.today"]`），以同时通过 `tools/plugin-manifest/validate.py`、`scripts/prepare_release_entry.py`、`oh-my-hita/registry/scripts/verify_registry.py` 以及宿主 `RuntimeUiService.open()` 路由。
3. **主底栏 Tab 注册字段（关键！）**：宿主 `UiPluginManager.mainTabs()` 仅将声明了 `mainTabs`（或 `hita.ui.mainTab`）的插件挂载进底栏。由于 `tools/plugin-manifest` 要求 capability 全小写，**4 个底栏主插件（`today` / `timetable` / `study` / `profile`）必须在 `plugin.json` 中显式声明 `mainTabs`**（`id` 与插件 `id` 一致），而二级页 `ui-next-todo` 不声明 `mainTabs`：

```json
{
  "schema": 2,
  "id": "com.stupidtree.hita.ui.next.today",
  "type": "ui",
  "name": "今日",
  "version": "0.1.0",
  "entryClass": "com.stupidtree.hita.ui.next.today.NextTodayUiPlugin",
  "apiVersion": 15,
  "requiresApi": 15,
  "composeVersion": "1.9.4",
  "capabilities": [
    "hita.ui.next.today"
  ],
  "provides": [
    "hita.ui.next.today"
  ],
  "mainTabs": [
    {
      "id": "com.stupidtree.hita.ui.next.today",
      "title": "今日",
      "order": 0,
      "capability": "hita.ui.next.today"
    }
  ],
  "dependencies": [
    {
      "capability": "hita.core.timetable",
      "version": "^0.2.0",
      "reason": "读取今日课程时间线与当前周次"
    },
    {
      "capability": "hita.core.todo",
      "version": "^0.1.0",
      "optional": true,
      "reason": "展示临近截止作业与实验提醒"
    },
    {
      "capability": "hita.core.eas",
      "version": "^0.3.0",
      "optional": true,
      "reason": "展示近期考试安排速览"
    }
  ]
}
```

### 3.3 零死胡同状态降级约定（Zero-Dead-End Degradation）

| 场景状态 | 标准组件 | 交互与降级行为要求 |
| :--- | :--- | :--- |
| **首次加载 (`DataState.STATE.NOTHING` / `syncing`)** | `NextLoadingSkeleton` | 展示柔和呼吸骨架屏，禁止白屏闪烁 |
| **未导入课表** | `NextEmptyState` | 提供主按钮调用 `HostUiService.KEY?.openImportTimetable(context)` 一键跳转课表导入 |
| **教务 / 待办账号未登录 (`NOT_LOGGED_IN` / `TOKEN_INVALID`)** | `NextCard` / `NextEmptyState` | 页面内嵌登录引导卡（`EasAuthService.login` / `TodoService` 登录弹窗），登录成功后即时刷新 |
| **可选依赖缺失（如未装 `todo-core`、`user-core`、`ui-ai`）** | 静默折叠或轻量 `NextPillBadge` | 不阻塞主页面渲染；跨插件跳转优先尝试 `hita.ui.next.*`，不可用时优雅回退至 `hita.ui.*` 或弹出温和提示 |
| **网络或解析异常 (`FETCH_FAILED` / `TodoError`)** | `NextErrorBanner` | 保留已有本地缓存数据，在顶部展示带「重试」按钮的非阻塞横幅 |

---

## 4. `oh-my-hita/registry/presets/presets.json` 标准 Preset JSON 草案

待 `#8`–`#12` 五个 `ui-next-*` 插件发版并同步分片清单后，可直接将以下条目追加至 `oh-my-hita/registry/presets/presets.json` 并运行 `scripts/build_index.py` 与 `scripts/verify_registry.py`：

```json
{
  "id": "oh-my-hita-next",
  "name": "OH-MY-HITA Next",
  "version": "0.1.0",
  "source": "OH-MY-HITA Original",
  "minHostApi": 15,
  "shell": "oh-my-hita-next",
  "author": "OH-MY-HITA",
  "repo": "https://github.com/oh-my-hita/official-plugins",
  "description": "OH-MY-HITA 原创现代整合包：采用 Quiet Craft 学院视觉语言与精简 4-Tab 架构（今日 / 课表 / 学习 / 我的），聚合课表、教务成绩、培养方案、空教室与作业实验。",
  "migration": [
    "timetable.ics"
  ],
  "tags": [
    "OH-MY-HITA",
    "next",
    "material3",
    "整合包"
  ],
  "plugins": [
    {
      "id": "com.stupidtree.hitax.timetable",
      "kind": "dex",
      "required": true
    },
    {
      "id": "com.stupidtree.hitax.eas",
      "kind": "dex",
      "required": true
    },
    {
      "id": "com.stupidtree.hita.plugin.todo",
      "kind": "dex",
      "required": true
    },
    {
      "id": "com.stupidtree.hitax.user",
      "kind": "dex",
      "required": false
    },
    {
      "id": "com.stupidtree.hitax.resource",
      "kind": "dex",
      "required": false
    },
    {
      "id": "com.stupidtree.hita.ui.next.today",
      "kind": "ui",
      "required": true
    },
    {
      "id": "com.stupidtree.hita.ui.next.timetable",
      "kind": "ui",
      "required": true
    },
    {
      "id": "com.stupidtree.hita.ui.next.study",
      "kind": "ui",
      "required": true
    },
    {
      "id": "com.stupidtree.hita.ui.next.profile",
      "kind": "ui",
      "required": true
    },
    {
      "id": "com.stupidtree.hita.ui.next.todo",
      "kind": "ui",
      "required": false
    },
    {
      "id": "com.stupidtree.hita.ui.ai",
      "kind": "ui",
      "required": false
    },
    {
      "id": "com.stupidtree.hita.ui.resource",
      "kind": "ui",
      "required": false
    }
  ],
  "tabs": [
    {
      "id": "com.stupidtree.hita.ui.next.today",
      "title": "今日",
      "order": 0,
      "iconAsset": "builtin:today",
      "required": true
    },
    {
      "id": "com.stupidtree.hita.ui.next.timetable",
      "title": "课表",
      "order": 1,
      "iconAsset": "builtin:timetable",
      "required": true
    },
    {
      "id": "com.stupidtree.hita.ui.next.study",
      "title": "学习",
      "order": 2,
      "iconAsset": "builtin:blog",
      "required": true
    },
    {
      "id": "com.stupidtree.hita.ui.next.profile",
      "title": "我的",
      "order": 3,
      "iconAsset": "builtin:navigation",
      "required": true
    }
  ]
}
```
