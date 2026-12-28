# 影音投屏（Casting）调研与 MVP 规划 —— Debian-on-Android App

> 状态：**已进入实现**。3.5.110 已交付独立 DLNA 接收端「AgentOS 投屏」；3.5.111 已实现主 App（`com.agentos.vmprobe`）maccms 播放页 DLNA 投屏发送端（DMC）+ 手机局域网媒体代理 **MVP**；3.5.112 补齐 dplayer 实例暴露/捕获兜底与 AVTransport GENA 订阅（1.5s 轮询兜底），模拟器 + PC mock DMR + 真实接收端 + 乐视 X500 接收端 LAN E2E 验证通过，五号机真机回归待设备在线后补测（详见 §14、`tools/release-3.5.111.md`、`tools/release-3.5.112.md`）。
> 适用工程：`D:\work\virtual`（Android App，包名 `com.agentos.vmprobe`，arm64-v8a，Java 17，`minSdk 26 / targetSdk 28 / compileSdk 35`，依据 `app/build.gradle.kts:12-21`）。
> 目标运行环境：Android 10–16；五号机 WebView 内核版本 83；内置 maccms 影视站跑在本机 HTTP 服务；播放页为 App 内 WebView + DPlayer + hls.js；局域网访问靠手机 IPv4。
> 版权中性声明：本能力只做**中性的本机/局域网影音服务与转发通道**，不内置、不推荐、不默认接入任何盗版片源；片源合规责任由用户自行承担。

---

## 1. 决策摘要（先看结论）

### 1.1 结论

| 项 | 结论 |
|---|---|
| **首选方案** | **DLNA/UPnP（DMC 控制点 + 本机媒体代理）**。国内主流电视/盒子/PC 播放器原生支持 DLNA，无需 GMS、无需电视端装额外 App，协议开放、可控。 |
| **MVP 实现路径** | 以 **DLNA AVTransport:1** 为唯一首阶段协议；优先评估 `CarGuo/GSYVideoPlayer` 的 `gsyvideoplayer-cast` 模块（基于 jUPnP 3.0.3，带 Loopback 自测接收器）作为**独立投屏库候选**；若其依赖（AndroidX/播放器内核）与本工程现状冲突，则退回直接集成 `org.jupnp:jupnp` 协议栈自写控制点。 |
| **可选增强（P1/P2）** | **FCast**（MIT，开放协议，mDNS 发现，HLS/DASH/MP4，接收端 APK 可自装）作为第二阶段可选增强；Google Cast、AirPlay、Miracast、乐播/厂商闭源 SDK 首阶段**不采用**。 |
| **关键前置改造** | 投屏前必须在手机侧起一个**局域网可达的媒体代理**，把 `127.0.0.1/localhost`、带 Cookie/Referer/令牌的 m3u8/mp4，重写为「手机局域网 IP + 代理端口 + 一次性会话凭证」的 URL，再交给电视。**不能把本机回环地址 URL 直接丢给电视**（电视路由不到手机的 127.0.0.1）。 |
| **接收端（电视/盒子）** | **3.5.110 已正式立项并交付独立 APK「AgentOS 投屏」**：基于 **`addozhang/leancast`（Apache-2.0，纯 Kotlin，Media3/ExoPlayer 1.3.1，minSdk 21，APK 约 5 MB，domain 协议核心含 90 个 JVM 单测与 E2E 脚本）** 的 `domain/` 协议核心自建产品层，包名 `com.agentos.castreceiver`；详见 §4.3/§4.4 与 `artifacts/cast110-receiver/`。需要 AirPlay 时再评估 `weenas/castbay`（GPL-3.0，勿拷源码进非 GPL 项目）。 |
| **无电视验证** | 无真机电视时，用 PC 上的开源 UPnP 接收端（gmediarender/upmpdcli/VLC/Kodi/mpv DMR）或自写 Python 模拟 SSDP + AVTransport 端点做发现、拉流、抓包验证；GSY cast 自带 Loopback 接收器可做单机闭环自测；也可在 Android 盒子/模拟器装 LeanCast APK 验证真实 DMR 兼容。 |
| **合规红线** | 不逆向、不反编译、不夹带任何商业投屏 SDK（含乐播）的 `.so`、密钥、反编译产物；仓库公开（Gitee），合规审计必须可控。 |

### 1.2 MVP 范围（P0 边界）

**纳入**
- 局域网 DLNA 设备发现（SSDP M-SEARCH，`MediaRenderer:1`）。
- 设备选择列表（名称、地址、类型、可播放媒体类型）。
- 从 maccms/WebView 播放页捕获当前真实媒体 URL（m3u8 / mp4 优先）。
- 手机局域网媒体代理：HLS master/media playlist、分片、密钥、相对 URI 重写；Range 透传；会话级访问凭证；Cookie/Referer 在手机侧代发、不泄露给电视。
- AVTransport 控制：`SetAVTransportURI → Play → Pause/Seek/Stop/GetTransportInfo/GetPositionInfo`；RenderingControl 音量/静音（尽力而为）。
- 状态同步、换集/退出/断网处理；失败降级回退手机本地播放。

**不纳入（P1/P2 再议）**
- FCast 协议、Google Cast、AirPlay、Miracast 镜像。
- 远端/公网穿透投屏（frp 当前暂停，见 §8）。
- 多屏轮询队列、媒体库浏览（ContentDirectory DMS）、字幕轨道复杂编排。

---

## 2. 背景与现状（源码依据）

### 2.1 播放链路现状

- 站内播放由 App 内 `SiteView`（`app/src/main/java/com/agentos/vmprobe/SiteView.java`）承载：WebView 开启 JS、DOM 存储、第三方 Cookie、混合内容放行、免手势起播（`SiteView.java:230-267`）；主框架跳转走白名单（`SiteView.java:49-56,435-453`）。
- 播放器页面是嵌套 iframe 链：`player.js` 用 `MacPlayer.Html` 把 `dplayer.html` 装进 iframe（`tools/noads/player.js:1`）；`dplayer.html` 内 `parent.player_aaaa` / `parent.MacPlayer.PlayUrl` 取当前播放地址（`tools/noads/dplayer.html:261-263`）。
- HLS 优先走 hls.js（`useHlsJs` 判定，`HLSJS_TYPE='machls'`）：`new Hls()` → `hls.loadSource(video.src)` → `hls.attachMedia(video)`，实例存入 `hlsInstances`（`dplayer.html:270-298`）。MSE 挂上后 `<video>.src` 会变成 `blob:` 地址，原始 m3u8 地址只存在于 hls.js 实例/配置里（详见 §5.1）。
- 本地站点：maccms http `127.0.0.1:8091`，门户 http `:8090`，站点/门户 https `:8443/:8444`（`Templates.java:417-452`）；源站 m3u8 多为站外 CDN（白名单见 `SiteView.java:49-56`）。

### 2.2 工程约束（影响选型）

- 依赖现状：仅 `org.mindrot:jbcrypt:0.4` 与内置 `zxing-core-3.5.3.jar`，**未引入 AndroidX**（`app/build.gradle.kts:57-62`）。任何带 AndroidX/mediarouter/播放器内核的投屏库都要评估迁移成本。
- 权限现状：`INTERNET / WAKE_LOCK / ACCESS_NETWORK_STATE / FOREGROUND_SERVICE / REQUEST_IGNORE_BATTERY_OPTIMIZATIONS / RECEIVE_BOOT_COMPLETED / REQUEST_INSTALL_PACKAGES / CAMERA`（`AndroidManifest.xml:4-16`）；**尚无 `ACCESS_WIFI_STATE`、`ACCESS_FINE_LOCATION`（SSDP 多网卡识别可能需要）、也未声明 `FOREGROUND_SERVICE_TYPE`**。
- 明文流量：`usesCleartextTraffic="true"`，`network_security_config.xml` 对私网/系统默认放行明文（`AndroidManifest.xml:26-27`、`res/xml/network_security_config.xml:6-10`）。
- 目标设备仅 arm64-v8a（`build.gradle.kts:20`）；远端 32 位老机方向不在本工程推进范围。

---

## 3. 投屏方案对比

### 3.1 总览对比表

| 方案 | Android 10–16 / 无 GMS 适配 | 国内电视/盒子兼容 | 权限与系统限制 | 可用开源库/实现 | 实现复杂度 | 合规/隐私风险 | 结论 |
|---|---|---|---|---|---|---|---|
| **DLNA/UPnP**（SSDP + AVTransport + RenderingControl） | 好。纯 Java 协议栈，不依赖 GMS；App 作为 DMC 控制点。`minSdk 26` 可承载。 | 好。主流国产智能电视/盒子/PC 播放器（VLC、Kodi、mpv、PotPlayer 类）原生支持 DMR。 | 需局域网 UDP 多播（239.255.255.250:1900）；部分系统需持有 `WifiManager.MulticastLock`；多网卡识别可能要 `ACCESS_WIFI_STATE`/位置态；无 GMS 依赖。 | jUPnP、Cling（EOL）、GSY cast 模块、YAACC（参考） | 中：发现/控制可直接用协议栈；难点在媒体代理与 URL 重写（§5）。 | 低-中：仅局域网通信；需做会话凭证与访问控制，避免开放代理。 | **推荐（首选）** |
| **Google Cast / Chromecast** | 差。Sender SDK 是 Google Play Services 的一部分，国内无 GMS 环境装不上；SDK 要求 `minSdk 24`，并需在 Cast Developer Console 注册应用拿 Receiver App ID（官方文档见 §11）。 | 差。Chromecast 设备国内不普及；无 GMS 的电视/盒子无法接收标准 Cast。 | 强依赖 Play Services、MediaRouter；需网络与 Google 服务可达。 | 官方 `play-services-cast-framework`；无 GMS 下不可用。 | 高（且在本环境不可落地）。 | 中：设备注册、账号体系与 Google 服务耦合。 | **不推荐（本工程）** |
| **AirPlay** | 差。Apple 未提供 Android 官方 Sender SDK；协议私有、未公开规范。 | 差。非苹果电视/盒子原生接收 AirPlay 需第三方接收端。 | 私有协议，无公开 Android 发送 API。 | 开源侧多为**接收端**（shairport / airplay2-receiver 等），非发送端。 | 高且不可控。 | 中-高：私有协议实现与认证风险。 | **不推荐** |
| **Miracast / 系统无线投屏（WiFi Display）** | 受限。Miracast 会话由系统 Settings 发起，**第三方 App 没有公开 API 作为发送端**建立 P2P 投屏会话；`MediaProjection` 只能录屏/采集，不能直接配对 Miracast 接收端。 | 取决于电视是否支持 Miracast（多数新国产电视已弱化）。 | 系统级功能，App 无公开发送接口；需 WiFi P2P/直连相关能力。 | 无公开第三方发送栈；系统「无线投屏」入口。 | 高（且接口不可得）。 | 低-中：镜像会暴露整屏内容，隐私面大。 | **不推荐（App 内自建）**；如需镜像可走系统入口或 P2 自建接收端方案（§3.3） |
| **乐播 / 厂商闭源 SDK（含各电视厂商推送 SDK）** | 取决于 SDK 提供的 AAR 与架构；多数闭源 SDK 带签名校验、云端鉴权、`.so` 混淆。 | 好（目标品牌覆盖强）。 | 通常需 App 签名/包名绑定、联网激活、厂商服务可达；集成后受 SDK 版本与商务条款约束。 | 闭源 AAR/`.so`，无开源实现。 | 中-高：接入文档与商务授权为准。 | **高**：许可/版权/协议风险；仓库公开后夹带闭源产物审计不可控；升级易失效。 | **不推荐（含逆向本地使用，见 §3.2）** |

