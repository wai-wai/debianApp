# Release 3.5.109 · 新增 Jellyfin / Owncast / MediaMTX 影音模板，修复 .NET 程序路径翻译

## 基本信息

- 版本：`versionName 3.5.109` / `versionCode 401`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.109`（Release ID `1513256`，13 个附件：`apk.part0` ~ `apk.part11` + `apk-manifest.json`）
- 发版提交：`8c2a927`（tag `v3.5.109`，master 已推送）
- 构建：clean 离线构建 `app-debug.apk`，191,900,679 B，SHA-256 `86c6a642a7db460a890211471009933c21b39e42981fb3ad8ebfa838097f3261`
- 在线验证机：五号机 `2020ba9a`（vivo V1921A，Android 10，IP `192.168.0.5`），clean 包安装 3.5.109 / 401，lastUpdateTime `2026-12-25 17:12:42`
- 附件校验：`apk-manifest.json` 与本地逐字节一致；12 个分卷合计 191,900,679 B，逐卷 SHA-256 与 manifest 一致，拼接后 SHA-256 等于全量 APK SHA-256（`ALL OK`）
- 旧附件清理：v3.5.108 的 13 个分卷附件已删除（Gitee 附件配额 1 GB，当前仅保留 3.5.109 全量分卷；`rootfs` / `tpl` / `lib` 模板资源 Release 未动）

## 变更内容

- **三个中性影音模板（服务商店「影音下载」分类，均带 ★ 推荐）**
  - **Jellyfin 影音媒体中心**（`:8149`，目录 `/opt/jellyfin`，约 469 MB）：官方 `jellyfin 12.4-arm64` + 便携 `jellyfin-ffmpeg 8.1.3`（NYIST 镜像优先、官方 repo 兜底）；`after` 脚本写 `network.xml`，启动后自动调用 `GET/POST /Startup/User` → `POST /Startup/Complete` 完成首次向导，创建 `admin` + 随机强密码，并调用 `POST /Users/AuthenticateByName` 校验登录（`Authorization: MediaBrowser Client="AgentOS", Device="vivo", DeviceId="agentos", Version="1.0"`）；凭据卡显示账号/密码并可复制；App 内置浏览器走 `SiteView` 打开本机 8149。
  - **Owncast 直播服务器**（`:8150`，RTMP `1935`，目录 `/opt/owncast`）：官方 `owncast v0.3.0-linux-arm64`，`after` 脚本生成 `admin` 随机强密码（`Ow…!a`）与推流密钥（`St…`），临时启动调用 `POST /api/admin/config/streamkeys` 写入默认推流密钥，`/admin` 走 HTTP Basic（realm `Owncast Authenticated Request`）；凭据卡额外显示并可复制推流密钥；`apt` 安装 `ffmpeg unzip curl`。
  - **MediaMTX 流媒体网关**（`:8159` 为 UI/Basic 入口，`:8156` API，`:8151` HLS，`:8153` RTSP，`:8154` RTMP，目录 `/opt/mediamtx`）：官方 `v1.23.0-linux-arm64`；开启 `api`/`pprof`(127.0.0.1:8157)/`playback`(127.0.0.1:8158)/`ui`/HLS/RTSP(tcp)/RTMP，关闭 WebRTC/SRT/MoQ；UI 使用 `/etc/nginx/agentos-tls/site.key/.crt` HTTPS 证书，`authInternalUsers` 区分匿名读与 admin 全权限；Caddy 门户 `forceTls`、`LanPortalLinks` 与 `httpsProxyPortForSvcPort` 对 8159 使用 HTTPS，`SiteView` 预注册 8159 Basic Auth。
- **App 接线**：`Templates.java` 新增三个模板及 `sizeMb`/`catOf`/`recommended`/`adminPathOf`；`MainActivity.java` 补 `storeIcon`、`authMarkerOf`、`tplKeyOfDir`、`authNameOf`、`credHtml`、`portalMeta`、8159 HTTPS 入口与 `forceTls` 门户；`SiteView.java` 为 8150/8159 预注册并识别 Basic Auth；`assets/tpl/caddy-portal.html` 支持 `forceTls`。
- **`probe.c` 路径翻译修复**：`/proc/self/exe` 等由内核返回的物理路径是 `/data/data/...`，而 `g_root` 可能为 `/data/user/0/...` 软链，旧逻辑会把整个物理路径再加一层 rootfs 前缀，导致 `realpath("/proc/self/exe")` 失败。此版让 `g_root_real`（`/data/data/...`）前缀同样按「已在 rootfs 内」放行；修复后 .NET `hostfxr` 初始化不再报 `Failed to resolve full path of the current executable []`，Jellyfin 正常启动。
- **五号机 `2020ba9a` 真机验证（clean 3.5.109 / 401，vivo V1921A Android 10）**
  - Owncast：通过 App 模板安装成功，`:8150 /api/status` 200（`online=false` 待推流正常态），`/admin` 带生成的 Basic 凭据 200；详情页显示随机密码与推流密钥。
  - Jellyfin：修复 `probe.c` 并将启动等待从 `/System/Info/Public` 改为 `/Startup/User` 命中后，通过 App 模板安装成功；`:8149 /System/Info/Public` 200（`12.4.0`），`POST /Users/AuthenticateByName` 以 `admin` + 详情页随机密码 200；目录 `/opt/jellyfin` 469.2 MB，详情页凭据卡可复制。
  - MediaMTX：通过 App 模板安装成功，`:8156 /v3/paths/list` 200，`:8159` Basic 200（PC Python 客户端），证书指纹与 rootfs `site.crt` 一致；详情页显示端口 8159 与随机密码。**已知限制**：App 内置 WebView 83 打开 `https://127.0.0.1:8159/ui` 为黑屏，logcat 有 `net_error -202`（SSL handshake），服务/API 本身正常；建议在电脑或现代浏览器访问 HTTPS UI，本版不阻塞模板安装与 API/HLS 使用。
- 截图见 `artifacts/3.5.109/`（Jellyfin 详情、Owncast 详情、MediaMTX WebView 黑屏现场）。
- versionCode 401 / versionName 3.5.109。APK 分卷 `apk.part0` ~ `apk.part11` + `apk-manifest.json`。
