# 3.5.28 内网电脑访问中心（LanPortal）规划

## 需求
手机已经能跑 15+ 个内置服务（OpenList、FileBrowser、Gitea、qBittorrent、Vaultwarden…）和共享代理，但同 WiFi 的电脑：
- 不知道每个服务对应哪个端口、哪个地址；
- 没有统一入口，只能一个个试 `http://手机IP:端口`；
- 想把电脑上的文件传给手机或把手机里的文件拉下来，还得装网盘/文件服务模板（dufs 模板已因 musl 不可用下架）。

目标：在 App 内提供一个开箱即用的「给内网其他电脑提供服务」能力——手机当服务器，电脑浏览器输入一个地址就能看到所有可用服务并上传/下载共享文件。

## 方案
- **App 内置 HTTP 服务（`LanPortal.java`）**：
  - 默认端口 `8086`（被占用时依次尝试 8087/8089/8091/8094/8096/8097），监听 `0.0.0.0`，应用启动时自动拉起（开关 `lan_portal.enabled` 默认开，可关）。
  - Basic Auth 保护：固定账号 `agentos` + 首次启动随机生成的 12 位强密码（保存在 `lan_portal.pwd`，App 弹层里可查看/一键复制），未认证返回 401。
  - `GET /`：内网服务台页面（响应式卡片、无外部资源），实时探测并列出：共享代理 7890（如开启）、统一门户 8090/8443/8448（如监听）、所有登记且在跑的服务（`myServices()` + `portAlive`）；附共享文件夹入口。
  - `GET /api/status`：返回当前 IP、端口、链接列表 JSON，方便脚本/验收。
  - `GET /files/`、`/files/<子路径>`：浏览共享文件夹、下载文件；`POST /files/upload`：multipart 上传（单文件上限 32 MB）；防目录穿越与 XSS，文件名清洗，同名自动加序号。
  - 共享文件夹：`rootfs/root/share`（guest 内 `/root/share`）。
- **概览「电脑访问」卡片与弹层**（`MainActivity.java`）：
  - 概览「常用操作」新增卡片，副标题实时显示 `已开启 · http://手机IP:8086`（无 WiFi 提示连 WiFi）。
  - 弹层展示状态、电脑访问地址（点一下复制）、账号 `agentos` 与随机密码（点一下复制）、共享目录路径；提供「启动 / 停止服务」「刷新状态」按钮；启停后同步刷新概览卡副标题。
  - 电脑访问页读取 `portAlive` 与 `myServices()`，服务启停无需额外配置。
- 安全：LanPortal 只监听局域网接口；须 Basic Auth；`X-Content-Type-Options: nosniff`、`Cache-Control: no-store`；路径规范校验；共享目录无删除接口。
- 版本：`versionCode 320` / `versionName 3.5.28`。

## 验证要点
- 五号机 `2020ba9a` 安装 3.5.28 / 320：
  - 概览「电脑访问」卡显示 `已开启 · http://192.168.0.5:8086`；进入弹层核对启停、复制地址与账号密码。
  - 电脑端（本机）`curl -u agentos:<密码> http://192.168.0.5:8086/` 返回 200 且页面列出在跑服务；不带认证返回 401；`/api/status` 返回 JSON。
  - 上传一个中文文件名测试文件到 `/files/upload`，`/files/` 能看到，下载内容一致；子目录防穿越 `/files/../` 返回 403/404。
  - 停止服务后端口 8086 不再监听，重新启动恢复。
- 一号机、三号机安装并复核 versionCode 320 / versionName 3.5.28；四号机离线充电未安装；WiFi 机按说明跳过；frp 保持暂停。

## 实施结果（2026-12-21）
- **代码**：
  - 新增 `app/src/main/java/com/agentos/vmprobe/LanPortal.java`：默认端口 8086（候选 8087/8089/8091/8094/8096/8097），Basic Auth（`agentos` + 12 位随机密码），`GET /` 内网服务台（共享代理 + 门户 + 实时探测在跑服务）、`GET /api/status`、`/files/` 浏览下载、`POST /files/upload` 上传（上限 32 MB、303 跳回、同名加序号、防路径穿越 403）。
  - 链接改为复用 `tplOfService` + `caddyPortalMeta` 取真实网页路径（`meta[3]`）和端口（`meta[4]`），跳过 `caddy/frp/mihomo` 并去重端口，修复初版把安装路径 `/opt/gitea` 拼进 URL 导致 404 的问题。
  - 启停实现改用 NIO `ServerSocketChannel` + `Selector`（`select(400)` 轮询），`stop()` 关闭通道并 join 监听线程。实测修复了旧 `ServerSocket.accept()` 阻塞时 `close()` 不释放 fd、导致停止后 8086 仍挂起、再启动回落到 8087 的问题；现在停止立即返回 connection refused，再启动仍复用 8086。
  - `MainActivity.java`：概览「常用操作」新增「电脑访问」卡片（副标题 `已开启 · http://手机IP:8086` / `已关闭 · 点这里重新开启`）与弹层（状态、地址、账号密码、共享目录、启停/刷新/关闭）；`onCreate` 自动拉起，`onResume` 刷新副标题，`onDestroy` 停止，开关与端口落 `lan_portal` prefs；`build.gradle.kts` 升到 `versionCode 320` / `versionName 3.5.28`。
- **真机验证（五号机 `2020ba9a`，vivo V1921A Android 10）**：
  - 安装最终版 3.5.28 / 320；概览卡显示 `已开启 · http://192.168.0.5:8086`。
  - 电脑端访问：无认证返回 401，Basic Auth 后首页 200（列出共享代理、门户、Gitea/aria2/ntfy/Readeck/Gatus/Syncthing/Shiori 等服务）；`/api/status` 200 且 IP/链接正确；`/files/upload` 返回 303，`/files/` 列表可见，下载 200 且 MD5 与上传文件一致；`/files/../` 返回 403。
  - 弹层启停：点「停止服务」后 `curl http://192.168.0.5:8086/` 立即连接被拒、`/proc/net/tcp6` 无 8086 监听，弹层显示 `○ 已关闭`、按钮变「启动服务」；再点「启动服务」恢复 `● 已开启 · 端口 8086`、HTTP 401（需认证），且始终只有一个 8086 监听。
  - 一号机 `KBUSQGGE998HH6R4`（vivo V1986A）安装成功并复核 3.5.28 / 320；三号机 `d803a8e7` 锁屏且有数字密码，无法无人值守解锁，保留旧版 3.5.27 / 319；四号机离线充电未安装；陌生设备 `T8D3B61560177008` 未操作；WiFi 机按用户说明跳过；frp 保持暂停。
- **产物与发版**：APK `build-3528/app/outputs/apk/debug/app-debug.apk`，191,664,471 B，sha256 `c982c12d9b4777981f0292ccefc2b7227288604157e9e96550eac30343d1a630`；分卷 `artifacts/apk-parts-3.5.28/`（part0/part1 各 83,886,080 B，part2 23,892,311 B）；截图 `artifacts/3.5.28/overview-card.png`、`artifacts/3.5.28/lan-dialog-masked.png`（弹层密码已打码）。