### 3.2 关于「乐播等商业 SDK 不商用、只本地玩，能否逆向用」的明确结论

**不建议、也不纳入本工程的实现路径。** 理由：

1. **许可与协议风险**：商业投屏 SDK（乐播等）通常有 EULA 明确禁止反编译、逆向、剥离授权校验、非授权二次分发；即使个人本地使用，逆向/破解也可能违反许可协议与相关法律。本工程仓库为**公开 Gitee 仓库**，不能夹带逆向得到的 SDK、密钥、签名绕过补丁或反编译产物。
2. **技术不可控**：这类 SDK 普遍有签名/包名校验、云端鉴权、`.so` 混淆与加密；系统升级、ROM 差异、签名变化都可能让集成失效；出问题无法自查源码。
3. **合规审计不可控**：公开仓库引入闭源/逆向组件，在交付与安全体检时难以说明来源与授权链。
4. **本调研不提供任何逆向/破解步骤、工具或绕过方法。**

**合规替代路径（按优先级）**：
- **官方个人/试用 SDK**：若确需某厂商/乐播能力，先向其官方渠道申请个人/试用授权，拿到正式 AAR、授权范围与商用边界后再评估；注意个人授权常禁止商用、禁止二次分发，且可能绑定包名/签名。
- **开源 DLNA/UPnP**：见 §3.1、§4。
- **系统 Miracast / 系统无线投屏**：引导用户走系统 Settings 入口发起，App 不自建发送会话。
- **自建接收端（P2 备选）**：`MediaProjection` 采集 + WebRTC/自建协议到自写接收端（手机/PC/盒子），或参考 scrcpy 类本地自用方案；这是自建链路，不依赖商业 SDK。
- **FCast 开放协议**：见 §4.2。

### 3.3 镜像类补充（不作为首阶段）

- **scrcpy 类**：面向 USB/TCP 把 Android 画面镜像到 PC，适合调试与本地自用，不是面向电视的媒体投递协议；可作为 PC 端观测/调试参考，不进入 App 投屏链路。
- **WebRTC 自建**：手机采集/编码 → 局域网 WebRTC 推流到自写接收端，可控但复杂度高，列入 P2 探索。

---

## 4. 开源方案 / 协议栈对比（候选落地组件）

> 下列版本、坐标、许可证均以检索时官方仓库/仓库元数据为准；**与本工程 WebView 83、`minSdk 26`、无 AndroidX 现状的兼容性均为待实测假设**，立项后需先做最小集成验证。

### 4.1 组件对比表

| 组件 | 角色 | 许可证 | 关键特性 / 坐标 | 与本工程适配点 | 风险/备注 | 结论 |
|---|---|---|---|---|---|---|
| **CarGuo/GSYVideoPlayer `gsyvideoplayer-cast`** | 独立投屏库（SPI 抽象 + DLNA 实现） | Apache-2.0（仓库 LICENSE） | v14.1.0；`minSdk 26`；基于 **jUPnP 3.0.3**；SPI：`CastCapability / CastProvider / CastSession / CastListener`；默认实现 `JupnpDlnaProvider / JupnpDlnaSession`，走 **AVTransport:1**；`CastMediaInfo` 带不可变 `startPositionMs`，链路 `SetAVTransportURI → Play → Seek` 续播；内置 **Loopback 接收器**与 `CastDemoActivity`（设备选择 + Loopback 开关）。Jitpack：`com.github.CarGuo.GSYVideoPlayer:gsyvideoplayer-cast:v14.1.0` | minSdk 26 与本工程对齐；作为独立库配合现有 WebView，**不强替换 DPlayer**。 | 模块可能传递依赖 AndroidX / 播放器内核（IJK/Media3 等），需剥离或评估迁移；本工程当前无 AndroidX，集成成本待实测；上游活跃度与维护节奏需跟踪。 | **首选 DLNA MVP 候选（先做 Spike 验证）** |
| **org.jupnp:jupnp** | 纯 Java UPnP/DLNA 协议栈 | CDDL-1.0（Maven Central 元数据）；弱 Copyleft | SSDP 发现、设备描述解析、AVTransport/RenderingControl 调用、事件订阅；Maven `org.jupnp:jupnp`（检索到 4.0.0，GSY 内用 3.0.3）。 | 若 GSY 模块依赖过重，可直接用 jUPnP 自写控制点，纯 Java、无 UI 绑定。 | CDDL 对**修改 jUPnP 本身**有源码披露要求；从 App 链接调用一般可商用，分发时需保留声明；Android 上多播锁、线程模型需自行处理。 | **备选协议栈（直连自写）** |
| **futo-org/fcast（Sender SDK）** | 开放协议 Sender | MIT（仓库 LICENSE.md） | mDNS 发现；HLS / DASH / MP4；播放控制（暂停/续播/seek/音量）；状态回推；接收端覆盖 Android/桌面/webOS/Tizen；兼容 Google Cast Default Media Receiver（可选）。Jitpack：`org.futo.gitlab.videostreaming.fcast-sdk-jitpack:sender-sdk-minimal:0.4.0`，需另引 `net.java.dev.jna:jna:5.13.0@aar`（排除 SDK 传递的 jna）。 | 协议开放、无 GMS 依赖；作为 DLNA 之外的第二协议增强。 | 需电视/盒子装 **FCast Receiver** 才能接收（国内电视默认没有）；JNA 引入原生库；协议生态较新，设备覆盖有限。 | **P1/P2 可选增强** |
| **YAACC** | Android UPnP/DLNA 客户端/服务端参考实现 | GPL-3.0-only | 可作 DMC/DMS/DMR，支持 OpenHome/MusicCast/FCast/Snapcast 等；Android 8.1+。 | **仅作协议交互与 UI 参考**，阅读其 AVTransport 调用与状态映射。 | **GPL-3.0 强 Copyleft，不能作为库链接进本工程分发**；不得拷贝其源码到本仓库。 | **参考（不链接）** |
| **addozhang/leancast** | Android TV / 电视盒子侧开源 DLNA 接收器（DMR） | **Apache-2.0** | 纯 Kotlin 无原生库，APK 约 5 MB；完整 `MediaRenderer:1`（SSDP、AVTransport/RenderingControl/ConnectionManager、GENA 事件）；Media3/ExoPlayer 1.3.1 + MediaCodec 硬解，HLS/MP4/MKV/HTTP-FLV 尽力；`minSdk 21`、targetSdk 28；`domain/` 为纯 JVM 协议核心，含 90 个 JVM 单测与 `tools/e2e_control_point.py` E2E 脚本。 | 发送端本身不直接集成；可直接装 APK 在自有测试盒子/模拟器验证真实 DMR，或 fork 其 Apache-2.0 协议核心自建 TV 接收端产品层/UI/准入控制。 | 不做 AirPlay/Miracast/Google Cast；无 PIN/密码准入；社区真机矩阵仍小；改造成自有产品需补前台服务/MediaSession/遥控器 OSD 与品牌替换。 | **TV 盒子接收端首选基线（参考/自建均可）** |
| **gocnpan/go2tv**（另见 `alexballas/go2tv`） | PC/命令行投屏工具 | MIT | Go 编写，向 UPnP/DLNA DMR 与部分 Chromecast 投递本地文件/直播流；GUI/CLI；含字幕、seek、转码选项。 | 用作 **PC 端对照工具**：同一媒体文件分别用 go2tv 与本 App 投递，比对设备与控制行为。 | 工具型项目，非库；`alexballas/go2tv` 功能更全，二者别混淆。 | **测试对照工具** |
| **4thline/cling** | 老牌 Java/Android UPnP 栈 | LGPL / CDDL 双许可 | 规范符合性好，文档全；**项目已 EOL、不再积极维护**（仓库页明示）。 | 仅作协议 API 与行为参考。 | 停滞风险高；Android 平台级要求旧；不建议新项目采用。 | **不推荐新采用** |

### 4.2 许可证对分发的影响（评审要点）

- **Apache-2.0 / MIT**：可商用、可闭源分发，需保留版权与许可声明；GSY cast、FCast、go2tv、LeanCast、VLCDLNA 属此类，风险低。
- **CDDL-1.0 / LGPL（jUPnP、Cling）**：弱 Copyleft，**链接/调用通常允许闭源分发**；需保留许可声明、允许用户替换该库；若**修改**了协议栈源码，修改部分需按对应许可证开放。
- **GPL-3.0（YAACC、CastBay、Screenatic）**：强 Copyleft，**禁止作为库链接进本工程或拷贝源码**；仅可阅读参考，或作为独立 APK 直接给用户安装（不把源码并入本仓库）。
- 立项时需在仓库 `NOTICE`/开源声明中逐项登记组件、版本、许可证与来源链接。

### 4.3 电视盒子 / Android TV DLNA 接收端对比与推荐路线

> 完整调研见配套文档 `tools/tvbox-dlna-receiver-research.md`（2026-12-25）。核心事实：TV 盒子主流 DMR 实现是 **SSDP 发现/通告 + 内嵌 HTTP/SOAP（device.xml、SCPD、AVTransport/RenderingControl/ConnectionManager）+ GENA 事件 + Media3/ExoPlayer（或 VLC）播放**。GSY cast / jUPnP 是**发送端（DMC 控制点）**，不能替代接收端。

| 项目 | 形态 / 语言 | 许可证 | 协议与播放 | 结论 |
|---|---|---|---|---|
| `addozhang/leancast` | Android TV DMR；纯 Kotlin，无原生库，APK 约 5 MB，`minSdk 21` | **Apache-2.0** | SSDP + AVTransport/RenderingControl/ConnectionManager + GENA；Media3 1.3.1，HLS/MP4/MKV 尽力；`domain/` 90 个 JVM 单测 + E2E 脚本 | **首选基线，已在 3.5.110 实测并 fork**：原版 APK 在五号机跑通全链路；自建 `com.agentos.castreceiver` 以其 `domain/` 为基础，MP4/HLS E2E 均 PASS |
| `weenas/castbay`（映湾投屏） | Android TV/盒子；Kotlin + Compose + JNI（UxPlay/OpenSSL） | **GPL-3.0** | AirPlay 镜像/音乐/视频 + DLNA DMR；PIN/密码准入 | 需要 AirPlay 或完整现成接收器时直接推荐 APK；**GPL 源码不要拷进非 GPL 项目** |
| `mikeaifetel/screenatic` | Android TV 接收端；UxPlay + DLNA | GPL-3.0 | AirPlay + DLNA DMR；硬解 H.264 | 备选；较新，DLNA 偶发连接重置 |
| `lovecodefree/ming-tv`（Gitee） | Android TV/投影播放器；Java，TVBox 风格 | 以仓库为准 | `DlnaService`（SSDP 1900 + HTTP 9754）；ExoPlayer/IJK 双内核 | 参考 Java 版 DMR 与播放器/本地代理集成；注意 TVBox 源生态合规 |
| `zxc72/vlcdlna`（Gitee） | Android TV DMR；Java | Apache-2.0 | AVTransport/RenderingControl + SSDP；libVLC，RTSP/HLS/RTMP | 需要 libVLC 全格式解码时参考；包体较大 |
| `YAACC` | Android UPnP/DLNA 客户端/服务端/渲染器 | GPL-3.0 | 大而全，2026-12 仍活跃 | 仅查协议边界/状态机，不搬源码 |

