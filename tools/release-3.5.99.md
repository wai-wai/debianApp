# Release 3.5.99 · 服务商店新增 MicroBin / Miniserve / RSS-Bridge

- 日期：2026-12-23
- 版本：`versionName 3.5.99` / `versionCode 391`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.99`（ID `1502470`，tag `v3.5.99` 指向 `61ccd4e`）
- APK：191,146,601 B，sha256 `3a25c4b74f215f7d97c8cbcaa2257f245e122199c48ae46c6f61fd8ee1eb55bd`
- 在线验证机：V1986A `KBUSQGGE998HH6R4`（vivo V1986A Android 12，包名 `com.agentos.vmprobe`），clean 安装 3.5.99 / 391，lastUpdateTime `2026-12-23 22:07:40`

## 变更

1. **服务商店扩充到 51 个模板 / 6 类**：新增「MicroBin 临时分享」（`:8123`）、「Miniserve 局域网文件分享」（`:8124`）与「RSS-Bridge 信息源生成」（`:8125`）；`Templates.java` 与 `MainActivity.java` 补齐商店图标、凭据标记、目录/服务名识别、登录说明卡与门户元数据。
2. **MicroBin 临时分享（固定 v2.1.0）**：单二进制 arm64 musl + SQLite，目录 `/opt/microbin`，支持文本/文件/短链接分享、过期与阅后即焚、二维码；after 解压 `microbin` 可执行文件并生成 `/opt/microbin/.admin-pwd`（16 位随机 hex），`start.sh` 以 `-p 8123 -b 0.0.0.0 --data-dir /opt/microbin/data --auth-basic-username admin --auth-basic-password "$P" --auth-admin-username admin --auth-admin-password "$P" --title "MicroBin 临时分享" --disable-telemetry --disable-update-checking` 启动；真机 after 日志 `MICROBIN-OK`，匿名访问 401，Basic `admin:<随机密码>` 返回 200（标题 `MicroBin 临时分享`），运行日志正常显示 `MicroBin starting on http://0.0.0.0:8123`。
3. **Miniserve 局域网文件分享（固定 v0.35.0）**：单二进制 arm64 musl 约 2.1 MB，目录 `/opt/miniserve`，支持网页上传/下载、二维码、在线打包 ZIP、内置 Basic Auth；生成 `/opt/miniserve/.admin-pwd`，`start.sh` 以 `-p 8124 -a "admin:$P" -u -q -z -o rename -t "Miniserve 局域网文件分享" /opt/miniserve/files` 启动；真机 after 日志 `MINISERVE-OK`，匿名访问 401，Basic 返回 200（标题 `Miniserve 局域网文件分享`），服务日志 0 字节、详情页无告警。
4. **RSS-Bridge 信息源生成（固定 2026-12-19）**：PHP 8.2 应用，把无 RSS 网站生成 RSS 源配合 FreshRSS 使用，目录 `/opt/rssbridge`；APT 安装 `unzip php8.2-cli php8.2-sqlite3 php8.2-mbstring php8.2-intl php8.2-gd php8.2-zip php8.2-curl php8.2-xml php8.2-bcmath curl`；after 解压发布包、保留 `rssbridge.zip` 缓存，复制 `config.default.ini.php` 为 `config.ini.php` 并设 `timezone = "Asia/Shanghai"`，生成 `/opt/rssbridge/.admin-pwd`；若 `vendor/autoload.php` 不存在则通过阿里云镜像或 getcomposer.org 下载 composer.phar 执行 `COMPOSER_ALLOW_SUPERUSER=1 php composer.phar install --no-dev --no-interaction --prefer-dist --optimize-autoloader --no-progress`，随后删除 composer.phar；RSS-Bridge 无内置登录，新增 `router.php` 做 HTTP Basic 认证（`admin` + `.admin-pwd`，兼容 `PHP_AUTH_USER/PW` 与 `Authorization: Basic` 回退解析），通过后静态文件 `return false`、其余 `require index.php`；`php -S 0.0.0.0:8125 -t /opt/rssbridge /opt/rssbridge/router.php` 启动；真机 after 日志 `RSSBRIDGE-OK`，匿名访问 401，Basic 返回 200（标题 `RSS-Bridge`）。
5. **版本与构建**：`app/build.gradle.kts` 升至 `versionCode 391` / `versionName "3.5.99"`；`artifacts/_split.py` 指向 build-3599 / apk-parts-3.5.99 / 3.5.99 / 391；clean 构建 APK 191,146,601 B（sha256 `3a25c4b74f215f7d97c8cbcaa2257f245e122199c48ae46c6f61fd8ee1eb55bd`），按 16 MB 分卷共 12 卷（part0 ~ part11，part11 为 6,597,225 B）。

## 真机验证

