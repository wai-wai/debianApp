# AgentOS 投屏（CastReceiver）构建说明

独立 Android TV / 手机端 DLNA（UPnP MediaRenderer）投屏接收端 APK。基于 Apache-2.0 许可的 LeanCast（上游 addozhang/leancast）复制并改造，独立成包，未并入主 App `com.agentos.vmprobe`，未引入任何 GPL 源码（CastBay / Screenatic / YAACC 等均未使用），纯 Kotlin 实现、无原生 `.so` 库，单个 APK 覆盖全部 ABI。

## 1. 产物信息

| 项 | 值 |
| --- | --- |
| applicationId / 包名 | `com.agentos.castreceiver`（debug/release 均无 `.debug` 后缀） |
| 应用名 | AgentOS 投屏 |
| versionCode / versionName | `1` / `1.0.0` |
| 默认语言 | 简体中文（可在界面内切换 English） |
| compileSdk / minSdk / targetSdk | 34 / 21 / 28 |
| 签名 | debug 包为 debug 自签名；release 包在无正式 keystore 情况下同样回退 debug 签名，可直接侧载安装 |
| 最终 APK | `D:\work\virtual\artifacts\cast110-receiver\AgentOS-CastReceiver-1.0.0.apk` |
| 保留原名 | `D:\work\virtual\artifacts\cast110-receiver\app-debug.apk`、`app-release.apk` |
| 构建日志 | `D:\work\virtual\artifacts\cast110-receiver\build.log` |