**推荐路线（3.5.110 已执行，原「仅规划」状态解除）**：
1. **验证（已完成）**：五号机 `2020ba9a` 安装 LeanCast 原版 `v0.3.9-beta.1`（`app.solocraft.leancast`）作为 DMR，用 `tools/e2e_control_point.py` 对本地 MP4 跑通 SSDP 发现 → desc.xml → SCPD → SetAVTransportURI → Play → GetPositionInfo → Seek 1:00 → Pause → Resume → Stop（E2E PASS，记录见 `artifacts/_cast110/e2e_leancast.log`）。
2. **自建接收端（已完成）**：基于 LeanCast 的 Apache-2.0 `domain/` 协议核心（保留 LICENSE、新增 NOTICE 与改动说明）构建独立 APK `com.agentos.castreceiver`，应用名「AgentOS 投屏」，纯 Kotlin 无原生库、全 ABI 单包（release 5,472,204 B）；自建 `ControlServer`/`SsdpAgent`/`ReceiverService`（前台服务 + MediaSession + 通知）、Media3/ExoPlayer 播放 HLS/MP4/MKV、中文 TV 遥控器 UI、可改投屏名、开机自启（默认开）、Leanback 入口、遥控器 OSD、设备准入（默认关；开启后新发送端 IP 在 TV 上允许/拒绝，60s 超时拒绝，白名单管理）、诊断日志（内存环形缓冲查看/复制/清空）；已去除 LeanCast 品牌与更新外链，不引入 CastBay/Screenatic/YAACC 等 GPL 源码。
3. **AirPlay 需求**：直接推荐 CastBay APK（GPL-3.0，独立分发），或另行评估 UxPlay；不要在非 GPL 主工程里拷 GPL 代码。
4. **不要从零写 SSDP/SOAP/GENA**：真实兼容坑集中在各发送端非标准 SOAP/DIDL 转义、MulticastLock/AP 隔离、GENA LastChange、`127.0.0.1` 代理地址在盒子侧不可达与 HLS 相对分片/密钥重写。

### 4.4 3.5.110 接收端实现与验证结论（2026-12-25）

- **产物**：`artifacts/cast110-receiver/AgentOS-CastReceiver-1.0.0.apk`（= `app-release.apk`，5,472,204 B；`app-debug.apk` 7,462,691 B）；源码工程 `D:\work\virtual\cast-receiver\`（独立辅助仓 `https://gitee.com/smalleryuan/debian-app-cast-receiver`，Release `castreceiver-v1.0.0` / ID `1515318`，APK 直链 `https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/download/castreceiver-v1.0.0/AgentOS-CastReceiver-1.0.0.apk`）；构建/实现说明 `artifacts/cast110-receiver/RECEIVER_BUILD.md`、验证记录 `artifacts/cast110-receiver/VERIFY.md`；截图 `screenshot_home2.png`（运行态）、`screenshot_playing.png`（播放态）。
- **控制点 E2E**：在五号机 `2020ba9a`（vivo V1921A / Android 10，Wi-Fi 192.168.0.5）上使用 `tools/e2e_control_point.py` 的 LAN 适配版（Windows 多网卡时必须 `setsockopt(IP_MULTICAST_IF, 192.168.0.63)`，否则组播从 vEthernet 出导致收不到 M-SEARCH 回复）：
  - MP4 `http://192.168.0.63:8765/cast-test.mp4`：`E2E PASS`（SetAVTransportURI/Play 200，TrackDuration=0:01:20，Seek 1:00 后 RelTime=0:01:00，Pause→PAUSED_PLAYBACK，Resume→PLAYING，Stop→STOPPED，未知动作返回 500/errorCode 401）；日志 `e2e_mp4_final.log`。
  - HLS `http://192.168.0.63:8765/cast-test.m3u8`：`E2E PASS`（Seek 后 RelTime=0:01:01）；日志 `e2e_hls.log`。
- **MediaSession / 前台服务**：`dumpsys media_session` 显示 `AgentOSCastReceiver com.agentos.castreceiver/AgentOSCastReceiver` 为 media button session，active=true；播放时通知与前台服务正常。
- **准入控制**：默认关闭以保持标准 DLNA 兼容；开启后首个来自新发送端 IP 的 `SetAVTransportURI` 会挂起并在 TV 界面弹「设备 x.x.x.x 请求投屏」，允许后入白名单，拒绝/60s 超时拒绝；设置页可逐条移除/清空白名单（实现文件 `Admission.kt`；本轮完成代码与 UI 落地，未单独做自动化准入拒绝 E2E）。
- **已知限制**：准入按 IP 判定；诊断日志仅内存缓冲（重启清空，未落盘）；release 用 debug 证书签名；targetSdk 28；HLS/MP4 已实测，MKV/杜比/特殊字幕轨取决于设备解码器。发布位置未定：因是独立 APK 且体积/架构与主 App 不同，建议单独 tag/Release（如 `castreceiver-v1.0.0`）或单独附件，不塞进主 App `v3.5.109`/`v3.5.110` Release 的 APK 分卷，待主任务确认后再上传。

---

## 5. 推荐 MVP：DLNA 闭环（P0 流程）

### 5.1 闭环总览

```
[App 内 WebView 播放页]
        │ ① 捕获当前媒体 URL / 起始位置 / 字幕
        ▼
[手机本地：投屏会话管理器]
        │ ② 申请 MulticastLock / 多网卡
        ▼
[SSDP 发现] ── M-SEARCH st:urn:schemas-upnp-org:device:MediaRenderer:1
        │ ③ 收集 DMR：URL 描述、服务列表、友好名、媒体格式
        ▼
[设备选择 UI]（名称 / 类型 / 可达性）
        │ ④ 用户选定
        ▼
[手机局域网媒体代理]（新端口，会话凭证）
        │ ⑤ 把原始 URL 重写为 http://<手机局域网IP>:<代理端口>/<会话路径>...
        ▼
[AVTransport SetAVTransportURI] → [Play]
        │ ⑥ 电视向手机代理拉流（分片/密钥/字幕都经代理）
        ▼
[控制与状态同步] Pause / Seek / Stop / GetTransportInfo / GetPositionInfo / 音量
        │ ⑦ 异常：发现掉线 / 拉流失败 / 换集 / 退出
        ▼
[失败降级] 停止远端 → 回退手机 WebView 本地播放（保留起始位置）
```

### 5.2 时序（控制点 ↔ 电视 DMR ↔ 手机代理）

```
App(DMC)                TV(DMR)                  手机媒体代理
   │  SSDP M-SEARCH ──▶│                         │
   │  ◀── 200 OK (LOCATION/DEVICE DESC) ──        │
   │  取设备描述 ─────▶│                         │
   │  ◀── AVTransport/RenderingControl SCPD ──    │
   │                                           │
   │  SetAVTransportURI(CurrentURI=代理URL,     │
   │   CurrentURIMetaData=元数据) ──▶│          │
   │  ◀── 200 OK ────────────────────│          │
   │  Play(1) ─────────────────────▶│          │
   │                                │  GET 代理URL (Range/Cookie 由代理代发) ──▶│
   │                                │◀── 206/200 分片/playlist/密钥 ──       │
   │  GetPositionInfo ─────────────▶│          │
   │  ◀── TrackPosition / TrackDuration ──      │
   │  Pause / Seek / Stop ─────────▶│          │
   │  GetTransportInfo ─────────────▶│          │
   │  ◀── PLAYING/PAUSED/STOPPED ──            │
```

### 5.3 首阶段控制能力（尽力而为，按设备实现差异降级）

- **AVTransport:1**：`SetAVTransportURI`、`Play`、`Pause`、`Seek`、`Stop`、`GetTransportInfo`、`GetPositionInfo`、`GetMediaInfo`。
- **RenderingControl:1**：`SetVolume`、`GetVolume`、`SetMute`、`GetMute`（部分电视/盒子不暴露或音量策略不同，失败仅记录，不阻断主流程）。
- **事件订阅**：可选订阅 AVTransport 事件变量 `TransportState / Position / CurrentTrack`，替代轮询；网络不稳时退回定时 `GetPositionInfo`。

---

## 6. P0 专项：maccms / WebView 播放页投屏

### 6.1 如何从 WebView 捕获真实媒体 URL

当前页面是「主框架 → MacPlayer iframe → dplayer.html iframe」三层结构（依据 §2.1），可用三条路径互补，按可靠性排序：

**路径 A：读取播放器实例/配置（首选，拿原始未转码地址）**
- 在 `dplayer.html` 上下文执行 JS，读取：
  - 当前地址：`parent.MacPlayer.PlayUrl`（原始 m3u8/mp4）、`parent.player_aaaa`（含 `url / url_next / qualities / note` 等，`dplayer.html:261-263`）。
  - DPlayer 实例：当前 `new DPlayer(...)` 句柄（需在页面侧把实例挂到 `window.dp` 或从 `hlsInstances`/DPlayer 全局取）；`dp.video.currentSrc / dp.options.video.url`。
  - hls.js 实例：`hlsInstances` 数组（`dplayer.html:280`）；`hls.levels / hls.currentLevel`；`hls.manifest`（master playlist 解析结果）。
- 起始位置：`dp.video.currentTime` / `hls` 当前播放位置，用于续播（对应 GSY `startPositionMs` 语义）。
- **注意跨 iframe**：同站同源时 `parent.xxx` 可直达；若播放器被拆到不同源，需通过 `postMessage` 让页面侧回传。现有 `dplayer.html` 已用 `parent.postMessage({source:'mac-player',type:'play_fail'...})` 做失败回传（`dplayer.html:77`），可复用同一通道补一条「媒体信息回传」。

**路径 B：拦截网络请求（兜底，拿实际请求到的 playlist/分片 URL）**
- WebView 侧 `WebViewClient.shouldInterceptRequest` 抓 m3u8/mp4/ts/key 请求 URL；Android 10+ 对拦截请求的响应能力有限（只能喂本地资源流，不能改原生播放决策），主要用于**观测与补充**：确认真实域名、是否带查询令牌、密钥地址、是否相对路径。
- 结合 `evaluateJavascript` 钩住 `fetch / XHR`，记录 hls.js 实际加载的 master/media playlist 地址。

**路径 C：读取 `<video>` 元素（最后兜底，常为 blob:）**
- `document.querySelector('video').src` / `currentSrc`：MSE 挂载后多为 `blob:` 或空，**不能直接投给电视**；只能判断是否在播、拿当前 `currentTime/duration`。

**blob: / MSE 场景处理**
- hls.js 用 MSE 把分片 append 到 `MediaSource`，`video.src=blob:`，电视侧无法解析该 blob。必须回到 hls.js 实例/配置取**原始 m3u8**；若实例拿不到（无全局句柄），退到路径 B 抓最近一次 m3u8 请求；都失败则提示「当前片源暂不支持投屏，保持本地播放」。
- DASH（mpd）/ flv / magnet 首阶段不在投屏支持范围，捕获到则在 UI 标注不支持。

### 6.2 为什么不能把 `localhost / 127.0.0.1` URL 直接丢给电视

