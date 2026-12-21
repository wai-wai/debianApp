# 3.5.28 发版记录

- 版本：`3.5.28` / versionCode `320`
- APK：`build-3528/app/outputs/apk/debug/app-debug.apk`，191,664,471 B，sha256 `c982c12d9b4777981f0292ccefc2b7227288604157e9e96550eac30343d1a630`
- 规划：`tools/plan-3.5.28-lan-portal.md`
- 真机：五号机 `2020ba9a`（vivo V1921A Android 10，安装最终包并验证电脑端首页/状态接口/上传下载/路径穿越/弹层启停与 8086 端口回收）、一号机 `KBUSQGGE998HH6R4`（vivo V1986A，安装并复核 3.5.28 / 320）；三号机 `d803a8e7` 锁屏且有数字密码无法无人值守解锁，保留 3.5.27 / 319；四号机离线充电未安装；WiFi 机按用户说明跳过；frp 保持暂停。
- 功能：
  - 新增 `app/src/main/java/com/agentos/vmprobe/LanPortal.java`：App 内置 HTTP 内网服务台，默认端口 8086（候选 8087/8089/8091/8094/8096/8097），Basic Auth（账号 `agentos` + 首次生成 12 位随机密码）。
  - `GET /` 响应式服务台：实时探测并列出共享代理 7890、统一门户 8090/8443/8448 及在跑的内置服务；链接通过 `tplOfService` + `caddyPortalMeta` 取真实网页路径与端口，跳过 caddy/frp/mihomo 并去重，修复初版拼安装路径导致 404 的问题。
  - `GET /api/status` 返回设备/IP/端口/共享路径/链接 JSON；`GET /files/`、`/files/<路径>` 浏览下载；`POST /files/upload` multipart 上传（上限 32 MB、303 跳回、同名加序号、文件名清洗、拒绝 `..` 穿越、`nosniff` + `no-store`）；共享目录 guest 内 `/root/share`。
  - `MainActivity.java`：概览「常用操作」新增「电脑访问」卡片（副标题 `已开启 · http://手机IP:8086` / `已关闭 · 点这里重新开启`）与弹层（状态、地址、账号密码、共享目录、启停/刷新/关闭）；`onCreate` 自动拉起、`onResume` 刷新副标题、`onDestroy` 停止；开关与端口写入 `lan_portal` prefs。
  - 启停监听改用 NIO `ServerSocketChannel` + `Selector`（`select(400)` 轮询），`stop()` 关闭通道并 join 监听线程；修复旧 `ServerSocket.accept()` 阻塞时 `close()` 不释放 fd 导致停止后 8086 仍挂起、再启动回落到 8087 的问题。
- 验证结果：
  - 五号机概览卡显示 `已开启 · http://192.168.0.5:8086`；无认证 `GET /` 返回 401，Basic Auth 后返回 200（6755 B 页面，列出共享代理、门户、Gitea、aria2、ntfy、Readeck、Gatus、Syncthing、Shiori 等）。
  - `/api/status` 返回 200，含 `ip=192.168.0.5`、`port=8086`、`sharePath=/root/share` 及修正后的根路径链接。
  - 上传测试文件：`POST /files/upload` 返回 303，`/files/` 列表可见，下载 200 且远程内容 MD5 与上传一致；`/files/../` 返回 403。
  - 弹层点「停止服务」：`curl http://192.168.0.5:8086/` 立即返回 exit 7（connection refused），`/proc/net/tcp6` 8086 监听数为 0，弹层显示 `○ 已关闭`、按钮变「启动服务」；再点「启动服务」恢复 `● 已开启 · 端口 8086`、HTTP 401，且 8086 监听数始终为 1。
  - 一号机 `dumpsys package` 为 versionCode 320 / versionName 3.5.28。
- 截图：`artifacts/3.5.28/overview-card.png`、`artifacts/3.5.28/lan-dialog-masked.png`（弹层密码已打码）
- 附件：Gitee Release `v3.5.28`（id `1485900`，tag peeled 指向提交 `351d1e3`）：`apk-manifest.json`（附件 id `4255641`，662 B）、`apk.part0`（`4255664`，83,886,080 B）、`apk.part1`（`4255666`，83,886,080 B）、`apk.part2`（`4255667`，23,892,311 B）。上传时仓库附件 1 GB 配额已满，先删除 v3.5.26 Release `1485680` 旧附件 `4254945 / 4254947 / 4254949 / 4254951`（均 204），仓库保留最近两版 APK 附件 v3.5.27 / v3.5.28。匿名下载 `releases/download/v3.5.28/apk-manifest.json` 返回 HTTP 200 / 662 B，内容 size 191,664,471 / sha256 `c982c12d…` 与本地一致。