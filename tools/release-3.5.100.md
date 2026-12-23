# Release 3.5.100 · 服务商店新增 TiddlyWiki / Node-RED / GoatCounter

- 日期：2026-12-23
- 版本：`versionName 3.5.100` / `versionCode 392`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.100`（ID `1502809`，tag `v3.5.100` 指向 `071f723`）
- APK：191,146,605 B，sha256 `9f0a5d3085c79e4969593984db63a5f7560e12d0421504b2a2955a1671268d86`
- 在线验证机：V1986A `KBUSQGGE998HH6R4`（vivo V1986A Android 12，包名 `com.agentos.vmprobe`），clean 安装 3.5.100 / 392，lastUpdateTime `2026-12-23 23:09:16`

## 变更

1. **服务商店扩充到 54 个模板 / 6 类**：新增「TiddlyWiki 个人维基」（`:8126`）、「Node-RED 自动化流程」（`:8127`）与「GoatCounter 网站统计」（`:8128`）；`Templates.java` 与 `MainActivity.java` 补齐商店图标、凭据标记、目录/服务名识别、登录说明卡与门户元数据。三个模板均标记推荐，TiddlyWiki 归入「备忘提醒」，Node-RED 与 GoatCounter 归入「监控运维」。
2. **TiddlyWiki 个人维基（固定 5.3.8）**：5.4.1 实际强制要求 Node.js >= 20，而 Debian 12 的 nodejs 为 18.20.4，安装后启动失败（`TiddlyWiki5 requires node.js version >=20.0.0`），因此回退固定 5.3.8；目录 `/opt/tiddlywiki`，大小约 57.6 MB；APT 安装 `nodejs`，模板 URL 通过 npmmirror 优先、npmjs 兜底下载 `tiddlywiki-5.3.8.tgz`，after 解压到 `/opt/tiddlywiki/node_modules/tiddlywiki` 并生成 `/opt/tiddlywiki/.admin-pwd`（16 位随机 hex）；`start.sh` 以 `node .../tiddlywiki.js /opt/tiddlywiki/wiki --listen host=0.0.0.0 port=8126 username=admin password="$P"` 启动；真机 after 日志 `TIDDLYWIKI-OK`，匿名访问 401，Basic `admin:<随机密码>` 返回 200。
3. **Node-RED 自动化流程（固定 4.1.20）**：4.1.20 要求 Node >= 18.5（5.x 要 >= 22.9 不可用）；目录 `/opt/nodered`；首次使用 APT 安装 `nodejs npm` 会拉取 499 个包，且 guest 的 xz-utils postinst 执行 `update-alternatives` 报 `--slave needs <link> <name> <path>` 导致 rc=100，因此改为 APT 仅安装 `nodejs`，模板 URL 下载 `npm-10.9.2.tgz`（npmmirror 优先、npmjs 兜底）到 `/opt/nodered/npm.tgz`；after 解压到 `/opt/nodered/npm/package`，执行 `node /opt/nodered/npm/package/bin/npm-cli.js install --omit=dev --no-audit --no-fund --registry=https://registry.npmmirror.com node-red@4.1.20`，完成后删除 `/opt/nodered/.npm`（约 122 MB 缓存）；使用 `/opt/nodered/node_modules/bcryptjs` 生成管理员密码哈希写入 `settings.js`，随机密码存 `/opt/nodered/.admin-pwd`；`start.sh` 监听 8127；真机 after 日志 `NODERED-OK`，`/flows` 匿名 401，`POST /auth/token` 用 `admin` + `.admin-pwd` 返回 access_token，根路径 `/` 返回 200 登录页。说明：服务日志会提示 `Palette editor disabled : npm command not found`（Node-RED 在 guest 内对自身 npm 自检不通过），核心流程编辑器与流程运行不受影响；网页 HTTP Basic 对 `/flows` 仍 401，详情页说明已写明为 Node-RED 登录页账号密码。
4. **GoatCounter 网站统计（固定 v2.7.0）**：arm64 gzip 单二进制 + SQLite，目录 `/opt/goatcounter`；after 解压 `goatcounter` 并执行 `./goatcounter db create site -createdb -db sqlite+/opt/goatcounter/db.sqlite3 -vhost="__LAN_IP__" -user.email="admin@goatcounter.local" -user.password="$P"` 创建站点和管理员，随机密码存 `/opt/goatcounter/.admin-pwd`，`start.sh` 以 `./goatcounter serve -listen 0.0.0.0:8128 -db sqlite+/opt/goatcounter/db.sqlite3` 启动；真机 after 日志 `GOATCOUNTER-OK`，根路径 `/` 返回 303 跳转 `/user/new` 登录页，使用邮箱 `admin@goatcounter.local` + `.admin-pwd` 提交 `/user/requestlogin` 返回 303 并下发 Cookie，带 Cookie 访问首页 200。调试期间曾观察到一次 GoatCounter 在约 2 分钟后停止（日志只有 ready，无 panic/报错），点击「启动」后恢复；最终 clean 安装后持续运行，23:21 复查仍返回 303。
5. **版本与构建**：`app/build.gradle.kts` 升至 `versionCode 392` / `versionName "3.5.100"`；`artifacts/_split.py` 指向 build-35100 / apk-parts-3.5.100 / 3.5.100 / 392；clean 构建 APK 191,146,605 B（sha256 `9f0a5d3085c79e4969593984db63a5f7560e12d0421504b2a2955a1671268d86`），按 16 MB 分卷共 12 卷（part0 ~ part11，part11 为 6,597,229 B）。