1. **路由不可达**：`127.0.0.1 / localhost` 在每台设备上指向自己。电视拿到 `http://127.0.0.1:8091/xxx.m3u8` 会去连**电视自己**的回环，而不是手机（依据：站点本机绑定现状 `Templates.java:429`；电视与手机是不同网络命名空间）。
2. **服务只监听回环/内网**：本机 nginx/PHP 绑定在 `127.0.0.1`，电视侧网络栈根本访问不到；需经手机上监听 `0.0.0.0`（或局域网 IP）的代理中转。
3. **鉴权与凭证不能外显**：播放 URL 常带 Cookie、Referer、查询令牌、`token/sign`；直接把带凭证的 URL 写进 AVTransport，会暴露给电视/局域网日志，且电视侧不会自动带手机 Cookie。
4. **相对 URI / 跨域分片**：m3u8 内的分片、密钥、字幕可能是相对路径或另一域名；电视按自身上下文解析会错，必须由代理在手机侧重写为可达绝对地址。
5. **自签证书**：本机 https（8443/8444）用自签 CA（`tls-gen.sh:18-83`），电视/播放器默认不信任；代理走 http 局域网通道可规避证书校验问题（内网前提下）。

### 6.3 手机局域网媒体代理设计（P0 核心）

**角色**：在 App 内（或 guest 内）起一个监听 `0.0.0.0:<代理端口>` 的轻量 HTTP 服务，对外只暴露「会话路径 + 一次性凭证」；电视只与这个代理对话，代理再代手机向原始源（本机 nginx 或站外 CDN）取流。

**URL 模型（建议）**
```
http://<手机局域网IPv4>:<代理端口>/c/<sessionId>/m.m3u8?tok=<一次性令牌>
http://<手机局域网IPv4>:<代理端口>/c/<sessionId>/seg/<序号>.ts?tok=<令牌>
http://<手机局域网IPv4>:<代理端口>/c/<sessionId>/key?tok=<令牌>
http://<手机局域网IPv4>:<代理端口>/c/<sessionId>/sub.vtt?tok=<令牌>
```

**必须实现的能力**

| 能力 | 要求 |
|---|---|
| **地址重写** | 原始 URL 是本机回环（`127.0.0.1/localhost`）或站外 CDN 都由代理回源；对外只给代理 URL。master/media playlist 内的分片、密钥、字幕、分辨率变体链接全部重写到代理路径。 |
| **Range 透传** | 代理转发并透传 `Range` 头，回源支持 206；本地文件分片按区间回写；不支持 Range 的源要在响应里如实告知，避免播放器误判。参考现有 LanPortal 分片发送：`sendFile(...)` 解析 `bytes=`、返回 206/416、`Content-Range`/`Accept-Ranges`（`LanPortal.java:4775-4841`）。 |
| **HLS 处理** | master playlist：保留变体带宽/分辨率，重写变体 URI；media playlist：重写 ts 分片与 `#EXT-X-KEY` 密钥 URI；`#EXT-X-MAP`（init 分片）同样重写；直播/切片边界按 hls 规范透传。 |
| **密钥/鉴权** | 加密 HLS 的密钥请求由代理代发，不把密钥 URI 直接给电视；回源时携带手机侧保存的 Cookie/Referer/Authorization/查询令牌；凭证只存手机内存/会话，不写进对外 URL 的可见部分（令牌用一次性/短期随机串）。 |
| **相对/绝对 URI** | 用 playlist 所在基准 URL 解析相对路径（`../x.ts`、`/abs/x.ts`、`http://...`），再统一改写为代理绝对 URL。 |
| **代理访问控制** | 仅响应白名单会话路径；校验 `sessionId + 令牌`；拒绝未登记会话的任意路径请求；**不做任意目标转发**（非开放代理，见 §9）。 |
| **编码/容器兼容** | 首阶段优先 HLS（TS/AAC 常见组合）与 MP4(H.264/AAC)；H.265/HEVC、AV1、AC3/EAC3、DTS 等电视兼容度不一，捕获后在 UI 标注「可能不兼容」；转码不在 P0（CPU/功耗约束），如必须转码列 P2。 |
| **字幕** | 外挂 SRT/VTT：代理拉取后转为 WebVTT（或按 DMR 支持的侧载方式），经代理 URL 提供；字幕轨道作为 `CurrentURIMetaData` 或独立字幕 URL 传递；ASS/SSA 首阶段不保证。现有工程已有 SRT/VTT/ASS 解析与转 VTT 能力可参考（`SubParser.java`、LanPortal 字幕匹配逻辑 `LanPortal.java:4628` 附近）。 |
| **会话生命周期** | 投屏建立时登记会话（原始源、凭证、起始位置、字幕）；暂停/退出/失败/离开播放页时回收会话与临时缓存；会话过期自动清理。 |

**回源与凭证存放**
- Cookie：从 `CookieManager` 取对应域 Cookie（`SiteView.java:265-267` 已开启），仅在代理回源请求头携带，不下发电视。
- Referer / Origin：按源站要求在代理回源时补齐；电视请求代理时不需要也不应携带这些。
- 令牌：`SecureRandom` 生成 16B 以上随机串（可参考 PeerManager 的 `SecureRandom` 用法，`PeerManager.java:29`），会话级绑定。

### 6.4 状态同步、换集、退出与降级

| 场景 | 行为 |
|---|---|
| **正常播放** | 代理持续供流；定时/事件同步 `TransportState / Position / Duration` 到 App UI，进度与手机本地进度可对照。 |
| **暂停/继续/拖动** | 控制点发 `Pause / Play / Seek`；代理无需断会话；Seek 后电视按新位置拉 Range/分片。 |
| **换集（url_next）** | 检测到 `url_next`（`player.js:17` `PlayUrlNext`）或用户切集：先 `Stop` 上一 URI，登记新会话，再 `SetAVTransportURI(新代理URL) → Play`；起始位置归零。 |
| **退出播放页 / 关闭投屏** | `Stop` → 取消事件订阅 → 回收会话与令牌；若 App 退到后台，由前台服务保活代理（见 §7、§9 权限）。 |
| **断网/设备掉线** | 发现心跳/事件超时判定 DMR 掉线：清理远端会话，提示「电视连接中断」，回退本地播放。 |
| **拉流失败** | 代理回源失败/403/404/超时：通知控制点停止远端，回退 WebView 本地；记录失败原因用于诊断。 |
| **失败降级总原则** | 任何一步失败都不破坏手机本地播放；投屏是「附加输出」，本地播放始终可用。 |

---

## 7. 无电视验证方案（PC 模拟接收端 + 抓包）

> 目标：在没有真机电视/盒子时，验证「发现 → 投递 → 控制 → 拉流 → 状态回读」全链路，并抓包核对 URL 重写、Range、凭证处理。

### 7.1 可选 PC 接收端

| 方案 | 类型 | 说明 | 局限 |
|---|---|---|---|
| **gmediarender / gmrender-resurrect**（`hzeller/gmrender-resurrect`） | 开源 UPnP 渲染器（**音频为主**） | GStreamer 输出音频；可被 SSDP 发现、响应 AVTransport 控制与状态；适合验证**发现/控制/状态协议闭环**。 | 音频 sink，视频画面不验证；Linux 下构建，Windows 需 WSL/编译。 |
| **upmpdcli** | 开源 UPnP 渲染器（音频） | 对接本地音频后端；可验证 AVTransport/RenderingControl 交互。 | 音频向，不验视频。 |
| **VLC / Kodi / mpv（DMR 模式）** | 多媒体播放器内建/插件 DMR | 多数桌面播放器可作为 DLNA 渲染器接收视频投递；验证 m3u8/mp4 真实拉流与画面。 | 各软件 DMR 开关与兼容性不一，需按软件开启。 |
| **MiniDLNA / ReadyMedia** | 仅 **DMS 媒体服务器** | 只做内容浏览/共享，**不是接收渲染端**；不能用来验证投递播放（本工程 3.5.1 已评估跳过，见 §8.4）。 | 不能替代 DMR。 |
| **自写 Python 模拟 DMR** | SSDP + AVTransport HTTP 端点 | 自响应 M-SEARCH、提供设备描述 XML、实现 `SetAVTransportURI/Play/Pause/Seek/Stop/GetTransportInfo/GetPositionInfo`，记录收到的 URL 与请求头；最贴合协议核对。 | 需自行实现 SSDP 多播与 SOAP 解析。 |
| **GSY cast Loopback 接收器** | 库内置自测 | 单机闭环：不连真实电视，在 App 内回环验证 SPI 会话与控制调用（若采用该模块）。 | 不验证真实电视兼容。 |

### 7.2 可执行验证步骤（建议顺序）

1. **环境对齐**：手机与 PC 同一局域网；记下手机 IPv4（`MainActivity.lanIp()`，`MainActivity.java:25039-25057`）与 PC 内网地址；关闭 PC 防火墙对 1900/代理端口的拦截，或临时放行测试端口。
2. **起 PC 接收端**：
   - 协议闭环：PC 跑 gmediarender（或 upmpdcli），`gmediarender -f "PC-DMR-Test"`，观察其在 SSDP 上线。
   - 视频拉流：PC 用 VLC/Kodi 开启 DMR，或用自写 Python 模拟端监听。
3. **发现验证**：App 触发 SSDP 扫描，确认能列出 PC 接收端；核对设备描述里的 `friendlyName`、AVTransport/RenderingControl 服务 URL。
4. **投递验证**：选一个本地 mp4（或 maccms 内可捕获的 m3u8）→ `SetAVTransportURI(代理URL) → Play`；PC 端应开始拉流；抓包（PC 侧 Wireshark / 手机侧抓包工具）确认：
   - 电视/PC 请求的是 `手机IP:代理端口` 而非 `127.0.0.1`；
   - 请求带会话令牌；未登记路径被拒；
   - m3u8 内分片/密钥/字幕已重写为代理 URL；
   - Range 请求透传、回 206；密钥由代理代取。
5. **控制验证**：发 `Pause/Seek/Stop`，核对 PC 端状态变化；`GetPositionInfo/GetTransportInfo` 回读与实际一致；音量/静音调用按设备支持情况记录。
6. **降级验证**：停掉 PC 接收端 / 拔网线 / 关代理，确认 App 检测掉线、回退本地播放、会话回收。
7. **兼容性矩阵**：在 VLC、Kodi、mpv 等不同 DMR 上重复 3–5，记录哪些设备能起播、哪些控制项不支持，形成兼容表。

### 7.3 抓包关注点

- SSDP：M-SEARCH 目的 `239.255.255.250:1900`；响应 `LOCATION` 描述 URL。
- SOAP：`SetAVTransportURI`/`Play` 等动作命名空间与参数名是否符合 AVTransport:1 规范。
- 媒体请求：代理 URL 形态、`Range`、`Content-Range`、`Content-Type`、令牌校验失败的 403。
- 不出现：手机 Cookie/Referer/源站令牌出现在发给电视或代理之外的报文里。

---

## 8. 可复用现有能力（源码核对结论）

> 以下结论均来自工程实际源码；路径相对 `D:\work\virtual`。

### 8.1 媒体代理 / HTTP 服务骨架

- **LanPortal（`app/src/main/java/com/agentos/vmprobe/LanPortal.java`）**：已是一套 Java NIO 局域网 HTTP/HTTPS 服务，`ServerSocketChannel` 绑定 `0.0.0.0`（`LanPortal.java:142`），HTTP 端口池 `{8086,8087,8089,8091,8094,8096,8097}`，HTTPS 端口 `8446`（`LanPortal.java:87-89`）。
  - **可复用**：监听与连接模型、请求解析、Basic Auth 校验、HTTPS 加载本机证书、静态/文件发送与 **Range 分片（206/416、Content-Range/Accept-Ranges，`LanPortal.java:4775-4841`）**、会话/账号体系思路。
  - **不能直接复用**：LanPortal 是文件/目录服务，不是可任意回源的媒体代理；投屏代理需独立模块，避免把文件目录服务暴露成开放转发。
