# 3.4.95 · 打开/复制优先走 HTTPS 加密入口（服务详情与概览联动）

- 版本：`3.4.95` / `versionCode 287`
- 日期：2026-12-19
- APK：`build-395\app\outputs\apk\debug\app-debug.apk`，153,476,529 B
- SHA256：`f2366e600d815337f08d403f42560249a8a31d8c30ac57f435f02e1f19738684`

## 变更

### 打开与复制优先 HTTPS（`MainActivity.java`）
- 新增 `httpsProxyPortForSvcPort(port)`：HTTPS 开启且 Caddyfile 里存在对应 `:<tlsPort> {` 反代块时，按登记服务返回其 HTTPS 反代端口（8449 起），否则 `-1` 回退原 HTTP 逻辑。
- 概览服务卡点「打开」：优先 `openSiteView("https://127.0.0.1:<tlsPort>/")`。App 内置 SiteView 已有 `onReceivedHttpAuthRequest` 自动用 `svcauth` 的 Caddy 随机密码做 Basic 认证、`onReceivedSslError` 按本机证书指纹放行，因此打开即自动认证、不跳系统浏览器；HTTPS 未开启或反代块未就绪时保持原逻辑。
- 服务详情页：`本机地址` 显示 `https://127.0.0.1:<tls>/ · HTTPS 加密 + Basic Auth`，`同 WiFi` 显示 `https://<lan>:<tls>/`（点一下复制的就是 https 地址）；长按服务行菜单「复制局域网地址」同口径复制 https。
- `svcAuthCard(key)` 末尾追加「HTTPS 加密入口 :<port> 已启用（外层 Basic Auth，账号密码同上）」。
- 概览「HTTPS 与证书」副标题改为「已开启 · 门户 8448 + 服务 HTTPS N + 影视站 8444 · 证书有效」；HTTPS 面板说明补充内置服务 HTTPS 入口（8449 起）与 App 内优先走 HTTPS。

### Gotify 反代静态资源兼容（`assets/tpl/caddy-tls.sh`）
- Gotify 前端为 Vite module/crossorigin 静态资源，未携带外层 Basic 凭据时会被 Caddy 401 拦成空白页。
- 仅对 Gotify（上游 5255）生成命名匹配器：`not path /static/* /favicon.ico` 才要求 `basic_auth`；首页 HTML、`/api` 及其余所有服务仍全部强制外层 Basic Auth。
- 实测一号机：`https://192.168.0.5:8450/` 无认证 401、`/static/index-CfGqDZHF.js` 无认证 200、`/api/health` 无认证 401、带正确密码首页 200；`8449` 无认证 401。

## 真机验证

- 一号机 `2020ba9a`（vivo V1921A，Android 10，LAN 192.168.0.5）：`lastUpdateTime=2026-12-19 20:42:07`，`versionName=3.4.95 / versionCode=287`。
  - 概览显示 `v3.4.95`；我的服务 9 个全部运行；Caddy 反代 7 块（8449–8455）且 Gotify 块带 `@protected` 静态资源放行。
  - 从概览点 qBittorrent「打开」→ App 内置浏览器标题「qBittorrent WebUI」，直接加载 HTTPS 8451 登录页（外层 Basic Auth 已自动通过）。
  - 服务详情：本机地址 `https://127.0.0.1:8450/ · HTTPS 加密 + Basic Auth`，同 WiFi `https://192.168.0.5:8450/`；点「同 WiFi」提示「已复制 https://192.168.0.5:8450/」；登录与安全卡显示「HTTPS 加密入口 :8450 已启用（外层 Basic Auth，账号密码同上）」；长按服务行菜单含「复制局域网地址」。
  - 说明：一号机系统 WebView 为 83.0.4103.106，Gotify/Memos 这类新版 Vite 前端在旧内核上会停在黑色加载壳（页面与静态资源均 200，非 401/证书问题）；qBittorrent、Caddy 导航页、苹果CMS 等均正常渲染。
- 二号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.158）：`lastUpdateTime=2026-12-19 20:42:27`，`versionName=3.4.95 / versionCode=287`。
  - 概览「HTTPS 与证书」副标题「已开启 · 门户 8448 + 服务 HTTPS 1 + 影视站 8444 · 证书有效」；我的服务 3 个中 Caddy、苹果CMS 运行中（qBittorrent 因采集长任务占槽未运行）。
  - 点 Caddy「打开」→ 内置浏览器加载 `https://127.0.0.1:8448/`（自动 Basic Auth），显示「服务导航 · AgentOS」，卡片带 `https` 标记。
- frp 按用户要求继续暂停，本版未改动、未测试 frp。

## Gitee

- 新建 Release v3.4.95，上传 `apk-manifest.json / apk.part0 / apk.part1`。
- 清理 v3.4.93 的旧 APK 附件（保持最近两版 v3.4.94 与 v3.4.95），v3.4.93 保留说明页。
- `dist/app-update.json` 更新为 3.4.95 / 287（apkUrl 指向 v3.4.95 发布页）。