## 真机验证

- V1986A（`KBUSQGGE998HH6R4`）clean 安装 3.5.100 / 392 成功，`dumpsys package` 显示 `versionName=3.5.100`、`versionCode=392`、`lastUpdateTime=2026-12-23 23:09:16`；概览页显示「Debian 环境 · arm64 用户态 · v3.5.100」，商店显示 `54 个模板 · 6 类`。
- TiddlyWiki：真机运行中（端口 8126），目录 `/opt/tiddlywiki`，详情页显示端口 8126 运行中与 `admin` 随机密码卡片；匿名访问 401，Basic `admin:<随机密码>` 返回 200。
- Node-RED：真机运行中（端口 8127），目录 `/opt/nodered`，详情页显示端口 8127 运行中与登录账号密码卡片；`/flows` 匿名 401，`POST /auth/token` 返回 access_token（`token_ok=1`），根路径 `/` 返回 200 登录页。
- GoatCounter：真机运行中（端口 8128），目录 `/opt/goatcounter`，详情页显示端口 8128 运行中与登录邮箱 `admin@goatcounter.local` + 随机密码卡片；根路径 `/` 303，登录 POST 303 → 带 Cookie 访问首页 200。
- 23:21 复查：`8126 -> 401`、`8127 -> 200`、`8128 -> 303`，三个服务均仍在运行。
- 五号机 `2020ba9a` 离线，本版未在五号机验证；其他在线手机晚上统一回归。

## 分卷与上传

- `apk-manifest.json`：4310813，2,032 B，sha256 `17a06b9f46afe9d833cee66808ce008aeec20bfc137f2c8bd94c096ce5bfe1de`
- `apk.part0`：4310814，16,777,216 B，sha256 `5ea57144c0de5af4bca6f9bc92b314f69db2924291f9f4ab46655caccf6869c8`
- `apk.part1`：4310815，16,777,216 B，sha256 `8971daf933f2f78e2da2ce8e097be494d1dabb27ddbc1667cd4ac48043e92c51`
- `apk.part2`：4310816，16,777,216 B，sha256 `15c321848167da448c10f962667908067f5ea38b3b37f80b1e585777cdcb854c`
- `apk.part3`：4310817，16,777,216 B，sha256 `4108cf8461cb6611c29932d1497dc583fe0acb4af62e7ffeaf3a8c8127dbf672`
- `apk.part4`：4310818，16,777,216 B，sha256 `e4a076f7115bcb0d002bfbbc3829d0aeaaddfbc2b03fa027aea79c1d23ede6bc`
- `apk.part5`：4310819，16,777,216 B，sha256 `aae45f84ac57ebdaa1f61f9f4020f3356b561b8a85e597a341ec8519a26adeb2`
- `apk.part6`：4310820，16,777,216 B，sha256 `5d54aec8e89ff7f2497d58009073482e0f2b997b03774166b0fb6a294916436b`
- `apk.part7`：4310821，16,777,216 B，sha256 `caac1747c5d295afeca115c9d39f10e66727859984060c41af374521a967f061`
- `apk.part8`：4310822，16,777,216 B，sha256 `9d5cb3f186669114aac847f2b546fb2985f30a9c7a6069b182611f4ddbea6023`
- `apk.part9`：4310824，16,777,216 B，sha256 `63532cf9e847d947f327bb5f5db6616a2b5296704b89a2e958fe7c2ab656e4d7`
- `apk.part10`：4310825，16,777,216 B，sha256 `30ea40103bbb5d077cf69cbc4a8767bc45904eb8b5432d544c247402cadf91e8`
- `apk.part11`：4310826，6,597,229 B，sha256 `f74c7b522b412cdfb634179d608c4ec02b54120ae4244d452117eef26cb6783b`

上传前删除 v3.5.99 的 13 个旧 APK 附件（4309817 / 4309822 / 4309826 / 4309829 / 4309836 / 4309837 / 4309838 / 4309840 / 4309842 / 4309843 / 4309849 / 4309853 / 4309854）释放配额；当前仓库 APK 附件仅保留最新 `v3.5.100` 的 13 个分卷（rootfs / tpl / lib 模板资源附件仍保留）。

匿名下载校验：13 个附件全部 HTTP 200，大小与本地一致；下载后逐卷 sha256 与本地完全一致，12 卷合并后 191,146,605 B，整包 sha256 `9f0a5d3085c79e4969593984db63a5f7560e12d0421504b2a2955a1671268d86` 与 `apk-manifest.json`、clean 构建 APK 一致。临时 CORS 上传服务已停止并清理脚本与校验文件。

## 截图

- `artifacts/3.5.100/tiddlywiki-detail.png`：TiddlyWiki 个人维基详情页，端口 8126 运行中，`admin` 随机密码卡片，无键盘遮挡
- `artifacts/3.5.100/nodered-detail.png`：Node-RED 自动化流程详情页，端口 8127 运行中，登录账号密码卡片，无键盘遮挡（底部有一条瞬时 toast，不影响主体）
- `artifacts/3.5.100/goatcounter-detail.png`：GoatCounter 网站统计详情页，端口 8128 运行中，登录邮箱 `admin@goatcounter.local` 与随机密码卡片，无键盘遮挡
- `artifacts/3.5.100/home.png`：clean 3.5.100 启动后的概览页（arm64 用户态 · v3.5.100）