- **ApkServer（`ApkServer.java`）**：8092 端口独立 HTTP 服务供 APK 下载；可参考其单端口服务启停模式。

### 8.2 证书 / HTTPS

- 自签 CA + 服务器证书生成脚本 `dist/maccms10-linux/maccms10/tls-gen.sh`：目录 `/etc/nginx/agentos-tls/`，产物 `site.crt / site.key / ca.crt`；SAN 含 `localhost / agentos / 127.0.0.1 / 当前局域网 IP`；IP 变化自动重发；计算 DER SHA-256 指纹（`tls-gen.sh:18-87`）。
- WebView 按指纹放行本机证书（`SiteView.java:340-353,455-496`）；LanPortal HTTPS 复用同一份证书（`LanPortal.java:79-80,252`）。
- **投屏复用建议**：首阶段代理走**局域网 http**（规避电视不信任自签 CA 的问题）；若后续走 https，可复用同一证书体系，但需解决电视侧信任 CA 问题（导入 CA 或代理 http）。

### 8.3 局域网 IP / 多网卡

- `MainActivity.lanIp()`：枚举 `wlan/ap/eth` 上行网卡取 IPv4 非回环地址（`MainActivity.java:25039-25057`）；结果写入 guest `/tmp/agentos-lan-ip` 供服务脚本读取（`MainActivity.java:90`）。
- **复用**：投屏代理对外宣告的地址、设备选择 UI 展示的手机 IP 都取这套逻辑；多网卡/热点场景按同一口径选地址。

### 8.4 媒体/流媒体与备份组件

- **go2rtc（`Templates.java:4129-4172`）**：摄像头/流媒体网关，API `0.0.0.0:8142`，RTSP `8554`，WebRTC `8555`，HTTP Basic（admin + 随机密码，`go2rtc.yaml`）。它可把 RTSP/多协议流转成 HLS/WebRTC 供浏览器；**对投屏的可复用点**：流媒体转封装/多路分发思路；**局限**：面向摄像头网关，不是 DLNA 发送端，也不直接产出电视可达的 DLNA 投递 URL；首阶段不接入投屏链路。
- **Kopia（`Templates.java:3967-3993`）**：备份仓库服务，`8139`，Basic 认证；**与媒体代理/投屏无直接复用**，仅作既有服务认证模式参考。
- **restic/rclone**：增量备份与远端同步，不涉及实时媒体转发。
- **MiniDLNA / MeTube（3.5.1 评估结论，`README.md:6806`）**：MiniDLNA 无认证、无 Web 管理、postinst 在 Android 沙箱有 audit 失败风险，与「内置服务全部随机密码验证」约束冲突，已跳过；MeTube 仅 Docker 镜像、依赖不匹配且自身无认证，跳过。**DLNA 媒体服务器（DMS）不是本工程首阶段目标**，投屏走 DMC 控制点 + 代理即可。

### 8.5 内网穿透 / 多机

- **frp**：当前按用户要求暂停（`README.md:6807` 等）；远端/公网投屏不在首阶段。
- **PeerManager（`PeerManager.java`）**：既有多机发现/控制通道，用 `DatagramPacket` UDP 广播 + `HttpURLConnection/ServerSocket` 通信，`SecureRandom` 生成令牌（`PeerManager.java:16-29,498-566`）。**可复用**：局域网 UDP 发现、令牌生成、多机可达性探测的模式；**不直接复用**其业务协议作为投屏链路。
- **Caddy / nginx**：本机反代与静态站点（`Templates.java:1767-1820` 等）；代理回源本机站点时可经本机 nginx，避免重复实现 PHP/静态路由。

### 8.6 端口与服务现状（供代理选端口避让）

| 用途 | 端口 | 依据 |
|---|---|---|
| maccms http | 8091 | `Templates.java:429` |
| 门户 http | 8090 | `Templates.java:452` |
| 门户 / 站点 https | 8443 / 8444 | `Templates.java:417,452` |
| LanPortal http / https | 8086 起 / 8446 | `LanPortal.java:87-89` |
| Kopia | 8139 | `Templates.java:3967` |
| go2rtc API / RTSP / WebRTC | 8142 / 8554 / 8555 | `Templates.java:4131,4151-4155` |
| Caddy 静态站 http/https | 8088 / 8448 | `Templates.java:1769,1820` |
| APK 下载 | 8092 | `maccms-shared.conf:47` |

> 投屏代理端口需从上述已占端口之外另选，并做占用探测（复用 LanPortal 选端口顺序思路 `LanPortal.java:133-149`）。

---

## 9. 合规与安全

### 9.1 媒体代理访问控制

- **最小暴露**：代理只监听局域网网卡；只响应已登记会话路径；未登记路径一律 403/404，不列举目录、不暴露其他服务。
- **会话凭证**：`sessionId` + 一次性/短期随机令牌（`SecureRandom`，16B 以上）；令牌与原始源、Cookie 绑定；超时/退出即失效。
- **非开放代理**：代理**不接受**任意目标 URL 转发；回源目标白名单来自当前播放会话（本机 nginx 站点 + 已登记片源域）；禁止把代理当通用 HTTP 转发/翻墙代理使用。
- **凭证不落地外显**：Cookie、Referer、Authorization、源站令牌只在手机侧回源时携带；不写入对外 URL、不写电视可读的元数据、不进日志明文（日志只记会话与状态）。
- **鉴权传递**：回源需要 Basic Auth 的本机服务（go2rtc/Kopia/Caddy 等，见 `SiteView.java:271-310`）由代理读本机 `.admin-pwd` 代发，不下发电视。

### 9.2 隐私与数据面

- 投屏数据面默认仅局域网；不经过云端、不引入第三方统计/埋点。
- 镜像类（Miracast/MediaProjection/WebRTC 采集）会暴露整屏，首阶段不做；如后续探索，需单独提示隐私风险并取得用户授权。
- 退出/回收会话后清理临时分片缓存与凭证。

### 9.3 版权中性表述

- App 定位为中性的本机/局域网影音通道与服务编排工具；**不内置片源库、不内置盗版站点、不推荐盗版资源**。
- 用户通过本工具投递的内容，其版权合法性由用户自行负责；文档、UI、README 不出现「破解/盗版/免费看全网」类表述。
- 第三方片源/采集插件的合规性不在本能力承诺范围内。

### 9.4 安全风险表

| 风险 | 等级 | 缓解措施 |
|---|---|---|
| 代理被当作开放代理转发任意网站 | 高 | 会话白名单 + 目标域登记；拒绝未登记路径与任意目标；不开目录浏览。 |
| Cookie/Referer/令牌泄露到电视或局域网日志 | 中-高 | 凭证仅手机侧回源携带；不进对外 URL/元数据；日志脱敏；令牌短期有效。 |
| 自签证书被电视拒绝 | 中 | 首阶段代理走 http 内网；https 方案需导入 CA 或代理中转。 |
| 局域网未授权设备冒用会话 | 中 | 令牌绑定会话；会话短超时；可选设备 PIN/确认（P1）。 |
| 电视拉流触发源站防盗链/403 | 中 | 代理代发 Referer/令牌；失败明确降级，不反复重试打爆源站。 |
| 闭源/逆向 SDK 引入合规风险 | 高 | 不集成、不夹带逆向产物；只用许可证清晰的开源组件并登记 NOTICE。 |
| 后台保活被系统杀导致代理中断 | 中 | 前台服务 + 电池优化白名单（已有权限项）；掉线检测与本地降级。 |

---

## 10. 待用户确认项（立项前必须拍板）

1. **协议范围**：首阶段是否只做 **DLNA/UPnP**？FCast 是否列入 P1 可选增强？
2. **后台保活**：是否接受投屏时代理以前台服务（Foreground Service）保活、占用通知栏？是否接受「App 退后台后代理维持一段时间再回收」的策略？
3. **代理形态**：媒体代理放在 **App Java 层**还是 **guest Debian 内**（复用 nginx/Caddy）？二者对端口、权限、故障恢复的影响不同。
4. **支持媒体类型**：首阶段是否只保 HLS + MP4（H.264/AAC）？HEVC/AV1/AC3 是否要求尽力兼容或直接不支持？
5. **字幕**：是否需要外挂字幕侧载/代理转换？SRT/VTT 优先，ASS 是否纳入？
6. **覆盖页面**：投屏入口是否只针对 **maccms 播放页**，还是 LanPortal 音视频预览页、其他内置 Web 页也要支持？
7. **证书/鉴权策略**：代理内网 http 可接受吗？是否需要对局域网访问加额外口令/设备确认？
8. **额外协议/共享**：是否需要 SMB/WebDAV 媒体浏览投递？是否需要 ContentDirectory（DMS）能力？
9. **组件许可接受度**：jUPnP（CDDL）弱 Copyleft 链接、GSY cast（Apache-2.0）及其可能的 AndroidX 传递依赖，是否接受引入；是否同意先做 Spike 验证再决定。
10. **验证设备**：无电视阶段以 PC 模拟 DMR 验证是否可接受？是否有可用测试盒子/电视供后期真机验收？

---

## 11. 分阶段实施任务（**仅规划，不进入实现**；确认后再排 3.5.110）

> 下列任务均待 §10 确认后启动；当前不改源码、不 commit。

### P0（DLNA MVP，单机 + PC 模拟 DMR 闭环）
- P0-1 协议栈 Spike：评估 GSY cast 模块能否剥离播放器内核仅用投屏 SPI；记录其依赖树、minSdk/AndroidX 影响；不可行则切 jUPnP 直写。
- P0-2 SSDP 发现：MulticastLock、多网卡枚举、设备描述解析、DMR 列表（名称/地址/服务/格式）。
- P0-3 WebView URL 捕获：注入 JS 读 `player_aaaa/MacPlayer.PlayUrl/DPlayer/hlsInstances`；`postMessage` 回传媒体信息；blob: 兜底与不支持类型标注。
- P0-4 局域网媒体代理：会话登记、令牌、回源白名单、m3u8/分片/密钥/相对 URI 重写、Range 透传、字幕 VTT 转换、会话回收。
- P0-5 AVTransport/RenderingControl 控制点：SetAVTransportURI/Play/Pause/Seek/Stop/GetTransportInfo/GetPositionInfo；音量/静音尽力而为。
- P0-6 状态同步与降级：进度/状态回读、换集处理、掉线/失败检测、回退本地播放。
- P0-7 无电视验收：gmediarender/upmpdcli + VLC/mpv DMR + 自写 Python 模拟端；抓包核对 §7.3。

### P1（增强与真机兼容）
- P1-1 真机电视/盒子兼容矩阵：多品牌 DMR 实测、编码兼容清单、控制项支持度记录。
- P1-2 设备确认/配对 PIN、会话过期策略、代理端口避让与自愈。
- P1-3 字幕多轨道、元数据（标题/封面）投递、播放队列与连播投递。
- P1-4 FCast 可选接入：mDNS 发现、Sender SDK 集成、FCast Receiver 对照测试。
- P1-5 内网穿透场景评估（frp 恢复后）：远端可达性、凭证与安全边界。

### P2（探索，不承诺）
- P2-1 转码/转封装（HEVC/AV1/音频轨兼容），评估功耗与性能。
- P2-2 WebRTC 自建接收端 / 镜像类投屏；MediaProjection 采集链路。
- P2-3 ContentDirectory（DMS）媒体库浏览投递；SMB/WebDAV 源接入。

---

## 12. 验收清单（P0 完成标准）

