# 3.4.99 · Vaultwarden / ntfy / Radicale + 安全加固与 HTTPS 统一入口

- 版本：`3.4.99` / `versionCode 291`
- 日期：2026-12-20
- APK：`build-399\app\outputs\apk\debug\app-debug.apk`，154,694,826 B
- SHA256：`950e0c84d9a676552326bfb39a682f5ba69aeed7e1890111d9126a62dbd48e28`

## 变更

### 新服务模板（`Templates.java`）
- **Vaultwarden 密码库（8222）**：内置 arm64 包（Gitee `tpl` 附件 `vaultwarden-arm64.tar.gz`），`/opt/vaultwarden`，管理后台令牌存 `.admin-pwd`；首账号注册后后台定时检查 `users` 表，发现用户即重启并永久关闭 `SIGNUPS_ALLOWED`。
- **ntfy 消息推送（8093）**：内置 arm64 包（`ntfy_2.38.4_linux_arm64.tar.gz`），`/opt/ntfy`；首次安装生成 `server.yml`（`base-url` 跟随本机局域网 IP、`auth-file`、`deny-all`、`behind-proxy`），创建 `admin` 角色管理员并生成随机强密码。
- **Radicale 日历/通讯录（5232）**：真机踩坑——Debian `radicale` 包 postinst 调 `adduser/groupadd` 在 Android 沙箱报 `Cannot open audit interface - aborting.`；改为 apt 仅装 `python3-radicale python3-bcrypt python3-passlib`，`serve.sh` 用 `exec python3 -m radicale --config /opt/radicale/config` 绕开 postinst，bcrypt 随机强密码 + `owner_only` 权限。

### 安全与 HTTPS（`MainActivity.java`、`assets/tpl/caddy-tls.sh`）
- `authMarkerOf` / `tplKeyOfDir` / `authNameOf` / `syncAuthMarkers` / `svcAuthCard` 覆盖三个新服务；详情页显示管理令牌或 admin 随机密码，可一键复制。
- `hardenVaultwarden` / `hardenNtfy` / `hardenRadicale` 纳入自动加固；`liveAuthProbe` 新增三项：Vaultwarden `POST /admin` 表单令牌校验（200 vs 401），ntfy `/v1/account` Basic（200 vs 401），Radicale `/admin/`（无认证 401、随机密码 403）。
- HTTPS 反代端口：`:8461` Vaultwarden（`header_up -Authorization` 剥离外层认证）、`:8462` ntfy 与 `:8463` Radicale（`caddy-tls.sh` 读取各自 `.admin-pwd` 注入上游 Basic Auth，`.https-map` 用 `auth:<hash>` 触发签名刷新）。

## 真机验证

- 一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19），3.4.99 / 291，`lastUpdateTime=2026-12-20 01:44:52`。
  - 三个模板均从服务商店安装成功：Vaultwarden、ntfy 运行中（内存约 20 MB 级别），Radicale 运行中（约 28 MB）；详情页登录卡与随机密码显示正常。
  - 实时验证（绕过 USB 端口转发）：Vaultwarden `/` 200 / 错误令牌 401；ntfy `/v1/account` 随机密码 200 / 错误密码 401；Radicale `/admin/` 随机密码 403 / 无认证 401。
  - HTTPS（`adb forward` 本地实测）：`:8461` 无认证 401 → Caddy 认证 200；`:8462` 无认证 401 → Caddy 认证 200；`:8463` 无认证 401 → Caddy 认证 403。
  - App 内安全体检实时验证：「通过 9 · 跳过 1」（qBittorrent 已停止跳过）；三个新服务及其 HTTPS 入口全部 ✓。
  - 修复真机残留：Radicale 首次失败在 dpkg 留下 `radicale` / `ssl-cert` half-configured；已将失败包从 rootfs dpkg status 清除后重装修复（新模板不再依赖这两个包；未来遇到 `adduser` 类包同样优先选无 postinst 的替代包）。
- 二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）：停在系统密码锁屏（人脸解锁提示光线太暗，尝试唤醒/滑动/重试无效），自动安装 3.4.99 `stall: 25s 无进展`，当前仍为 3.4.98 / 290；待解锁后补装。
- frp 按用户要求继续暂停，本版未改动、未测试。

## Gitee

- 新建 Release v3.4.99，上传 `apk-manifest.json / apk.part0 / apk.part1`。
- 清理 v3.4.97 的旧 APK 附件（保持最近两版 v3.4.98 与 v3.4.99）。
- `dist/app-update.json` 更新为 3.4.99 / 291（apkUrl 指向 v3.4.99 发布页）。
- `artifacts/_split.py` 指向 `build-399` / `apk-parts-3.4.99` / 3.4.99 / 291。