- V1986A（`KBUSQGGE998HH6R4`）clean 安装 3.5.99 / 391 成功，`dumpsys package` 显示 `versionName=3.5.99`、`versionCode=391`、`lastUpdateTime=2026-12-23 22:07:40`；概览页显示「Debian 环境 · arm64 用户态 · v3.5.99」，商店显示 `51 个模板 · 6 类`。
- MicroBin：真机运行中（端口 8123），目录 `/opt/microbin`，详情页显示端口 8123 运行中与 `admin` 随机密码卡片；匿名访问 401，Basic `admin:<随机密码>` 200，标题 `MicroBin 临时分享`。
- Miniserve：真机运行中（端口 8124），目录 `/opt/miniserve`，详情页显示端口 8124 运行中与 `admin` 随机密码卡片；匿名访问 401，Basic 200，标题 `Miniserve 局域网文件分享`。
- RSS-Bridge：真机运行中（端口 8125），目录 `/opt/rssbridge`，详情页显示端口 8125 运行中与 `admin` 随机密码卡片；匿名访问 401，Basic 200，标题 `RSS-Bridge`；最终模板安装后清理 `composer.phar`。
- 升级覆盖安装后三个服务自启正常（`8123 / 8124 / 8125` 均响应 401）。
- 五号机 `2020ba9a` 离线，本版未在五号机验证；其他在线手机晚上统一回归。

## 分卷与上传

- `apk-manifest.json`：4309817，2,031 B，sha256 `f4b4db960f8161a3a19a5cb115e9c9a75cb39ccd21da16c768a32b2a079788f9`
- `apk.part0`：4309822，16,777,216 B，sha256 `fb426dfa0dc4e2077db23642b27172f2ea831a12d7ea08143b251b82a2bfd02a`
- `apk.part1`：4309826，16,777,216 B，sha256 `8971daf933f2f78e2da2ce8e097be494d1dabb27ddbc1667cd4ac48043e92c51`
- `apk.part2`：4309829，16,777,216 B，sha256 `15c321848167da448c10f962667908067f5ea38b3b37f80b1e585777cdcb854c`
- `apk.part3`：4309836，16,777,216 B，sha256 `4108cf8461cb6611c29932d1497dc583fe0acb4af62e7ffeaf3a8c8127dbf672`
- `apk.part4`：4309837，16,777,216 B，sha256 `e4a076f7115bcb0d002bfbbc3829d0aeaaddfbc2b03fa027aea79c1d23ede6bc`
- `apk.part5`：4309838，16,777,216 B，sha256 `aae45f84ac57ebdaa1f61f9f4020f3356b561b8a85e597a341ec8519a26adeb2`
- `apk.part6`：4309840，16,777,216 B，sha256 `5d54aec8e89ff7f2497d58009073482e0f2b997b03774166b0fb6a294916436b`
- `apk.part7`：4309842，16,777,216 B，sha256 `caac1747c5d295afeca115c9d39f10e66727859984060c41af374521a967f061`
- `apk.part8`：4309843，16,777,216 B，sha256 `9d5cb3f186669114aac847f2b546fb2985f30a9c7a6069b182611f4ddbea6023`
- `apk.part9`：4309849，16,777,216 B，sha256 `63532cf9e847d947f327bb5f5db6616a2b5296704b89a2e958fe7c2ab656e4d7`
- `apk.part10`：4309853，16,777,216 B，sha256 `30ea40103bbb5d077cf69cbc4a8767bc45904eb8b5432d544c247402cadf91e8`
- `apk.part11`：4309854，6,597,225 B，sha256 `13a2e89b5861b307aa11d87d742bcef1d30df94677f5bc9b1cd5f35ea7220125`

上传前删除 v3.5.98 的 13 个旧 APK 附件（4308572 / 4308576 / 4308577 / 4308579 / 4308580 / 4308583 / 4308588 / 4308589 / 4308590 / 4308591 / 4308594 / 4308595 / 4308596）释放配额；当前仓库 APK 附件仅保留最新 `v3.5.99` 的 13 个分卷（rootfs / tpl / lib 模板资源附件仍保留）。

匿名下载校验：13 个附件全部 HTTP 200，大小与本地一致；下载后逐卷 sha256 与本地完全一致，12 卷合并后 191,146,601 B，整包 sha256 `3a25c4b74f215f7d97c8cbcaa2257f245e122199c48ae46c6f61fd8ee1eb55bd` 与 `apk-manifest.json`、clean 构建 APK 一致。临时 CORS 上传服务已停止并清理脚本与校验文件。

## 截图

- `artifacts/3.5.99/microbin-detail.png`：MicroBin 临时分享详情页，端口 8123 运行中，`admin` 随机密码卡片
- `artifacts/3.5.99/miniserve-detail.png`：Miniserve 局域网文件分享详情页，端口 8124 运行中，`admin` 随机密码卡片
- `artifacts/3.5.99/rssbridge-detail.png`：RSS-Bridge 信息源生成详情页，端口 8125 运行中，`admin` 随机密码卡片
- `artifacts/3.5.99/home.png`：clean 3.5.99 启动后的概览页（arm64 用户态 · v3.5.99）