- [ ] 同一局域网 PC 模拟 DMR 能被 App 发现并列出。
- [ ] 选定设备后，m3u8/mp4 经手机代理成功起播，PC/接收端拉到真实分片。
- [ ] 抓包确认对外 URL 为 `手机IP:代理端口/会话/令牌`，无 `127.0.0.1/localhost` 暴露；无 Cookie/Referer/源站令牌外泄。
- [ ] m3u8 内分片、密钥、字幕、相对路径全部重写可达；Range 206 正常。
- [ ] Play/Pause/Seek/Stop 控制生效，`GetTransportInfo/GetPositionInfo` 回读一致。
- [ ] 换集、退出播放页、掉线、拉流失败均能回收会话并回退本地播放，不破坏本地观看。
- [ ] 未登记会话/任意目标请求被拒绝（非开放代理）。
- [ ] 组件许可证清晰并登记 NOTICE；未引入任何闭源/逆向 SDK 产物。
- [ ] 无电视环境下闭环可重复演示；真机兼容问题列入 P1 矩阵。

---

## 13. 参考链接

**协议与规范**
- UPnP AV / AVTransport 与 RenderingControl 服务说明（Cling Support 手册，含 DMR 模型）：http://4thline.org/projects/cling/support/manual/cling-support-manual.xhtml
- UPnP Device Architecture 1.0（Cling Core 手册）：http://4thline.org/projects/cling/core/manual/cling-core-manual.xhtml
- SSDP 多播地址 `239.255.255.250:1900`、M-SEARCH 与服务类型 `urn:schemas-upnp-org:device:MediaRenderer:1`：UPnP/SSDP 规范；实现以 jUPnP/Cling 源码为准。

**开源组件**
- Cling（4thline，EOL，LGPL/CDDL）：http://4thline.org/projects/cling/
- jUPnP（Maven Central，CDDL-1.0）：https://central.sonatype.com/artifact/org.jupnp/jupnp
- GSYVideoPlayer cast 模块（Apache-2.0，v14.1.0，jUPnP 3.0.3，Loopback 自测）：https://gitee.com/CarGuo/GSYVideoPlayer ；Jitpack 坐标 `com.github.CarGuo.GSYVideoPlayer:gsyvideoplayer-cast:v14.1.0`
- FCast（MIT，开放协议，mDNS，HLS/DASH/MP4，接收端）：https://gitlab.com/futo-org/fcast ；SDK 文档 https://docs.fcast.org/sdk/tutorials/android/ ；Jitpack `org.futo.gitlab.videostreaming.fcast-sdk-jitpack:sender-sdk-minimal:0.4.0`
- YAACC（GPL-3.0-only，仅参考不链接）：https://fossdroid.com/a/yaacc.html
- LeanCast（Apache-2.0，Android TV DLNA 接收器，Media3 1.3.1，minSdk 21，约 5 MB）：https://github.com/addozhang/leancast
- 配套调研：`tools/tvbox-dlna-receiver-research.md`（TV 盒子/DLNA 接收端对比与 LeanCast 自建路线）
- CastBay（GPL-3.0，AirPlay+DLNA 接收器，仅独立 APK/参考）：https://github.com/weenas/castbay
- go2tv（MIT，PC/CLI 对照工具）：https://pkg.go.dev/github.com/gocnpan/go2tv ；另见 https://github.com/alexballas/go2tv
- gmediarender / gmrender-resurrect（开源 UPnP 音频渲染器）：https://github.com/hzeller/gmrender-resurrect
- upmpdcli（开源 UPnP 音频渲染器）：https://www.lesbonscomptes.com/upmpdcli/

**Google Cast（仅作不采用依据）**
- Cast Android Sender 集成前提（依赖 Google Play Services / mediarouter）：https://developers.google.cn/cast/docs/android_sender
- Cast Android 清单与 minSdk 要求：https://developers.google.cn/cast/docs/android_sender/integrate?hl=zh-cn