工程源码根目录：`D:\work\virtual\cast-receiver\`。

## 2. 已实现功能清单

### 2.1 DLNA MediaRenderer 协议栈（沿用并完善 LeanCast 实现）
- **SSDP**：多播锁、`alive`/`byebye`/`M-SEARCH` 响应、按 LAN 接口动态重绑定、开机后离线退避轮询（5s 离线 / 60s 在线）。
- **设备描述**：HTTP `GET /desc.xml`，UDN 由 ANDROID_ID 派生（重装后身份稳定），友好名、厂商、型号动态生成。
- **SCPD**：三个服务各自的描述文档
  - AVTransport（`/scpd/avt.xml`）
  - RenderingControl（`/scpd/rcs.xml`）
  - ConnectionManager（`/scpd/cmn.xml`）
- **SOAP**：`/ctl/<service>` 控制端点，解析/路由 UPnP 动作，错误回 UPnP fault（HTTP 500）；准入拒绝回 fault 501。
- **GENA**：`/evt/<service>` SUBSCRIBE / UNSUBSCRIBE / 续订，返回 SID，初始事件推送，订阅超时管理。
- **播放**：Media3 / ExoPlayer（1.3.1），HLS（`HlsMediaSource`）与渐进式 MP4 / MKV（`ProgressiveMediaSource`，Matroska 走容器解码），默认走 SurfaceView 硬件叠加零拷贝，提供 TextureView 兼容开关。

### 2.2 应用与界面
- **包名 / 入口**：独立 `com.agentos.castreceiver`；MainActivity 同时声明 `LAUNCHER` 与 `LEANBACK_LAUNCHER`；`touchscreen`、`leanback` 特性均 `required=false`，TV 与无触屏设备可安装。
- **默认中文 TV UI**：10-foot 卡片式仪表盘，方向键聚焦高亮；中文为主，英文兜底。
- **可改投屏名**：保存后通过 `ReceiverService.reannounce()` 触发 SSDP byebye+alive 重新宣告，列表中名称即时生效。
- **开机自启**：默认开启；`BootReceiver` 监听 `BOOT_COMPLETED` / `QUICKBOOT_POWERON` / `MY_PACKAGE_REPLACED`，按设置决定是否拉起；设置页可关闭。
- **遥控器 OSD**：播放页保留方向键 / OK / 返回 / 音量 / 倍速 / 快进退 / 直播·已观看位置等中文 OSD，返回键二次确认退出。

### 2.3 前台服务 + MediaSession
- `ReceiverService` 为前台服务，持有播放会话、播放器端口、HTTP 控制服务、SSDP 代理、GENA 注册表与准入闸。
- 创建 `MediaSessionCompat`，更新：标题 / 描述元数据、播放状态（播放/暂停/缓冲/停止/无媒体）、传输控制动作（播放/暂停/停止/进度拖动）。
- 通知栏前台通知显示当前片名与状态，点击进入播放页或仪表盘。

### 2.4 设备准入控制（默认关闭，不破坏标准 DLNA）
- 关闭（默认）：所有发送端直接放行，保持标准 DLNA 兼容。
- 开启后：
  - 仅拦截首个来自未白名单 IP 的 `SetAVTransportURI`；后续 Play / Pause / Seek / 音量不阻断。
  - 请求挂起在 `CountDownLatch`，TV 界面弹出「设备 192.168.x.x 请求投屏」允许 / 拒绝；允许即写入白名单，拒绝即拒绝。
  - 等待超时 60s 自动拒绝。
  - 设置对话框可开关准入、查看白名单、逐条移除或清空；白名单持久化在 SharedPreferences。
- 拒绝时 SOAP 返回 UPnP fault 501，决策与发送端 IP 写入诊断日志。

### 2.5 诊断日志
- 内存环形缓冲，最多 500 条，级别 VERBOSE / INFO / WARN / ERROR，同时镜像到 logcat。
- 记录：服务生命周期、SSDP、HTTP / SOAP 请求与响应码、发送端 IP、播放错误、准入决策。
- MainActivity「诊断日志」入口：查看、复制到剪贴板、清空。

### 2.6 去品牌化与版权
- 移除上游在线更新检查、下载 / 安装链路与全部更新外链；删除 FileProvider 与未引用品牌图。
- 保留 Apache-2.0 `LICENSE`，根目录 `NOTICE` 说明源自 LeanCast 及本次改动清单；源码版权声明保留在 NOTICE 与域类注释中。
- 启动图标为中性「播放键 + 信号弧」图案，无上游产品名文字；除 LICENSE / NOTICE 外无 LeanCast 品牌残留。

## 3. 目录结构（源码）

```
cast-receiver/
├── LICENSE                         # Apache-2.0 原文（保留）
├── NOTICE                          # 版权归属与改动清单
├── settings.gradle.kts             # 阿里云镜像优先 + google / mavenCentral
├── build.gradle.kts                # AGP 8.7.3 / Kotlin 2.0.21（apply false）
├── gradle/wrapper/gradle-wrapper.properties   # Gradle 8.9（腾讯云镜像）
├── app/
│   ├── build.gradle.kts            # namespace=…app，applicationId=com.agentos.castreceiver
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/agentos/castreceiver/app/
│       │   ├── MainActivity.kt      # TV 仪表盘：状态/改名/自启/准入/日志/语言
│       │   ├── ReceiverService.kt   # 前台服务 + MediaSession + 通知 + 网络监听
│       │   ├── ControlServer.kt     # HTTP/SOAP/GENA 端点 + 准入判定 + 日志
│       │   ├── Admission.kt          # 准入闸：挂起/允许/拒绝/白名单
│       │   ├── DiagLog.kt            # 500 条内存环形日志
│       │   ├── Settings.kt           # 身份/开关/白名单/语言持久化
│       │   ├── SsdpAgent.kt / Net.kt / CastBus.kt
│       │   ├── ExoPlayerPort.kt / PlayerActivity.kt / SubscriptionRegistry.kt
│       │   ├── BootReceiver.kt / FlvHeaderPatchingDataSource.kt
│       └── res/（mipmap 图标、drawable OSD 图标、values/values-zh 字符串）
└── domain/
    └── src/main/kotlin/com/agentos/castreceiver/domain/
        ├── cast/                   # 会话状态机、URI 改写、错误分类、倍速/进度策略
        ├── ssdp/                   # 设备身份、入站报文、响应、LAN 端点策略
        └── upnp/                   # 描述文档、SOAP 解析/路由/响应、GENA、LastChange
