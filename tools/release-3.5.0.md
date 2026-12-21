# 3.5.0 · Shiori / Readeck 书签稍后读 + restic REST Server 备份仓库

- 版本：`3.5.0` / `versionCode 292`
- 日期：2026-12-20
- APK：`build-350\app\outputs\apk\debug\app-debug.apk`，154,705,358 B
- SHA256：`eeca916d0706141259153a0a8426098b13191bf0ced7002204826b7a911eac93`

## 变更

### 新服务模板（`Templates.java`）
- **Shiori 书签稍后读（8094）**：内置 arm64 包（Gitee `tpl` 附件 `shiori_Linux_aarch64_1.8.0.tar.gz`），装到 `/opt/shiori`；apt 安装 `python3-bcrypt`，首次用临时端口初始化数据库后直接用 bcrypt 写入 `shiori` 账号随机强密码（默认 `gopher` 不再可用），生成 `.secret-key` 与 `.admin-pwd`；`serve.sh` 设置 `SHIORI_HTTP_ADDRESS=0.0.0.0:` + `SHIORI_HTTP_PORT=8094`（Shiori 服务端把地址和端口直接拼接，地址必须带结尾冒号）。
- **Readeck 稍后读（8095）**：内置 arm64 包（Gitee `tpl` 附件 `readeck-0.23.6-linux-arm64.gz`，Codeberg 原始二进制作兜底），装到 `/opt/readeck`；写 `config.toml`，首装用 `readeck user ... -password` 创建 `admin` 并生成 32 位随机强密码，运行中改密立即生效。
- **restic REST Server 备份仓库（8096）**：内置 arm64 包（Gitee `tpl` 附件 `rest-server_0.15.0_linux_arm64.tar.gz`），装到 `/opt/restic`；开启 `--private-repos` + `--htpasswd-file`，随机 32 位密码写入 `.admin-pwd` 与 bcrypt `.htpasswd`。

### 安全与 HTTPS（`MainActivity.java`、`assets/tpl/caddy-tls.sh`）
- `authMarkerOf` / `tplKeyOfDir` / `authNameOf` / `syncAuthMarkers` / `svcAuthCard` 覆盖三个新服务；详情页显示随机密码（Shiori 账号 `shiori`，Readeck/restic 账号 `admin`）并支持一键复制。
- `hardenShiori` / `hardenReadeck` / `hardenRestic` 纳入自动加固；`liveAuthProbe` 新增三项：Shiori `POST /api/v1/auth/login`（随机密码 200 含 token / 错误密码 400），Readeck `POST /login` 表单（随机密码 303 / 错误密码 401），restic `GET /admin/`（随机密码 405 / 错误/无密码 401）。
- HTTPS 反代端口：`:8464` Shiori、`:8465` Readeck（`header_up -Authorization` 剥离外层认证）；`:8466` restic（`caddy-tls.sh` 读取 `/opt/restic/.admin-pwd` 注入上游 Basic Auth，`.https-map` 使用 `auth:<hash>` 触发刷新）。

## 真机验证

- 一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19），3.5.0 / 292，`lastUpdateTime=2026-12-20 02:30:51`。
  - 三个模板均从服务商店安装成功并运行中（现已装 13 · 在跑 13）；Shiori 首次启动踩坑 `SHIORI_HTTP_ADDRESS=0.0.0.0` 少冒号导致监听地址拼成 `0.0.0.08094`，修复模板为 `0.0.0.0:` 后启动正常。
  - USB 转发实测：Shiori `/` 200，`POST /api/v1/auth/login` 随机密码 200 含 token、默认密码 `gopher` 400；Readeck `/` 303 跳登录，`POST /login` 随机密码 303、错误密码 401；restic `/admin/` 无认证 401、错误密码 401、随机密码 405，`POST /admin/rtest/?create=true` 200。
  - HTTPS 入口（`adb forward` + `curl -k`）：`:8464` / `:8465` / `:8466` 无认证 401，Caddy 外层 Basic Auth 与上游认证均按预期工作。
  - App 内安全体检：通过（13 个内置服务均已设随机强密码，HTTPS 服务入口 11 个）；实时验证 **通过 13 · 跳过 0**，Shiori / Readeck / restic 及 HTTPS :8464 :8465 :8466 全部 ✓。
- 二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）：仍在系统密码锁屏，无法无人值守解锁，自动安装 `stall: 25s 无进展`，当前仍为 3.4.98 / 290；待解锁后补装 3.5.0。
- frp 按用户要求继续暂停，本版未改动、未测试。

## Gitee

- 新建 Release v3.5.0，上传 `apk-manifest.json / apk.part0 / apk.part1`。
- 清理 v3.4.98 旧 APK 附件（保持最近两版 v3.4.99 与 v3.5.0），并清理 v3.4.54 旧站点附件（约 72 MB）腾出配额。
- `dist/app-update.json` 更新为 3.5.0 / 292（apkUrl 指向 v3.5.0 发布页）。
- `artifacts/_split.py` 指向 `build-350` / `apk-parts-3.5.0` / 3.5.0 / 292。