**工程内文件**
- 播放页 WebView：`app/src/main/java/com/agentos/vmprobe/SiteView.java`
- 播放器前端：`tools/noads/dplayer.html`、`tools/noads/player.js`、`tools/noads/hnm3u8.js`
- 服务模板与端口：`app/src/main/java/com/agentos/vmprobe/Templates.java`
- 局域网门户/代理/证书/Range：`app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- 局域网 IP 与主界面：`app/src/main/java/com/agentos/vmprobe/MainActivity.java`
- 多机通道与令牌：`app/src/main/java/com/agentos/vmprobe/PeerManager.java`
- 自签证书生成：`dist/maccms10-linux/maccms10/tls-gen.sh`
- 清单权限：`app/src/main/AndroidManifest.xml`；明文/网络安全：`app/src/main/res/xml/network_security_config.xml`
- 构建约束：`app/build.gradle.kts`
- MiniDLNA/MeTube 既往评估：`README.md`（3.5.1 节）

---

## 14. 实现状态（3.5.118 LanPortal 共享文件夹一键投屏 + 接收端 1.0.3 图片投屏）

- 3.5.110：独立接收端 APK「AgentOS 投屏」已发布（`castreceiver-v1.0.0`，辅助仓 `smalleryuan/debian-app-cast-receiver`）。
- 3.5.111（本版）：主 App 新增 `DlnaSender.java`（纯 Java DMC：SSDP/device.xml/SCPD/SOAP AVTransport/RenderingControl，无 jUPnP/GSY/AndroidX）、`CastMediaProxy.java`（0.0.0.0:8170–8177 会话级 HLS/MP4 代理：SecureRandom 令牌、m3u8 全 URI 重写、EXT-X-KEY/MAP/字幕、SRT→VTT、Range/206、Cookie/Referer/UA 仅手机侧回源、禁止开放代理、超时回收）与 `SiteView.java` 投屏入口/捕获钩子/设备选择/控制面板/换集/失败回退/生命周期清理；`AndroidManifest.xml` 增加 `ACCESS_WIFI_STATE`、`CHANGE_WIFI_MULTICAST_STATE`。
- 验证：clean 构建 3.5.111 / 402（191,933,507 B，SHA-256 `b0cdf83accc9e4ff3893735c67791fc6b42ceec37d1de17754af32aa5dfd7134`，arm64-v8a）；AVD `agentos35` 同源码测试壳 + PC 源站（Cookie/Referer/UA 门禁）+ PC 模拟 DMR + 真实 `AgentOS 投屏` 1.0.0 接收端跑通 SSDP 发现（2 台）→ HLS/MP4 投递 → 代理重写与 Range 206 → 起始进度 Seek → Pause/Seek/音量/静音/Stop → 换集 → 源站 500 失败回退 → 退出清理；证据 `artifacts/3.5.111/`、`artifacts/cast111-test/`。
- 3.5.112（本版）：`tools/noads/dplayer.html` 暴露 `window.__agentosDp/__agentosHls/__agentosHlsUrl/__agentosMediaUrl/__agentosGetMedia()` 并同步同源 parent（修复 hls.js `attachMedia` 后 `blob:` 误当媒体 URL），已同步到 `dist/maccms10-linux/maccms10/static/player/dplayer.html` 与 `mycj-10.7.6.zip`；`SiteView` 捕获兜底读取暴露对象并填充进度/时长/暂停；`DlnaSender` 解析 `eventSubURL`，内嵌回调 HTTP 服务（8180–8183/系统分配、token 路径）+ 原生 Socket `SUBSCRIBE`/续订/`UNSUBSCRIBE` + `LastChange` 解析，3 次失败回退 1.5s 轮询；`SiteView` 起播/换集启动 GENA、清理时退订。
- 3.5.112 验证：clean 构建 3.5.112 / 403（191,941,359 B，SHA-256 `18e6c1c6a6a86784fca81d9c54f1932dad694bdf2a2bafc9ef1a96a91d38eeec`）；AVD `agentos35` 同源码测试壳 + PC mock DMR 验证 SUBSCRIBE/续订/NOTIFY（PLAYING、Pause、Seek 0:01:02、继续、Stop 退订）；真实 `AgentOS 投屏` 1.0.0 接收端验证 `TRANSITIONING→PLAYING→PAUSED_PLAYBACK→UNSUBSCRIBE`；真实 dplayer 页清空 `MacPlayer.PlayUrl` 后由 `page.__agentosMediaUrl` 兜底成功捕获并投屏；乐视 X500 `ZSSWOR59U8TCSKNF` 安装 `AgentOS 投屏` 1.0.0 作第二真实接收端，PC 控制点 LAN E2E PASS（发现 `192.168.0.186:49152`、SetAVTransportURI/Play、Seek 0:01:00→0:01:01、Pause/Resume/Stop、未知动作 500/401），未改原 `com.agentos.vmprobe`；证据 `artifacts/3.5.112/`、`artifacts/cast111-test/`；Gitee Release `v3.5.112`（ID `1517994`）已发并校验，清理 v3.5.111 旧分卷附件（说明/tag 保留，本地备份 `artifacts/apk-parts-3.5.111/`）。
- 3.5.113（本版）：新增 `DplayerSync.java` 以 APK 模板 `site/noads/dplayer.html` 为权威源自动/一键同步已装 maccms 站点（SHA-256 + `agentos-dplayer:3.5.113` 标记，备份/失败回滚/持久日志，服务详情 8091 卡片 + 启动/安装钩子），`dplayer.html` 同步 dist 与模板 zip（52,357 B，SHA-256 `36db20bf...`）；`SiteView` 记住上次 DMR 并置顶/默认选中、IP 变更与离线提示、重新搜索/切换设备保进度、GENA 方言宽容与异常回落 1.5s 轮询提示；`CastMediaProxy` 支持 FLV/MKV 直链并修复客户端提前关闭 Range 连接被误判失败。
- 3.5.113 验证：clean 构建 3.5.113 / 404（191,957,747 B，SHA-256 `5a849429a625fe4be8eb99fe13921444e2c69a884d5a9340cd659377925eedd4`）；模拟器 `DplayerSync` 自测 14/14 PASS；PC mock DMR + 真实 `AgentOS 投屏` 1.0.0 接收端验证上次设备置顶/离线/换设备、GENA weird/no-eventSub/reject 回落、MP4 与 FLV 接收端起播成功；MKV 经代理 206 透传但接收端 Media3 Matroska 解析失败（`No valid varint length mask found`），列后续候选；证据 `artifacts/cast113-test/`；Gitee Release `v3.5.113`（ID `1527981`）匿名分卷校验通过并清理 v3.5.112 旧分卷附件；新增 `tools/night-regression-3.5.113.md` / `.ps1` 夜间清单与脚本，五号机 `2020ba9a` 离线待补。
- 3.5.114（本版）：主 App 新增 `CastService.java` 前台服务（`agentos-cast` 渠道、通知「正在投屏到 <设备>」+「停止投屏」、`PARTIAL_WAKE_LOCK`/`WIFI_MODE_FULL`），Home/后台/息屏继续投屏，返回重连恢复进度，通知/面板/接收端停止与退出播放页均清理并回退本地播放，换集原地更新会话；面板新增「诊断」入口（可复制）；Manifest 增加 `POST_NOTIFICATIONS`/`CHANGE_WIFI_STATE`/`.CastService`，Android 13+ 请求通知权限。`CastMediaProxy` 移除上游 `Connection: close` 并容忍单资源 `ProtocolException`，修复标准 MKV 经代理截断问题；旧 `cast-test.mkv` 为非规范 EBML 源文件，Media3 保持 1.3.1。辅助仓 cast-receiver 发布 1.0.1（音频投屏 + 封面、TV UI 发送端 IP/状态与「停止投屏」，Release ID `1528459`、tag `castreceiver-v1.0.1`、commit `0b7720d`）。
- 3.5.114 验证：clean 构建 3.5.114 / 405（`191,957,811 B`，SHA-256 `6e9937ff9af6bd8e11337ce8b4acf4a530d5ffb5bc0189c8263a5946aefc6944`）；AVD `emulator-5554` + PC mock DMR + 真实 `AgentOS 投屏` 1.0.1 验证 foregroundId=1002 通知、Home 12s/息屏 25s 存活（WakeLock+WifiLock）、返回重连 `00:40/01:20`、暂停/继续/Seek、通知停止（远端 Stop + 8170 端口关闭 + 通知消失）、面板停止、接收端 TV 停止（`kind=interrupted`）、退出 `✕`（`kind=navigation` + 端口关闭）、换集 MP4→标准 MKV（新会话 `kind=mkv` 重订阅 PLAYING）、诊断复制；MP4 经代理接收端 `PLAYING dur=80000`，标准 MKV 修复后 `PLAYING dur=12000` 自然 `STOPPED` 无 error；代理全量/Range 逐字节一致；证据 `artifacts/cast114-test/`、`artifacts/cast114-receiver/`；Gitee Release `v3.5.114`（ID `1528768`）匿名分卷校验 `all_ok True`，清理 v3.5.113 旧 13 个 APK 附件；新增 `tools/night-regression-3.5.114.md` / `.ps1`，五号机 `2020ba9a` 离线待补。
- 3.5.115（本版）：主 App 新增 `DashMpdRewriter.java`（BaseURL 栈、SegmentTemplate@media/initialization、SegmentList/SegmentURL、sourceURL、href/xlink:href、相对/绝对/查询串、XML 实体、拒绝 `..` 与非法值），`CastMediaProxy` 增加 DASH 识别与 `kind=dash`（MPD 重写到会话代理，8 MB 上限、gunzip、去 BOM、`application/dash+xml; charset=utf-8`、no-store、mpd ok 日志；`/r/` `/t/` `/b/` 带会话令牌、Range/206 透传、拒绝 `..`/跨 origin/匿名代理），`SiteView` 放开 `.mpd` 并提示「需 AgentOS 投屏 1.0.2+，通用电视对 DASH 支持不一」。辅助仓 cast-receiver 1.0.2：Media3 DashMediaSource、MimeInference `.mpd`→DASH、中文音轨/字幕优先与未标注字幕轨兜底、轨道/cue 日志、字幕字号修复（`setApplyEmbeddedFontSizes(false)` + 固定 22sp）；commit `39cfcf9`、tag `castreceiver-v1.0.2`（强推更新）、APK `5,536,390 B` SHA-256 `ce1bf3f8...`，Release 4 附件匿名逐项校验一致。
- 3.5.115 验证：clean 构建 3.5.115 / 406（`191,974,191 B`，SHA-256 `00ab9d512d06fb2fdefa1844410c40ea8aeb3e1733779b79208583e0c450ef12`）；AVD `emulator-5554` + 最终 clean APK + 真实接收端 1.0.2 经主 App 代理播放 `manifest.mpd` 11s：`mpd ok bytes=4536 refs=10 templates=2 bases=0`、`DashMediaSource`、中文音轨 id=1、中文字幕 id=3、`active cues=2`、22sp 字幕清晰、`PLAYING dur=11000`→`STOPPED` 无错误；BaseURL/SegmentList 经代理 `mpd ok bytes=2927 refs=12 templates=0 bases=1`，mock DMR 7 按钮与暂停/继续/Seek/Stop 通过；HLS 真实源 / MP4 / FLV / MKV 回归均 `PLAYING` 无错误；直连 `python -m http.server` 静态源间歇 `Invalid NAL length` 属直连静态源限制，代理 Range/206 链路稳定；Gitee Release `v3.5.115` 匿名分卷校验 `all_ok True`，清理 v3.5.114 旧 13 个 APK 附件；新增 `tools/night-regression-3.5.115.md` / `.ps1`，五号机 `2020ba9a` 离线待补。
- 3.5.116（本版）：页面 `tools/noads/dplayer.html` 升 `agentos-dplayer:3.5.116`（54,303 B，SHA-256 `65f778e2a11a3a1ac567e3c83dd71bd5a02f59e44f3fbd71ab9e0a3002a00d0c`），暴露 `window.__agentosGoNext` / `window.__agentosNextState`，`macGoNext(auto)` 支持 `auto` 参数并细分 `next_fail`（busy/nonext/notdirect/具体错误），成功 `play_ok {autoNext,nid}`；同步 dist、`mycj-10.7.6.zip` 与 APK assets，`DplayerSync` 动态比对版本/哈希，AVD `DplayerSyncTest` 14/14 PASS。主 App `DlnaSender` 增加 `TransportStatus.ended` / `nearEnd(pos,dur)`，`CastService` 仅在前一状态 `PLAYING` 且新状态 `STOPPED`/`NO_MEDIA_PRESENT` 结束时判定自然播完（远端 `ended` 或缓存 pos/dur 兜底，排除手动停止/失败回退/换集）；`cast_prefs.autoNext` 默认开启，投屏面板新增「播完自动连播下一集」勾选项与「下一集」按钮；自然播完且开关开时停旧代理、通知页面调用 iframe `__agentosGoNext()`，`play_ok` 后沿用 `checkMediaChanged` 新建代理会话投递下一集并显示「自动连播下一集」；最后一集/无下一集/`next_fail`/页面无接口 `nofn`/7s 超时查询 `__agentosNextState` 兜底均中文提示并 `auto_next_end` 停止投屏回退本地；开关关闭走 `completed` 停止回退本地；手动停止、远端提前停止不触发自动连播。
- 3.5.116 验证：clean 构建 3.5.116 / 407（`191,974,607 B`，SHA-256 `cfc139b54b82bbe12427197cb79d7ee794a15134ed5155bf66b9bf1cab0c455d`）；AVD `emulator-5554` + 测试壳 + 真实 `AgentOS 投屏` 1.0.2：3 集各 3s MP4 与 HLS 全链路 ep1→ep2→ep3 自动连播、最后一集 `next_fail nonext` 停止并回退本地；开关持久化 true/false 与关闭自然播完 `completed`、手动停止 `manual`、远端提前停止 `interrupted` 保留进度、`mode=hang` 7s 超时兜底、DASH/MKV 无接口 `nofn` 均验证；MP4/HLS/DASH/FLV/MKV 回归通过；Gitee Release `v3.5.116`（ID `1529663`）匿名分卷校验 `all_ok True`，清理 v3.5.115 旧 13 个 APK 附件；新增 `tools/night-regression-3.5.116.md` / `.ps1`，五号机 `2020ba9a` 离线待补。
- 3.5.117（本版）：`CastService` 通知栏升级为动态「暂停/继续」（按 `PLAYING`/`PAUSED_PLAYBACK` 切换文案与图标）、「下一集」（仅 `canNextAction()` 时显示，经 `Listener.onNextRequested()` 走 `SiteView` 手动下一集 `__agentosGoNext()`，页面 `__agentosNextState()` 可用性同步 `setPageNextAvailable()`，最后一集/过渡中隐藏；面板「下一集」按钮同步 gating）、「停止投屏」；点击通知正文回 `SiteView`（`SINGLE_TOP|CLEAR_TOP`）；状态/进度/下一集可见性变化即时刷新；结束/低电/退出统一 `stopForegroundAndCancel()` + 释放 WakeLock/WifiLock。Android 14+ FGS 合规：Manifest 增加 `FOREGROUND_SERVICE_MEDIA_PLAYBACK` 与 `CastService android:foregroundServiceType="mediaPlayback"`，API 29+ `startForeground(..., FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)`。低电联动：`PowerGuard.castBlockedByPower()`（保护中或当前低电且未充电则拦截；充电或恢复到阈值后允许用户手动重投但不自动恢复投屏）；`CastService` 监听 `ACTION_BATTERY_CHANGED` 并在轮询/GENA 兜底，低电期间投屏立即 `stopForLowBattery()` → `endSession("low_battery", "低电量已停止投屏，已回到本地播放")`，停会话/关代理/移除通知/释放锁并回退本地；`MainActivity.triggerLowBattery()` 在 `PowerGuard.markActive()` 后、停其它服务前显式调用 `CastService.stopForLowBattery()`；`startCast()`/`handleStart()` 与 `SiteView.startCasting()` 双重拦截低电新建投屏并明确提示；`handleCastEnded` 的 `low_battery` 分支按进度恢复本地并弹「低电量已停止投屏」对话框。
- 3.5.117 验证：clean 构建 3.5.117 / 408（`191,991,067 B`，SHA-256 `b692c3d597ae2fdda1e4431ac69e301d91b2835b546f263e6ff7e542f86476f4`）；AVD `emulator-5554` + 测试壳（3.5.117-emu）+ 真实 `AgentOS 投屏` 1.0.2：通知栏暂停→`PAUSED_PLAYBACK` 动作变「继续」→继续恢复 `PLAYING`、通知栏下一集 `source=notification` → `switchMedia`（最后一集动作自动隐藏）、通知栏停止（通知消失/8170 无监听/WakeLock REL/WifiLock 移除/本地恢复）、点击通知回 `SiteView`、进度文本随轮询刷新；FGS `isForeground=true foregroundId=1002 types=0x00000002`（mediaPlayback）；补验面板手动下一集 ep1→ep2→ep3（最后一集按钮禁用、通知恢复动作）；长片投屏中模拟低电（`dumpsys battery unplug` + `set level 8` + `set status 3`）立即停止投屏、释放资源、弹「低电量已停止投屏」并按 35s 恢复本地，随后低电期间点投屏被拦截并弹「低电保护中」，恢复到 50% 后 3s 无自动恢复投屏、手动重投成功；回归 MP4 自动连播最后一集、开关关闭 `completed`、手动停止 `manual`、远端提前停止 `interrupted` 与 `DplayerSyncTest` 14/14；Gitee Release `v3.5.117`（ID `1530346`）匿名分卷校验 `all_ok True`，按配额清理 v3.5.116 旧 13 个 APK 附件；新增 `tools/night-regression-3.5.117.md` / `.ps1`，五号机 `2020ba9a` 离线待补。
- 3.5.118（本版）：`LanCastBridge`（SSDP 发现 3s/15s 缓存/`refresh=1`，UDN 缓存绑定，32 位随机 token + `lanportal://cast` 来源）；`LanPortal.Host` 增 `castDevices/castStart/castStatusJson/castStop`，`MainActivity` 实现；Basic 接口 `GET /api/cast/devices`、`POST /api/cast/start`、`GET /api/cast/status`、`POST /api/cast/stop`；免 Basic 只读 `/castmedia/<token>/<filename>`（仅局域网/仅当前文件/HEAD/Range/206/停止即 404）；`CastService.startCastDirect` 直连 URL 模式（跳过 `CastMediaProxy`，沿用 `DlnaSender`/GENA/轮询/通知/低电，禁用 maccms 自动连播与通知「下一集」，诊断 3.5.118）；视频/音频/图片预览页「📺 投屏到电视」卡片（设备列表 + `localStorage` 记忆 + `currentTime` 起始进度 + 本地暂停 + 1.5s 状态轮询 + 停止恢复 + 中文错误提示 + 图片 1.0.3+ 提示）；`DlnaSender` 按 MIME 分 image/audio/video DIDL。辅助仓 `cast-receiver` 1.0.3：`CastSession.isImage`，`DidlParser.isImage`（`imageItem`/`photo`/`protocolInfo`/扩展名），`PlayerActivity` 黑底全屏 `ImageView`（FIT_CENTER、后台下载 8s/12s 超时、48MB 上限、按屏幕 2 次幂采样解码），失败 Toast「图片加载失败」→ `STOPPED` 延迟结束；`GetProtocolInfo` 增 webp/gif/bmp；tag `castreceiver-v1.0.3` / Release `1530766`。
- 3.5.118 验证：clean 构建 3.5.118 / 409（`191,991,063 B`，SHA-256 `d574a59163fe8fafb681e9ff0b397905931d9882f9a6747376b27f41914cdcb8`）；AVD `emulator-5554` 测试壳 `3.5.118-emu` + 真实接收端 1.0.3：发现 3 设备；视频（MP4 80s）投递真实接收端 `PLAYING` 并停止后 token 404；音频 `startMs=2000` Seek 且 4s 自然播完走 `completed` 不自动连播，20s 音频 `startMs=5000` 状态 `posMs≈7000`；JPEG/PNG/WebP/BMP/GIF 均解码 `PLAYING` 并截图确认黑底全屏居中（`artifacts/cast118-test/01~05-image-*.png`）；`bad.jpg` → `image load failed: 不是有效的图片文件` → `STOPPED` 并以 `interrupted` 结束；SOAP GetTransportInfo/GetPositionInfo/GetProtocolInfo 与 dumpsys media_session 正常；token 无/错/换文件 404、穿越 403、HEAD 200、Range 206 100B；`start` 穿越 400、`notes.txt` 415、重复 start 409；`SiteView` maccms 投屏占用时 `/api/cast/start` 与 `/api/cast/stop` 均 409 且原会话不受影响；直连低电立即停止并阻断新建；无头 Edge 412x915 实测视频预览页（设备选择/起始进度 3s/本地暂停/正在投屏到 AVD/停止）与图片页（记住上次设备/1.0.3+ 提示/投 `photo.jpg`/停止）通过（`07-ui-video-casting.png`、`08-ui-image-casting.png`、`ui-e2e.json`、`ui-image-e2e.json`）；Gitee Release `v3.5.118`（ID `1530797`）12 卷 + manifest 匿名逐卷校验 `all_ok True`，按配额清理 v3.5.117 旧 13 个 APK 附件（保留源码归档与本地备份）。
- 剩余项：五号机 `2020ba9a` 当前离线，3.5.111~3.5.118 真机回归（3.5.115 DASH/接收端 1.0.2 字幕、3.5.116 自动连播/开关/最后一集/超时/手动与远端停止、3.5.117 通知栏暂停/继续/下一集/停止/点击回播放页/低电保护真机流程与 `MainActivity.triggerLowBattery`、通知权限允许/拒绝、3.5.118 LanPortal 真机 `MainActivity` Host 路径、手机共享文件夹浏览器预览页/局域网电脑浏览器投屏 UI、真实电视/盒子图片投屏与后台 BAL 行为、LanPortal 直连低电/息屏、接收端 1.0.3 图片格式与错误图）待上线后按夜间清单补做；通用电视兼容、DASH 更多封装/DRM 兼容、真实 maccms 站点下一集可用性、GIF 动图与超大图内存优化待后续。
- 3.5.119（本版）：`CastService` `Snapshot` 增 `volume/volumeKnown/canSeek/canPause/canVolume`，实例新增音量与 2.5s Seek 进度保护窗（`posGuardUntil/posGuardMs`，Seek 成功后的目标值在轮询/GENA 更新期间保持，避免接收端异步生效回跳）、`ControlOutcome` 与 `controlForBridge(action,hasPos,posArg,volumeSet,volumeDelta,muteTarget)`（主线程校验仅 `active && device!=null && directMode && lanportal://cast`；异步 `DlnaSender.pause/play/seek/getVolume/setVolume/setMute`；图片拒绝 pause/resume/seek；无 `rcControlUrl` 拒绝音量/静音；15s 超时中文错误；成功后同步 state/posMs/volume/volumeKnown/muted/lastError、通知与状态监听）；`LanCastBridge.statusJson` 增补 `deviceName/paused/playing/positionMs/durationMs/canSeek/canPause/canVolume/volume/volumeKnown/muted/mime/image`；修正启动宽限仅用于新 Service 尚未处理 start Intent（无标题）的 20s 窗口，已结束会话立刻 `owned=false/tokenValid=false`；新增 `control(...)` 与 `ControlResult`（无会话/非直连/非 LanPortal 409，DLNA 失败 502）；`LanPortal` 新增同源 Basic 鉴权 `POST /api/cast/control`（表单/query：`action=pause|resume|toggle|seek|volume|mute`，`seek` 读 `posMs/positionMs` 0~24h，`volume` 读 `volume/value` 0~100 或 `delta/step` -100~100，`mute` 读 `muted/mute` 1/0/true/false/on/off 或翻转，未知动作 400，成功返回 `{ok,action,message,status}`）；`castUiHtml` 重写为 3.5.119 完整遥控面板：进度条 `input` 节流/`change` 立即提交、当前/总时长、暂停/继续、停止、音量−/静音/音量+（按 `canVolume/volumeKnown` 显隐与显示百分比）、切换设备下拉保留当前进度、1.5s 轮询、刷新按 status `owned` 自动恢复面板、投屏中本地视频暂停并拦截本地 `play()` 事件并中文提示、停止后提示并恢复本地预览、失败中文提示；图片会话仅状态/停止/切换设备；`fillSwitch()` 缓存优先填充避免首次打开为空；`MainActivity` 匿名 Host 增加 `castControl`。辅助仓 `cast-receiver` 1.0.4：`PlayerActivity` 新增 `LoadedImage` 与 `imageFitCrop`，下载后按 GIF87a/89a 魔数识别，API 28+ `ImageDecoder.decodeDrawable`（2 次幂目标尺寸缩小、`AnimatedImageDrawable.REPEAT_INFINITE`、intrinsic 校验）失败回退静态 `BitmapFactory`，API <28 静态首帧；OK/中心键在 FIT_CENTER/CENTER_CROP 间切换并显示中文 OSD，换图重置 FIT_CENTER，图片模式隐藏 bottomBar、MENU/INFO/UP 仅提示、播放/暂停与方向键吞掉、BACK 两段退出，UA `AgentOSCastReceiver/1.0.4`；`app/build.gradle.kts` 5 / 1.0.4。
- 3.5.119 验证：clean 构建 3.5.119 / 410（`192,007,451 B`，SHA-256 `05b3e89c10ea4b7f982f954d9a2be90a5f691c2065babc912f47aea09d47da90`），12 卷 + `apk-manifest.json` 本机重组一致；AVD `emulator-5554` Android 15 + 测试壳 `3.5.119-emu` + 真实接收端 1.0.4 + PC Mock DMR + 无头 Edge 412x915：视频投屏后暂停（`PAUSED_PLAYBACK`）/继续（`PLAYING`）、暂停态拖动 Seek 30000 保持、音量 30→35、静音/取消静音（`muted=true/false`）、停止隐藏面板并恢复本地且 token 失效、投屏中本地 `play()` 被拦截；API `start(startMs=30000)` 后整页刷新自动恢复面板（00:33/01:20、滑条 33000、3 项设备、本地暂停），切换 `PC-Mock-DMR` 后提示「从 00:33 继续播放」并显示其面板；图片页 `photo.jpg` 仅状态/停止/切换设备（3 项设备首次即有）、刷新恢复、停止清会话；API hand test toggle/seek/volume/mute/resume/pause、未知动作 400、图片 pause/seek 409，音频 `demo-audio20.wav startMs=5000` pause 后 seek 12000 保持、resume 13000；maccms 投屏期间 status `active=true,owned=false,direct=false,can*=false`、无 Basic 401、Basic control/stop 409 且原会话保持 PLAYING，直连 token HEAD 200（1,266,214 B）/Range 206 100B/错 token 404/换文件 404/穿越 403/notes.txt 415、停止后 inactive；接收端 1.0.4 `animated.gif`（8 帧 23,354 B）`image decoded animated=true` 两帧截图哈希不同，DPAD_CENTER `CENTER_CROP`+OSD→`FIT_CENTER`，JPEG/PNG/WebP/BMP/GIF 六格式 `PLAYING`，`bad.jpg` 失败后 `active=false/owned=false/tokenValid=false` 并清空；证据 `artifacts/cast119-test/`。
- 剩余项（3.5.119 更新）：五号机 `2020ba9a` 本版仍离线，3.5.111~3.5.119 真机回归（含 `MainActivity` 真机 Host/低电、通知权限、LanPortal 真机浏览器与电视遥控面板、真实电视/盒子 RenderingControl 音量兼容性、图片页与接收端 1.0.4 真实电视/GIF 动画/BAL）待夜间补测；音量控制以状态/停止/暂停/Seek 为主验收，通用电视不支持 RenderingControl 时以中文提示为准；Android 8 及以下 GIF 静态首帧兜底未低版本真机复测。

