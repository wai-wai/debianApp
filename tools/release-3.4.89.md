# 3.4.89 发版说明

- 版本：versionCode 281 / versionName 3.4.89
- APK：app-debug.apk，154,495,678 B，sha256 ffd8e8941ca470031dadd506819959ad81978a587a6fac94a4902ffbb968bb77（双机已装 + 分卷上传的同一份）
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.89/apk.part0（83886080 B，sha256 1f2ba9deeec4b4f891948d01ec5a207074577542a5681f7e332eeab35cdf429c）、apk.part1（70609598 B，sha256 5b8a26ea39014e17408e75a3c0513ebe3505f762eeeac2cec5c8a7c2d681d769）、apk-manifest.json
- 构建：`.\gradlew.bat -I artifacts\_build389.gradle assembleDebug --offline -q`（旧 `app\build` 下 APK 被本机进程占用，buildDirectory 改到 `build-389`）。

## 变更

1. **HTTPS / SSL 与统一导航联动**（`MainActivity.java`、`assets/tpl/caddy-tls.sh`、`assets/tpl/https-toggle.sh`、`assets/tpl/caddy-portal.html`）：
   - 新增 `https-toggle.sh on|off`：一处开关统一刷新证书（SAN 含当前局域网 IP）、nginx 门户 8443 / 影视站 8444 与 Caddy 统一导航 8448；`caddy-tls.sh` 在 Caddyfile 标记块挂 `:8448 { tls ... }` 并自动写入全局 `auto_https disable_redirects`（Android 非 root 不能绑 80，避免 Caddy 因自动跳转整个起不来）；关闭时彻底去掉标记块与全局行并恢复 http 8088。
   - Caddy 导航页模板支持 `isTlsPage`：https 页面下带 `tls` 字段的入口自动换成 `https://<host>:tls`（苹果CMS 自动走 8444），显示 `https` 徽标并跳过混合内容探针；CA 证书同时放到 `/opt/caddy/www/agentos-ca.crt` 可下载。
   - App 内影视站详情、Caddy 详情、首页 / 我的「HTTPS 与证书」统一卡与弹窗：显示开启状态、三个 HTTPS 入口、证书有效期与指纹，可一键开 / 关、内置浏览器打开、复制 CA 地址；`openLocalUrl` 与「看片」在 HTTPS 开启时自动走 https 本地地址。
   - 关闭时若 Caddy 未在跑也会重新拉起，保证 8088 http 入口照旧可用。
2. **内置 SSH 远程登录（默认关闭）**（`MainActivity.java`、`assets/ssh/*`）：
   - 内置 Debian bookworm arm64 的 `dropbear`、`dropbearkey`、`libtomcrypt.so.1`、`libtommath.so.1`（仅开启时释放到 rootfs，默认不占空间、不监听端口）。
   - 新增「SSH 远程登录」卡（首页常用操作 + 我的→远程访问）与卡片式弹窗：默认显示已关闭；开启后端口 2222、用户 root、自动生成随机 12 位密码并展示地址 / 命令，支持复制命令 / 复制密码 / 重置密码 / 关闭；关闭后端口立刻不可连；下次打开 App 时若此前明确开启过会自动恢复。
   - 首次开启用 `dropbearkey` 生成 ed25519 主机密钥（失败回退 rsa 2048）；root 密码用 `openssl passwd -6` 直接更新 `/etc/shadow`（Android 用户态里 `chpasswd` 走 PAM 会报 System error）；修复启动命令 `&;` 语法错误。
3. **真机验证（一号机 2020ba9a，Android 10，3.4.89 / 281）**：
   - HTTPS 开：弹窗显示「已开启 · 统一导航 8448 / 门户 8443 / 影视站 8444」，实测 `8088`、`8448`、`8443`、`8444`、`8091` 全部 HTTP 200；App 内置浏览器打开 `https://192.168.0.5:8448/` 正常渲染导航页，「苹果CMS 影视站」自动显示 `:8444 https` 并标绿（`https-dialog-on.png` / `https-portal-inapp.png`）。
   - HTTPS 关：弹窗回到「未开启」，`8448/8443/8444` 均 000，`8088/8091` 仍 200；再次开启恢复全部 200；Caddyfile 含 `auto_https disable_redirects # AGENTOS-TLS-GLOBAL` 与 8448 标记块。
   - SSH：默认关闭（2222 不通）；点开启后弹窗显示「SSH 运行中 · 端口 2222」、地址 / 用户 / 密码 / 命令；PC 用该密码真实 SSH 登录成功执行 `id`、`uname -m` 返回 `uid=0(root)`、`aarch64`；点关闭后 2222 立刻不可连（`ssh-dialog-off.png` / `ssh-dialog-on.png`）。
4. **二号机（KBUSQGGE998HH6R4，Android 12，3.4.89 / 281）**：
   - 安装 `lastUpdateTime` 15:31:21，启动概览显示新卡片入口与 3.4.89；三项服务正常；在 App 内开启 HTTPS 后 `8088/8448/8443/8444/8091` 全部 200（`phone2-home.png` / `phone2-https.png`）。

## Gitee

- 新建 Release v3.4.89，上传 apk-manifest.json / apk.part0 / apk.part1。
- 删除 v3.4.87（id 1478034）的三个 APK 附件，只留最近两版 APK：v3.4.88 与 v3.4.89。
- `dist/app-update.json` 更新为 3.4.89 / 281（apkUrl 指向 v3.4.89 发布页）。