# 3.4.93 · 安全体检实时验证（口令与防爆破实打实校验）

- 版本：`3.4.93` / `versionCode 285`
- 日期：2026-12-19
- APK：`build-393\app\outputs\apk\debug\app-debug.apk`，153,473,850 B
- SHA256：`9da38adffe552ebf587953854abd2c083873f71148be9edffc8163e7dd3ed09e`

## 变更

### 安全体检实时验证（MainActivity.java）
- 安全体检弹窗新增「实时验证」按钮：对正在运行的内置服务实际发 HTTP 请求，而不是只看保存的口令标记。
- 每个服务校验两件事：随机口令/Secret 能通过（200/204），以及旧默认口令或无认证被拒（401/403/400 等）。
  - FileBrowser：`POST /api/login` 新密码 200、`admin/admin` 拒绝。
  - Gotify：`GET /current/user` Basic 新密码 200、默认密码拒绝。
  - qBittorrent：`POST /api/v2/auth/login`（带 Host 头表单）新密码 204/200、旧 `agentos123` 401。
  - Navidrome：`POST /auth/login` 新密码 200、默认密码拒绝。
  - Memos：ConnectRPC `SignIn` 新密码 200、默认 `admin` 400。
  - Caddy：`GET /` Basic 新密码 200、无认证 401。
  - mihomo：`GET /proxies` Bearer 200、无认证 401。
  - AdGuard Home：`GET /control/status` Basic 新密码 200、默认 `admin` 401。
  - 苹果CMS：首页实时探测 200/302（后台登录沿用加固流程校验）。
- 服务没在跑时明确显示「跳过实时验证」，不伪装成通过；有异常项时弹窗直接提供「立即加固」。
- 结果同时写入 App 日志（不含明文密码），便于回查。

## 真机验证

- 一号机 `2020ba9a`（vivo V1921A，Android 10）：`lastUpdateTime=2026-12-19 20:02:46`，`versionName=3.4.93 / versionCode=285`。
  - 安全体检 → 实时验证：**通过 9 · 跳过 0**。
  - Caddy 200/无认证 401；qBittorrent 204/旧默认 401；Gotify 200/默认 401；Navidrome 200/默认 401；mihomo 200/无认证 401；苹果CMS 首页 200；Memos 200/旧 400；AdGuard Home 200/旧 401；FileBrowser 200/旧默认 403。
- 二号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12）：`lastUpdateTime=2026-12-19 20:03:05`，`versionName=3.4.93 / versionCode=285`。
  - 安全体检 → 实时验证：**通过 1 · 跳过 2**；苹果CMS 首页 200；Caddy、qBittorrent 当前未运行（采集长任务占满 2/2 任务槽，服务保持停止），明确显示跳过，不伪造通过。
- frp 按用户要求继续暂停，本版未改动、未测试 frp。

## Gitee

- 新建 Release v3.4.93，上传 `apk-manifest.json / apk.part0 / apk.part1`。
- 清理 v3.4.91 的旧 APK 附件（保持最近两版 APK：v3.4.92 与 v3.4.93），v3.4.91 保留说明页。
- `dist/app-update.json` 更新为 3.4.93 / 285（apkUrl 指向 v3.4.93 发布页）。