- 3.5.120（本版）：LanPortal 共享文件夹预览页播放列表投屏连播。`/api/cast/status` 在自有直连投屏结束后保留 30s `lastEnd{reason,at,title,path}`（`completed/stopped/interrupted/low_battery/failed`，下次 start 清空），并返回当前 `path/playlistIndex/currentKind/udn`；`/api/cast/start` 支持 `playlistIndex`。预览页在远端自然 `completed` 且勾选「播完自动播放下一项」时，复用同目录播放列表和 `#playMode`（顺序到末尾停止、列表循环回开头、单曲循环重投当前项、随机选非当前项）自动跳转到下一项预览并同设备自动投屏，更新高亮/本地源且本地保持暂停；`handledEndAt/autoNextBusy` 防重复，`castAuto/castUdn` 支持自动投屏页刷新恢复；手动停止/低电/中断/失败/自动连播关闭/最后一集不误触发，显示「投屏播放结束/已停止投屏/低电量已停止投屏/投屏中断/投屏失败」等中文提示。修复：状态轮询先清 active 导致 `lastEnd` 偶发丢失；AVD 后台 SSDP 瞬时失败时 `discover()` 0 台保留未过期缓存。
- 3.5.120 验证：AVD 测试壳 3.5.120-emu/10 + 真实接收端 1.0.4 + Mock DMR + 无头 Edge（412x915）`artifacts/cast120-test/_ui_playlist_test.mjs` ALL_PASS；共享目录 `plt/ep1~ep3.mp4` 6s 媒体验证顺序 ep1→ep2→ep3（末集停止、面板隐藏+「投屏播放结束」）、列表循环 ep3→ep1、单曲循环 ep2 重投、随机两次不重复、自动连播关闭即止、手动停止/接收端强杀/`bad.jpg` 失败/低电不触发、刷新恢复后继续自动到 ep2，3.5.119 面板暂停/继续/Seek 30000/音量 33→38/静音/刷新/切 PC-Mock-DMR 保 `playlistIndex`/停止回归通过；证据 `ui-playlist-e2e.json/.log`、`01-seq-ep2-autonext.png`、`02-list-loop-ep1.png`、`03-refresh-restore.png`、`04-control-panel-regression.png`。注意：页面关闭或浏览器后台彻底冻结页面定时器时不会自动连播（需保持预览页打开可轮询；后台冻结后在 30s 保留期内回前台可恢复判断）；AVD 后台 SSDP 受 Android 15 限制，真机需复核；音量兼容性差异沿用 3.5.119 说明，真机 3.5.111~3.5.120 回归待五号机晚上上线补测。
