# AgentOS 投屏 1.0.0 验证记录（3.5.110）

日期：2026-12-25  
设备：五号机 vivo V1921A `2020ba9a`（Android 10，Wi-Fi `192.168.0.5`）  
控制点 / 媒体源：PC `192.168.0.63`，Python 控制点与 Range HTTP 服务 `:8765`

## 1. 产物

- `AgentOS-CastReceiver-1.0.0.apk` / `app-release.apk`：5,472,204 B（`com.agentos.castreceiver`，versionName 1.0.0 / versionCode 1，debug 证书签名）
- `app-debug.apk`：7,462,691 B
- 源码工程：`D:\work\virtual\cast-receiver\`（Apache-2.0 LICENSE + NOTICE；上游 `addozhang/leancast` tag `v0.3.9-beta.1`，commit `b4c4f946e81723ec161f4ae018176b244e58664b`）
- 构建日志：`build.log`、`build2.log`、`build3.log`

## 2. LeanCast 原版基线（对照）

- APK：`D:\work\virtual\artifacts\_cast110\LeanCast-0.3.9-beta.1.apk`（`app.solocraft.leancast`，5,532,637 B，SHA-256 `0c98243fd05103495bc0c3b5abe93f5451a250e4e96c7d4f64783cb1d4c88008`）
- 安装五号机后，`tools/e2e_control_point.py`（LAN 适配版：显式 `IP_MULTICAST_IF=192.168.0.63`）对 `http://192.168.0.63:8765/cast-test.mp4` 输出：
  - `desc.xml OK: friendlyName='LeanCast' ... services=3`
  - `SetAVTransportURI 200`、`Play 200`、`RelTime=0:00:01`、`TrackDuration=0:01:20`、`Seek 0:01:00 200`、`RelTime=0:01:00`、`Pause → PAUSED_PLAYBACK`、`Resume → PLAYING`、`Stop → STOPPED`、`Unknown action → 500 (errorCode=401)`、`E2E PASS`
- 证据：`artifacts/_cast110/e2e_leancast.log`、`leancast_playback.png`。

## 3. 自建 AgentOS 投屏 E2E

前置：App 启动后主界面显示「投屏服务 已开启 · 局域网监听中 · 局域网地址 192.168.0.5:49152」；`http://192.168.0.5:49152/desc.xml` 200，`friendlyName=AgentOS 投屏`。

### MP4

```
[1] M-SEARCH answered by 192.168.0.5: LOCATION=http://192.168.0.5:49152/desc.xml
[2] desc.xml OK: friendlyName='AgentOS 投屏' UDN=uuid:15c5225d-4590-34fa-b0c9-372a9232a3ae services=3
[3] AVT SCPD OK: 82 names incl. Play=True
[4] SetAVTransportURI -> HTTP 200
[5] Play -> HTTP 200
[6] GetPositionInfo#1 -> RelTime=0:00:02 TrackDuration=0:01:20
[7] Seek 0:01:00 -> HTTP 200
[8] GetPositionInfo#2 -> RelTime=0:01:00 (post-seek)
[9] Pause -> GetTransportInfo=PAUSED_PLAYBACK
[10] Resume -> GetTransportInfo=PLAYING
[11] Stop -> GetTransportInfo=STOPPED
[12] Unknown action -> HTTP 500 (errorCode=401)
E2E PASS
```

日志：`e2e_mp4_final.log`；播放截图：`screenshot_playing.png`。

### HLS

`http://192.168.0.63:8765/cast-test.m3u8` 同流程 `E2E PASS`（Seek 后 `RelTime=0:01:01`），日志 `e2e_hls.log`。

## 4. 其它验证

- 前台服务：`dumpsys activity services com.agentos.castreceiver` 显示 `ReceiverService` 运行；`notification` 存在。
- MediaSession：`dumpsys media_session` 显示 `Media button session is com.agentos.castreceiver/AgentOSCastReceiver`，`active=true`。
- 主界面截图：`screenshot_home2.png`（已开启 / 局域网监听中）；`screenshot_running2.png`。
- UI 修复：首次真机启动发现 `ReceiverService.onCreate()` 在 `session` 初始化前调用 `buildNotification()/nowPlayingTitle()` 导致 `UninitializedPropertyAccessException` 崩溃；已改为 `::session.isInitialized` 判空后构建通知。另修复首屏卡片状态刷新延迟（服务起来后 1.2s 重绘，避免显示已关闭）。
- 准入控制：`Admission.kt` + `ControlServer.serveControl` 已实现（默认关；开启后新 IP 的 `SetAVTransportURI` 挂起，在 TV 弹允许/拒绝，60 s 超时拒绝；白名单管理）；本轮完成代码与界面落地，未单独做自动化拒绝 E2E。

## 5. 已知限制

- 诊断日志为 500 条内存环形缓冲，重启清空，未落盘。
- 准入按发送端 IP 判定；release 使用 debug 自签名；targetSdk 28。
- HLS/MP4 已实测；MKV 内特殊编码/字幕以设备解码器能力为准。
- 发布位置：独立 APK 建议单独 tag/Release（如 `castreceiver-v1.0.0`）或单独附件，不并入主 App 的 16 MB 分卷附件，待确认后再上传 Gitee。