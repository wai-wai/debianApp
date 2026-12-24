# Release 3.5.101 · 服务商店新增 ttyd / CyberChef / PocketBase / ddns-go

- 日期：2026-12-24
- 版本：`versionName 3.5.101` / `versionCode 393`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.101`（ID `1504054`，tag `v3.5.101` 指向 `393b570`）
- APK：191,146,605 B，sha256 `4ce1439f7774f26b531be8b5a62d5f6fb85bf37eb0b8b913ef3e6ccf473dddfd`
- 在线验证机：五号机 `2020ba9a`（vivo V1921A，Android 10，IP `192.168.0.5`），clean 重编最终包安装 3.5.101 / 393，lastUpdateTime `2026-12-24 09:16:10`

## 变更

1. **服务商店扩充到 58 个模板 / 6 类**：新增「ttyd 网页终端」（`:8129`，归入监控运维）、「CyberChef 编解码工具箱」（`:8130`，归入开发网站）、「PocketBase 轻量后端」（`:8131`，归入开发网站）与「ddns-go 动态域名」（`:8132`，归入网络安全）；`Templates.java` 与 `MainActivity.java` 补齐商店图标、凭据标记、目录/服务名识别、登录说明卡与门户元数据。
2. **ttyd 网页终端（固定 1.7.7）**：模板下载 arm64 单文件 `ttyd.aarch64`，目录 `/opt/ttyd`，生成 `/opt/ttyd/.admin-pwd` 随机强密码，`start.sh` 以 `ttyd -p 8129 -i 0.0.0.0 -c "admin:$P" ...` 启动（HTTP Basic 认证）；浏览器里直接执行 Debian 命令、看日志、改文件。真机 after 日志 `TTYD-OK`，匿名访问 401，Basic `admin:<随机密码>` 返回 200，服务日志显示 `Listening on port: 8129`。
3. **CyberChef 编解码工具箱（固定 v11.7.0）**：模板下载发布 zip `CyberChef_2380912b8dc8bff57db7bee5826f03ce1ea9cbba.zip`（约 85 MB），APT 安装 `unzip php8.2-cli`，after 解压并复制 `CyberChef_v11.7.0.html` 为 `index.html`，生成 `/opt/cyberchef/.admin-pwd` 随机强密码；新增 `router.php` 做 HTTP Basic 认证，`start.sh` 以 `php -S 0.0.0.0:8130 -t /opt/cyberchef /opt/cyberchef/router.php` 启动。真机安装运行（内存约 28.9 MB），匿名访问 401，Basic 认证返回 200（75,001 B HTML，title 命中 CyberChef），`/assets/main.css` 返回 200 `text/css`。
4. **PocketBase 轻量后端（固定 v0.40.6）**：模板下载 arm64 zip 并解压 `pocketbase` 到 `/opt/pocketbase`，生成 `/opt/pocketbase/.admin-pwd` 随机强密码；after 执行 `./pocketbase superuser create admin@pocketbase.local "$P" --dir /opt/pocketbase/pb_data` 并写入 `.admin-created` 标记；`start.sh` 以 `./pocketbase serve --http=0.0.0.0:8131 --dir=/opt/pocketbase/pb_data` 启动。真机运行中（内存约 22.9 MB，目录 31.3 MB / 13 文件），`/api/health` 返回 200 `{"message":"API is healthy.","code":200,...}`，`/_/` 返回 200；`POST /api/collections/_superusers/auth-with-password` 使用 `admin@pocketbase.local` + `.admin-pwd` 登录成功返回 record（根路径 `/` 404 属正常，无首页）。
5. **ddns-go 动态域名（固定 v6.18.3）**：模板下载 arm64 tar.gz 仅解出 `ddns-go` 到 `/opt/ddns-go`，生成 `/opt/ddns-go/.admin-pwd` 随机强密码，初始写入 `/opt/ddns-go/config.yaml`（`Username: admin`、`Password: <随机>`、`NotAllowWanAccess: false`、`Lang: zh`）；`start.sh` 以 `./ddns-go -l :8132 -f 300 -c /opt/ddns-go/config.yaml` 启动。真机运行中（内存约 6.3 MB，目录 14.5 MB / 5 文件），`GET /` 返回 307 跳转 `/login`，`GET /login` 200；`POST /loginFunc` JSON `{"Username":"admin","Password":"<随机密码>"}` 返回 200 `{"Code":200,"Msg":"登录成功",...}` 并下发 `Set-Cookie: token=...`。
6. **修复 ttyd 详情页误报告警**：ttyd 日志含 `lws_socket_bind: source ads 0.0.0.0`，被 `SVC_ERR_RULES` 的过宽规则 `{"bind: ", "端口被别的程序占着", ...}` 误命中，导致运行中却显示黄色告警；已删除该条规则，保留 `address already in use` / `failed to bind` 等精确规则。重编重装后 ttyd 详情页告警消失。
7. **版本与构建**：`app/build.gradle.kts` 升至 `versionCode 393` / `versionName "3.5.101"`；`artifacts/_split.py` 指向 build-35101 / apk-parts-3.5.101 / 3.5.101 / 393；clean 构建 APK 191,146,605 B（sha256 `4ce1439f7774f26b531be8b5a62d5f6fb85bf37eb0b8b913ef3e6ccf473dddfd`），按 16 MB 分卷共 12 卷（part0 ~ part11，part11 为 6,597,229 B）。

## 真机验证

- 五号机 `2020ba9a`（vivo V1921A，Android 10，1080×2340）先用候选 393 包从 3.5.92 升级，再在商店搜索并逐个安装 4 个模板，均安装成功；重编后再次安装最终 3.5.101 / 393 包，`RESULT: OK versionName=3.5.101 / versionCode=393`，`lastUpdateTime=2026-12-24 09:16:10`。
- ttyd：运行中（端口 8129），详情页无黄色告警，`admin` 随机密码卡片正常；主机复查 `8129` 匿名 401 / Basic 200。
- CyberChef：运行中（端口 8130，内存约 28.9 MB），`admin` 随机密码卡片正常；主机复查 `8130` 匿名 401 / Basic 200。
- PocketBase：运行中（端口 8131，内存约 22.9 MB），详情页显示登录邮箱 `admin@pocketbase.local` 与随机密码；主机复查 `8131 /api/health` 返回 200。
- ddns-go：运行中（端口 8132，内存约 6.3 MB），`admin` 随机密码卡片正常；主机复查 `8132` 返回 307 跳转 `/login`，登录接口成功。
- 重装后概览页显示「Debian 环境 · arm64 用户态 · v3.5.101」，有 75.16 GB 分区剩余 / 4.90 GB rootfs；商店计数在后台服务发现完成后显示已装约 42 / 在跑约 40（刚重装启动瞬间短暂显示「已装 1 · 在跑 1」属正常）。

## 分卷与上传

- `apk-manifest.json`：4314414，2,032 B，sha256 `e09d3ee831dc84dad92504c2d6bfca90c69c5602d2080e6c6d67286537b993c3`
- `apk.part0`：4314417，16,777,216 B，sha256 `a0e6d4d8d6bc4d66520f4cef3fb8434ef568ae2d0a52c2391a5b3421955b7547`
- `apk.part1`：4314420，16,777,216 B，sha256 `8971daf933f2f78e2da2ce8e097be494d1dabb27ddbc1667cd4ac48043e92c51`
- `apk.part2`：4314423，16,777,216 B，sha256 `15c321848167da448c10f962667908067f5ea38b3b37f80b1e585777cdcb854c`
- `apk.part3`：4314424，16,777,216 B，sha256 `4108cf8461cb6611c29932d1497dc583fe0acb4af62e7ffeaf3a8c8127dbf672`
- `apk.part4`：4314429，16,777,216 B，sha256 `e4a076f7115bcb0d002bfbbc3829d0aeaaddfbc2b03fa027aea79c1d23ede6bc`
- `apk.part5`：4314432，16,777,216 B，sha256 `aae45f84ac57ebdaa1f61f9f4020f3356b561b8a85e597a341ec8519a26adeb2`
- `apk.part6`：4314443，16,777,216 B，sha256 `5d54aec8e89ff7f2497d58009073482e0f2b997b03774166b0fb6a294916436b`
- `apk.part7`：4314444，16,777,216 B，sha256 `caac1747c5d295afeca115c9d39f10e66727859984060c41af374521a967f061`
- `apk.part8`：4314445，16,777,216 B，sha256 `9d5cb3f186669114aac847f2b546fb2985f30a9c7a6069b182611f4ddbea6023`
- `apk.part9`：4314453，16,777,216 B，sha256 `63532cf9e847d947f327bb5f5db6616a2b5296704b89a2e958fe7c2ab656e4d7`
- `apk.part10`：4314454，16,777,216 B，sha256 `30ea40103bbb5d077cf69cbc4a8767bc45904eb8b5432d544c247402cadf91e8`
- `apk.part11`：4314455，6,597,229 B，sha256 `7125948a9cb1ba23dcef4964d739e7dbe252bde089091bed86411e1b43ff4438`

上传前删除 v3.5.100 的 13 个旧 APK 附件（4310813、4310814 ~ 4310822、4310824 ~ 4310826）释放配额；当前仓库 APK 附件仅保留最新 `v3.5.101` 的 13 个分卷（rootfs / tpl / lib 模板资源附件仍保留）。

匿名下载校验：13 个附件全部 HTTP 200，大小与本地一致；下载后逐卷 sha256 与本地完全一致，12 卷合并后 191,146,605 B，整包 sha256 `4ce1439f7774f26b531be8b5a62d5f6fb85bf37eb0b8b913ef3e6ccf473dddfd` 与 `apk-manifest.json`、clean 构建 APK 一致。临时 CORS 上传服务已停止并清理脚本与校验文件。

## 截图

- `artifacts/3.5.101/ttyd-detail.png`：ttyd 网页终端详情页，端口 8129 运行中，`admin` 随机密码卡片，无黄色告警、无键盘遮挡
- `artifacts/3.5.101/cyberchef-detail.png`：CyberChef 编解码工具箱详情页，端口 8130 运行中，`admin` 随机密码卡片，无键盘遮挡
- `artifacts/3.5.101/pocketbase-detail.png`：PocketBase 轻量后端详情页，端口 8131 运行中，登录邮箱 `admin@pocketbase.local` 与随机密码卡片，无键盘遮挡
- `artifacts/3.5.101/ddnsgo-detail.png`：ddns-go 动态域名详情页，端口 8132 运行中，`admin` 随机密码卡片，无键盘遮挡
- `artifacts/3.5.101/home.png`：3.5.101 启动后的概览页（arm64 用户态 · v3.5.101）