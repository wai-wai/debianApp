# 3.4.82 发版说明

- 版本：versionCode 274 / versionName 3.4.82
- APK：app-debug.apk，152,677,381 B，sha256 fb84810d56da76dc6aeab18828ad0ce2ab757fdff6bd7bea5c599d563e352a3a（clean 构建，双机已装 + 分卷上传的同一份）
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.82/apk.part0（83886080 B，sha256 98d6dedc7c6371c2bad00032f8925cb5ce2c110ca7fff0c1ad3c8e3edff67c2f）、apk.part1（68791301 B，sha256 b770d63b493b360c07568463e2a57afa2f69c74d7dd8f133924cb31a8b70bcd4）、apk-manifest.json

## 变更

1. **分享链接多格式解析（新建 `SubParser.java`）**：
   - 识别多种常见分享链接格式（含带 REALITY / WS / gRPC / TLS 等参数的变体，以及各类 SIP002 与旧式 base64 写法）；单行、多行或整段 base64 合集都认。
   - `parse()` 输出节点名（重名自动 `-2/-3`）+ 内联 YAML 片段；`looksLikeShare()` 在剪贴板粘贴、扫码、本地文件导入、手动输入四个入口统一判定。
2. **`share:` 订阅模式**：`mihomo` 预置 `sub` 存 `share:<原文>`（`SUB_SHARE_MARK` / `isShareSub()`）；弹层标题改「代理订阅 / 分享链接」并更新提示与 placeholder，预填时 share 模式去掉 `share:` 前缀。
3. **`applyMihomoSub()` 取代旧 `applySubToCfg()`**：
   - URL 模式且配置含 `# AGENTOS-SUB` → 只换锚点 url 行；URL 模式但配置是分享内联 → 还原为 `proxy-providers(type http)+proxy-groups(use:[sub])`。
   - 分享模式 → 解析节点后把 `proxies:` + `proxy-groups:`（PROXY(select) / AUTO(url-test)，显式 `proxies:` 列表用 `miYamlQ` 转义）直接内联写进 `config.yaml`，块首加 `# AGENTOS-SHARE` 标记，不再用 `type: file` provider（真机实测 mihomo 报 `fswatch: watch /opt/mihomo/providers no such file or directory`，PROXY 组只剩 COMPATIBLE；改内联后成功加载 6 个节点）。
   - `rewriteProxiesToRules` 正则改为 `(?ms)^(?:#[^\n]*\n)*(proxies:|proxy-providers:).*?(?=^rules:)`，切回 URL 模式时一并清掉块前残留的 `# AGENTOS-SHARE` 注释行。
4. **安装钩子**：`installTemplateGo` 里 `__SUB_URL__` 在分享模式下替换成空；`mihomo` 模板装完若为 share 模式，起服务前先 `applyMihomoSub` 写内联配置。
5. **分享模式 UI / 刷新**：`mihomoPanel` 读 `config.yaml` 判定 `shareMode=cfgText.contains("AGENTOS-SHARE")`，分享模式多一句说明；刷新按钮在分享模式为「重新加载节点（重启 mihomo 重新读配置）」（`svcInlineRun restart` + 延迟重试最多 6×1.2s），URL 模式保留「刷新订阅（让 mihomo 立刻重拉一次）」（PUT `/providers/proxies/sub`）；`fetchSubHealth` 在 provider 无节点时回退 GET `/proxies` 数 PROXY 组的非 DIRECT/COMPATIBLE 节点数；`promptMihomoSubForService` 切换后 3s 重画服务详情页（`renderSvcPage()`），模式说明/按钮/节点数随之更新。
6. **节点延迟持久化 + 定时刷新**：
   - `MIHOMO_PREF` 新增 `delays`（JSON 节点名→ms）与 `delays_at`；`miDelaysLine()` 生成「上次测速：MM-dd HH:mm\nA 107 ms · B 超时」；`miNowText()` 统一生成「当前节点：X · 137ms › 点这里换节点」。
   - `mihomoDelayCore(doSwitch)` 从旧测速拆出；`speedTestMihomo` 用 `doSwitch=true` 并落盘，`autoMeasureMihomo` 静默测（不切节点、无 toast）落盘并原地刷新。
   - 面板新增开关「节点延迟定时刷新：已开 / 已关」（`delay_auto`，默认开）；进面板时若无缓存或超过 10 分钟立刻静默复测；`scheduleMiDelayTick()` 面板创建 20s 后首次 tick，之后每 10 分钟静默测一次（只在面板可见且开关开着时）。

## 真机验证

- 一号机 2020ba9a（vivo V1921A Android 10，3.4.82 / 274）：
  - URL 订阅（本地 mock `http://127.0.0.1:8088/sub2.yaml`，3 个 MOCK 节点）：进详情页自动测速并回显「上次测速：12-19 … MOCK-TWO-A … · MOCK-TWO-B … · MOCK-TWO-C …」，当前节点 `MOCK-TWO-A · … › 点这里换节点`；`mihomo.xml` 写入 `delays` / `delays_at`；重进面板 20s 后 `delays_at` 被静默复测刷新。
  - 分享链接（6 协议合集 base64 推 `/sdcard/Download/share.txt` → 弹层「从本地文件导入」→ DocumentsUI 选文件）：「填好了，改过来」后 `config.yaml` 改写为内联 6 节点（6 个测试节点）+ `# AGENTOS-SHARE` 标记；mihomo 日志正常，`/proxies/PROXY` now=节点、all=6；3s 后详情页自动重画为分享模式文案 + 按钮「重新加载节点」+「分享节点生效 ✓ 6 个节点」，当前节点行可点开节点选择列表并切到列表里选中的节点。
  - 切回 URL（ADBKeyboard 输入 http 地址）：3s 后详情页重画为 URL 模式（无分享文案、按钮回到「刷新订阅」）；`config.yaml` 还原为 `proxy-providers(type http, url … # AGENTOS-SUB)+use:[sub]` 且 `# AGENTOS-SHARE` 残留被清除；prefs `sub` 回到 URL；面板「订阅生效 ✓ 3 个节点」、当前节点 MOCK-TWO-A；延迟缓存 `delays_at` 刷新为 10:04。
- 双机均装 3.4.82 / 274（一号机安装后已回归；二号机 lastUpdateTime 10:11:15——二号机首次装包时 vivo 风险检测页「网络链接超时」多出「已了解应用的风险检测结果」勾选框，需先勾选再点「继续安装」，`install-apk.ps1` 没自动勾选已手工点掉）。
- 二号机 KBUSQGGE998HH6R4：3.4.81 → 3.4.82 升级后概览正常（v3.4.82），影视站 8091 返回 200；一号机 8091 / 门户 8090 均 200。

## Gitee

- 新建 Release v3.4.82（id 1476936），上传 apk.part0 / apk.part1 / apk-manifest.json（附件 id 4228790 / 4228791 / 4228792）。
- 删除 v3.4.80（id 1476735）的 APK 附件（4228109 / 4228110 / 4228111），保持只留最近两版 APK：v3.4.81 与 v3.4.82。
- `dist/app-update.json` 现为 3.4.82 / 274（apkUrl 指向 v3.4.82 发布页）。