# OH-MY-HITA Official Plugins — AI & 社区开发约定

- **单插件边界**：只改你认领的 `core/<slug>/` 或 `ui/<slug>/`，禁止跨插件相互直接依赖；只能通过 `io.github.kajimi16.ohmyhita:plugin-sdk` 契约交互。
- **API 兼容红线**：`HITA_API_VERSION = 15` 在宿主侧冻结；UI 插件仅 `compileOnly` 引用 Compose 与 `plugin-sdk`。
- **增量验证**：
  ```bash
  ./gradlew :<group>-<slug>:<packageDexDist|packageUiDist>
  python -B scripts/test_scaffold.py
  python -B scripts/verify_no_pii.py --staged
  ```
- **隐私红线**：严禁提交真实学号、密码、Cookie、Token、课表缓存或个人 API Key；PR 标题使用约定前缀（`fix:` / `feat:` / `plugin:` / `ci:` / `docs:`）。
