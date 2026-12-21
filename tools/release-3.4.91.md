# 3.4.91 发版说明

- 版本：versionCode 283 / versionName 3.4.91
- APK：app-debug.apk，154,556,594 B，sha256 331b226c223d5f778a3592ee1d11ba193dfc695804b2baeabe10c5c0a323a04b（双机已装 + 分卷上传的同一份）
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.91/apk.part0（83886080 B，sha256 ba5893776c81f4221e5de48de191ef52c7a5a0a5b5131b2fabddb87c0ee4580e）、apk.part1（70670514 B，sha256 fc725b5c672cd3b9df2cd3ea507b7a17aa16c0dbfdd0cc1f1d5a71975f6b8907）、apk-manifest.json
- 构建：`.\gradlew.bat -I artifacts\_build391.gradle assembleDebug --offline -q`（buildDirectory 输出到 `build-391`）。

## 变更

### 3.4.91-A 网络体检历史趋势与当前源探测

- 测网记录保留最近多次结果，概览网络卡显示「近 N 次」并可点开历史列表；当前 apt 源探测纳入测网结论，明确区分「源连不上 / 国内镜像可连 / 国际站通不通」。

### 3.4.91-B 模板常用设置补全（Navidrome / qBittorrent / Memos）

- `CfgForm.java` 为 Navidrome 增加「音乐目录」（`ND_MUSICFOLDER`）、qBittorrent 增加「下载存到哪个目录」（`Session\DefaultSavePath`，支持同一配置里多处同步替换）、Memos 增加「笔记数据目录」（`--data`）。
- qBittorrent 老登记里「改配置」若仍指向 `serve.sh`，自动迁移为真正的 `qBittorrent.conf`；详情页常用设置表单与端口同步规则保持一致。

### 3.4.91-E 内置服务账号随机强密码与老装机自动加固（防爆破）

- 新装模板：FileBrowser、Gotify、qBittorrent、Navidrome、Memos、Caddy、mihomo、maccms 均改为随机强密码/Secret，仅在首次初始化时生成，重装保留已有数据库与密码；说明文案改为「随机密码详情页可看可复制」。
- 老装机自动迁移：`onResume` 与模板安装完成后自动检查已登记的受支持服务，补齐随机凭据并验证生效；迁移不覆盖已有用户自建账号（Navidrome/Memos/FileBrowser 等已有用户时跳过）。
  - Gotify：`POST /current/user/password` 轮换并同步 `serve.sh` 的 `GOTIFY_DEFAULTUSER_PASS`。
  - FileBrowser：停服务后用 CLI 更新/新增 admin 密码并重启，登录校验通过后落 `.admin-pwd`。
  - qBittorrent：生成 PBKDF2-HMAC-SHA512（10 万次、16B salt、64B hash）写入 `Password_PBKDF2`；按命令行特征 `qbittorrent-nox --profile=/opt/qbittorrent` 收掉旧进程再启动，旧默认密码立即失效。
  - Navidrome：`/auth/createAdmin` 建 admin 并 `/auth/login` 验证；已有用户不覆盖。
  - Memos：`POST /api/users` 建管理员后用 ConnectRPC `POST /memos.api.AuthService/SignIn`（`Connect-Protocol-Version: 1`、`passwordCredentials`）验证 200 才落盘。
  - Caddy：`caddy hash-password` 生成 bcrypt，写入 `:端口 {` 及 `:8448` TLS 块的 `basic_auth`，`validate` 通过才切换；旧无认证请求 401。
  - mihomo：配置写 `secret`，`/proxies` 带 Bearer 200、无认证 401，并收掉重复旧进程。
  - maccms：无 `.admin-pwd` 时用 bcrypt 更新 `mac_admin` 表并写入标记；后台旧密码失效。
- 详情页新增「登录与安全」卡（maccms 沿用专用卡、mihomo 在面板展示 Secret）：展示 admin + 随机密码并一键复制；`SiteView` 的 WebViewClient 对本地/私网地址自动回填 Basic Auth，App 内置浏览器打开 Caddy 无需再手输密码。
- 加固执行改走专用第 3 会话槽并异步拉起服务，不再排在长任务（采集）后面，也不会因 20 秒超时误杀刚启动的服务；已加固但未登记密码标记的服务（配置文件已带认证）保持原样。
- frp 按用户要求暂停：本版未改 frp 模板、未搭建/测试 frp；服务器与手机 SSL/HTTPS 统一收口留待后续。

## 真机验证

- 一号机 `2020ba9a`（vivo V1921A，Android 10）：`lastUpdateTime=2026-12-19 17:57:35`，`versionName=3.4.91 / versionCode=283`；9 个服务全部运行。HTTP 复测：FileBrowser 新密码 200 / 旧 admin 403；Gotify 新密码 200 / 旧 admin 401；qBittorrent 新密码 204 / 旧 agentos123 401；Navidrome 新密码 200 / 空账密 401；Memos SignIn 新密码 200 / 旧密码 400；Caddy 8088 新 Basic 200 / 无 auth 401；mihomo `/proxies` Bearer 200 / 无 auth 401；AdGuard 新密码 200 / 旧 admin 403；maccms 保留随机密码。详情页「登录与安全」卡（qBittorrent）、mihomo Secret 卡、App 内置浏览器自动认证打开 Caddy 导航页均截图验证。
- 二号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12）：`lastUpdateTime=2026-12-19 17:55:14`，`versionName=3.4.91 / versionCode=283`；老装机自动迁移完成：Caddy、qBittorrent、苹果CMS 均生成随机密码标记（`.admin-pwd`），Caddyfile 8088/8448 双块 `basic_auth`、qBittorrent.conf 新 `Password_PBKDF2`、maccms 后台新密码登录成功（后台管理中心）旧密码失败；maccms 首页 200、后台 302 正常。

## Gitee

- 新建 Release v3.4.91，上传 apk-manifest.json / apk.part0 / apk.part1。
- 删除 v3.4.89 的三个旧 APK 附件，只留最近两版 APK：v3.4.90 与 v3.4.91。
- `dist/app-update.json` 更新为 3.4.91 / 283（apkUrl 指向 v3.4.91 发布页）。