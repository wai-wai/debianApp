# AgentOS 投屏 1.0.0（3.5.110 独立投屏接收端）

本版本为独立 APK，不并入 `com.agentos.vmprobe` 主 App，也不作为主 App 分卷附件上传。已发布至独立辅助仓 **`smalleryuan/debian-app-cast-receiver`**：

- 辅助仓：`https://gitee.com/smalleryuan/debian-app-cast-receiver`
- tag / Release：`castreceiver-v1.0.0` — `https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.0`（Release ID `1515318`；tag 指向初始提交 `920da81`，master 最新文档修正提交 `fa60200`）
- APK 直链：`https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/download/castreceiver-v1.0.0/AgentOS-CastReceiver-1.0.0.apk`
- 校验：`5,472,204 B`，SHA-256 `42b24cc68d55a2c9ed57afc1eac7f83d9721f3d917ff8ac51e776d3e9cd2d37d`；匿名下载后大小与 SHA-256 均校验通过；Release 同时挂载 `SHA256SUMS.txt`、`RELEASE_NOTES.md`、`VERIFY.md`
- 辅助仓内容：源码与 Gradle 文件、Apache-2.0 `LICENSE`、上游归属与改动 `NOTICE`、`README.md`（功能/构建/安装/E2E 用法/截图）、`docs/VERIFY.md`、`docs/screenshots/`、`tools/e2e_control_point.py`、`tools/serve_media.py`；未包含 `build/`、`.gradle/`、`local.properties`、keystore、日志与本机绝对路径

## 功能

- 基于 `addozhang/leancast`（Apache-2.0，tag `v0.3.9-beta.1`，commit `b4c4f946e81723ec161f4ae018176b244e58664b`）的 `domain/` 协议核心；保留 Apache-2.0 LICENSE，新增 NOTICE 与改动说明。
- 独立包名 `com.agentos.castreceiver`，应用名「AgentOS 投屏」，versionName 1.0.0 / versionCode 1；纯 Kotlin 无原生库，单 APK 覆盖全 ABI（release 5,472,204 B）。
- DLNA MediaRenderer：SSDP 发现/通告（alive/byebye）、`/desc.xml`、AVTransport / RenderingControl / ConnectionManager SCPD、SOAP、GENA 订阅/续订/退订；Media3/ExoPlayer 1.3.1 播放 HLS / MP4 / MKV。
- 中文 TV UI：投屏服务开关、可改投屏名称（保存后 SSDP reannounce）、开机自启（默认开）、设备准入开关与白名单管理、诊断日志查看/复制/清空、界面语言。
- Leanback 桌面入口 + 普通 Launcher；声明 `leanback` / `touchscreen` 为非必需。
- 前台服务 + MediaSession（`AgentOSCastReceiver`）：通知显示当前片名/状态，媒体按钮与会话状态可被系统查询。
- 遥控器 OSD：方向键/OK/返回/进度/倍速控制。
- 设备准入：默认关闭以保持标准 DLNA 兼容；开启后首次来自新发送端 IP 的 `SetAVTransportURI` 会挂起，在 TV 界面弹「设备 x.x.x.x 请求投屏」允许/拒绝；允许后该 IP 入白名单，拒绝/60s 超时拒绝；设置页可逐条移除/清空。
- 诊断日志：500 条内存环形缓冲，记录服务启动、SSDP、HTTP/SOAP 请求、发送端 IP、播放错误、准入决策。
- 已去除 LeanCast/solocraft 品牌与更新外链。

## 验证（五号机 vivo V1921A `2020ba9a`，Android 10）

- 基线：LeanCast 原版 `v0.3.9-beta.1`（`app.solocraft.leancast`）安装后，`tools/e2e_control_point.py` 对本地 MP4 跑通 SSDP → desc → SCPD → SetAVTransportURI → Play → GetPositionInfo → Seek 1:00 → Pause → Resume → Stop，`E2E PASS`。
- 自建 APK：`http://192.168.0.63:8765/cast-test.mp4` 与 `cast-test.m3u8` 均 `E2E PASS`；监听 `192.168.0.5:49152`，`friendlyName=AgentOS 投屏`；播放截图与运行态截图见 `artifacts/cast110-receiver/`。
- MediaSession：`dumpsys media_session` 显示 `AgentOSCastReceiver` active。
- 已知限制：诊断日志重启清空；准入按 IP；release 为 debug 签名；MKV 特殊编码/字幕取决于设备解码器。

## 产物

- `artifacts/cast110-receiver/AgentOS-CastReceiver-1.0.0.apk`（= `app-release.apk`，5,472,204 B）
- `artifacts/cast110-receiver/app-debug.apk`（7,462,691 B）
- `artifacts/cast110-receiver/RECEIVER_BUILD.md`、`VERIFY.md`、`build.log` ~ `build3.log`、`e2e_mp4_final.log`、`e2e_hls.log`、`screenshot_home2.png`、`screenshot_playing.png`
- 源码工程：`D:\work\virtual\cast-receiver\`（已推送 `https://gitee.com/smalleryuan/debian-app-cast-receiver` master）