```

关键源码文件：
- 准入：`app/.../app/Admission.kt`、`app/.../app/ControlServer.kt`（`serveControl` 准入段）
- 日志：`app/.../app/DiagLog.kt`
- MediaSession：`app/.../app/ReceiverService.kt`（`setupMediaSession` / `updateMediaSession`）
- 协议栈：`domain/.../upnp/DeviceDescriptionDoc.kt`、`SoapRouter.kt`、`GenaProtocol.kt`、`SsdpResponder.kt`

## 4. 构建命令

环境变量（本机工具链）：

```
JAVA_HOME=D:\android\jdk17
ANDROID_HOME=D:\android\sdk
ANDROID_SDK_ROOT=D:\android\sdk
```

在工程根目录 `D:\work\virtual\cast-receiver` 下：

```powershell
# Debug（applicationId 无 .debug 后缀）
.\gradlew.bat assembleDebug --console=plain --no-daemon

# Release（debug 签名兜底，可侧载）
.\gradlew.bat assembleRelease --console=plain --no-daemon

# 一次性出两个包
.\gradlew.bat assembleDebug assembleRelease --console=plain --no-daemon
```

依赖走阿里云 / google / mavenCentral 镜像；若本机缓存齐全可加 `--offline` 先试。最终 APK 已拷贝到产物目录：

```
D:\work\virtual\artifacts\cast110-receiver\
├── AgentOS-CastReceiver-1.0.0.apk   # 最终命名（= app-release.apk）
├── app-release.apk                   # release 原名保留
├── app-debug.apk                     # debug 原名保留
└── build.log
```

## 5. 验收要点（供真机安装核对）

- 包名 `com.agentos.castreceiver`，版本 1 / 1.0.0，启动入口为 `MainActivity`（含 LEANBACK_LAUNCHER）。
- 启动后界面为中文，服务以前台服务拉起，SSDP 与 HTTP 控制端点（默认端口 49152）监听。
- 手机 / 平板 / 电视端投屏列表可发现本设备；可投放 HLS / MP4 / MKV 链接。
- 改名后列表名称随 SSDP 重新宣告更新；准入开启后新 IP 首次投屏弹出确认框；日志页可查看 / 复制 / 清空。

## 6. 已知限制与风险

1. **诊断日志仅内存环形缓冲**：未持久化到文件，进程结束或重启后清空；当前仅在界面内查看与复制。
2. **准入等待超时 60s**：超时自动拒绝；准入按发送端 IPv4 地址判定，不区分同一 NAT 下的多设备。
3. **Release 为 debug 自签名**：无正式 release keystore，当前回退 debug 签名；如需上架需另配正式密钥。
4. **targetSdk 28**：兼容老设备与自定义 TV 固件；新版本 Android 的前台服务 / 通知权限行为后续可按需上调。
5. **未在本机做真机 SSDP / 投屏联调**：本次仅完成编译打包与 aapt / 签名校验；真机发现、起播、选源、全屏连播等由主代理在真机验证环节确认。
6. **MediaSession 两个 flag**（`FLAG_HANDLES_MEDIA_BUTTONS`、`FLAG_HANDLES_TRANSPORT_CONTROLS`）在新 SDK 标记为 deprecated，编译仅告警不阻断。
7. **MKV 兼容性**：容器走 ExoPlayer 渐进式解码，部分小众编码 / 封装（如内嵌杜比、特殊字幕轨）以设备解码器能力为准；纯音频流与图片流未在本次验收范围内。
8. **英文界面模式下应用名仍显示中文**：桌面标签沿用默认资源 `AgentOS 投屏`，界面内其余文案可切换 English。
