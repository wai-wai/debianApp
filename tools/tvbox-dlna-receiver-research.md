# 电视盒子 / Android TV 的 DLNA 投屏接收端调研

> 调研时间：2026-12-25  
> 范围：电视盒子、Android TV、国产安卓大屏上的 **DLNA/UPnP MediaRenderer（DMR）接收端** 实现方式；回答两个问题：  
> 1. GitHub 上主流的 TV 盒子 / 投屏 App 是怎么做 DLNA 接收的？  
> 2. 我们应该直接使用开源代码、二次构建，还是自己从零实现？

---

## 1. 结论摘要

| 问题 | 结论 |
|---|---|
| 主流实现方式 | **SSDP 发现/通告 + 内嵌 HTTP/SOAP 服务（device.xml、SCPD、AVTransport/RenderingControl/ConnectionManager）+ GENA 事件 + Media3/ExoPlayer（或 VLC）播放**。协议部分通常自写或用 UPnP 栈，播放部分统一交给系统硬解播放器。 |
| 是否应该从零自研 | **不建议从零写 SSDP/SOAP/GENA 协议层**。协议本身不复杂，但不同发送端（B站、爱奇艺、腾讯、优酷、斗鱼、虎牙、夸克、115、Windows、BubbleUPnP）的非标准 SOAP/DIDL 和时序兼容坑很多，已有开源实现踩过。 |
| 首选开源基线 | **`addozhang/leancast`（Apache-2.0）**。纯 Kotlin、无原生库、约 5 MB、Media3/ExoPlayer、`minSdk 21`，协议核心独立为 `domain/` 且有 90 个 JVM 单测和真机 E2E 脚本，最适合“拿开源协议核心 + 自己写产品层/UI/控制”。 |
| 需要 AirPlay 时 | 直接用 **`weenas/castbay`（GPL-3.0）** 或参考其架构：UxPlay + OpenSSL JNI 做 AirPlay，DLNA 部分用 Media3；功能最完整、带 PIN/密码准入控制。但 GPL-3.0 强 Copyleft，不能把源码拷贝进闭源/非 GPL 项目。 |
| 国产 TVBox 播放器参考 | `ming-tv`（Gitee，Java）：ExoPlayer/IJK + `DlnaService`（SSDP 1900 + HTTP 9754），适合需要把 DMR 嵌入 TVBox 风格播放器的场景；`VLCDLNA` 用 libVLC，适合需要 VLC 全格式解码的场景。 |
| 与发送端的关系 | GSYVideoPlayer 的 `gsyvideoplayer-cast`/jUPnP 是**发送端（DMC 控制点）**，不是 TV 盒子接收端。接收端需要“设备侧”的 SSDP 应答、HTTP/SOAP 服务、GENA 事件，不能用 GSY cast 直接替代。 |
| 推荐落地路径 | **第一步**：先在测试电视/盒子上直接装 LeanCast APK 验证 DLNA 投屏；**第二步**：基于 LeanCast 的 Apache-2.0 协议核心构建我们自己的 TV 盒子接收端 APK（自写 UI/设置/品牌/准入控制/日志），播放仍用 Media3；**第三步**：确有 iPhone/AirPlay 需求时，再评估直接采用 CastBay（GPL）或独立引入 UxPlay，不要自研 AirPlay。 |

---

## 2. 主流 TV 盒子 App 的 DLNA 接收架构

一个能被手机 App 的 `[TV]` 按钮发现并投屏的 TV 盒子 App，通常由 5 层组成：

```
手机视频 App（DMC 控制点）
        │ ① SSDP M-SEARCH（239.255.255.250:1900）
        ▼
TV 盒子 App：SSDP Agent（MulticastLock，回应/周期 NOTIFY alive/byebye）
        │ ② 手机 HTTP GET /desc.xml → 读取 deviceType / friendlyName / serviceList
        │ ③ 手机 HTTP POST /ctl/AVTransport（SOAPAction + SOAP XML）
        ▼
TV 盒子 App：ControlServer（device.xml / SCPD / SOAP 路由 / GENA 订阅）
        │ ④ 分发 SetAVTransportURI / Play / Pause / Stop / Seek 等动作
        ▼
TV 盒子 App：PlayerEngine（Media3/ExoPlayer 或 libVLC，硬件解码）
        │ ⑤ 电视直接向媒体 URL 拉流（HLS/MP4/MKV/FLV，带 Range）
        ▼
TV 盒子 App：前台 Service + MediaSession + TV UI（遥控器 OSD）
```

### 2.1 协议侧（必须实现的最小集）

- **SSDP（UDP 1900 多播）**
  - 监听 `239.255.255.250:1900` 的 `M-SEARCH`，匹配 `ST: urn:schemas-upnp-org:device:MediaRenderer:1`、`ssdp:all` 等；
  - 返回 `200 OK`，带 `LOCATION: http://<盒子IP>:<端口>/desc.xml`、`USN`、`CACHE-CONTROL: max-age=1800`、`SERVER: ... UPnP/1.0 DLNADOC/1.50`；
  - 启动时发 `NOTIFY ssdp:alive`，退出时发 `ssdp:byebye`，并周期重发 alive；
  - Android 需持有 `WifiManager.MulticastLock`（`CHANGE_WIFI_MULTICAST_STATE`/`ACCESS_WIFI_STATE`），否则部分机型收不到组播。
- **设备描述**：`/device.xml`（`<deviceType>urn:schemas-upnp-org:device:MediaRenderer:1</deviceType>`、`friendlyName`、稳定不变的 `UDN`、`serviceList`）；各服务的 `/service/*.xml`（SCPD）也要返回，否则部分控制点会拒绝。
- **SOAP 控制**：`/ctl/AVTransport` 等路径处理 `SetAVTransportURI`、`Play`、`Pause`、`Stop`、`Seek`、`GetTransportInfo`、`GetPositionInfo`、`GetMediaInfo`、`GetDeviceCapabilities`；`RenderingControl` 处理音量/静音；`ConnectionManager` 通常只读一次。注意 `SOAPAction` 响应头与各服务自己的命名空间。
- **DIDL-Lite 元数据**：`CurrentURIMetaData` 是二次转义的 XML 字符串，标题/媒体类型解析要容忍缺字段、带命名空间前缀（`didl:item`、`dc:title` 等）；标题需要二次 HTML 实体反转义。
- **GENA 事件**：`SUBSCRIBE`/`UNSUBSCRIBE` + `NOTIFY` 推送 `LastChange`；不少手机 App 依赖事件或轮询 `GetPositionInfo` 更新进度/暂停状态。

### 2.2 播放侧（差异点）

- **Media3/ExoPlayer**：LeanCast、CastBay、ming-tv、Screenatic 等的主流选择；支持 HLS/MP4/MKV、HTTP↔HTTPS 跳转，硬件 `MediaCodec` 解码、4K/HEVC 能力取决于盒子；对 FLV 多为“尽力支持”，对 DASH 需另加扩展。
- **libVLC**：VLCDLNA 走 libVLC，格式覆盖更广（RTSP/HTTP/HLS/RTMP），但包体和 ABI 复杂度更高，适合老盒子兼容场景。
- **接收端不做转码/破解**：只播放发送端给的直链（或发送端在手机侧起的本地代理 URL）；加密商业视频/DRM 不处理。
- **HTTP Range/206**：如果接收端自己同时充当媒体服务器（把本地文件/代理地址给手机浏览），需要返回 `206 Partial Content` 和 DLNA 头（`transferMode.dlna.org: Streaming` 等）；纯 DMR 拉手机给的 URL 时不是必选项。

### 2.3 系统壳层（Android TV 特性）

- 前台 `Service` 承载 SSDP + HTTP 服务 + 播放器；Android 14+ 播放类服务要声明 `android:foregroundServiceType="mediaPlayback"`、`FOREGROUND_SERVICE_MEDIA_PLAYBACK`，并挂 `MediaSession`；
- `leanback` 桌面入口：`Intent.ACTION_MAIN + CATEGORY_LEANBACK_LAUNCHER`，声明 `android.software.leanback` 与不可触屏；支持遥控器方向键/OK/返回的 OSD；
- 开机自启（`RECEIVE_BOOT_COMPLETED`）在电视/盒子生态很常用；界面和投屏名称可改名；
- 投屏中允许息屏/切后台，不能因为返回桌面就停止播放。

---

## 3. GitHub / 开源项目对比

| 项目 | 形态 / 语言 | 许可证 | 协议 | 播放/解码 | 体积/资源 | 优点 | 局限 / 风险 | 适合我们怎么用 |
|---|---|---|---|---|---|---|---|---|
| **addozhang/leancast** | Android TV DLNA 接收端；纯 Kotlin，无原生库；`domain` 纯 JVM + `app` 壳 | **Apache-2.0** | 完整 `MediaRenderer:1`：SSDP、AVTransport/RenderingControl/ConnectionManager、GENA 事件 | Media3/ExoPlayer 1.3.1 + MediaCodec 硬解；HLS/MP4/MKV/HTTP-FLV 尽力；`minSdk 21`，targetSdk 28 | APK 约 5 MB；空闲 PSS 63–72 MB；播放 1080p 约 74 MB | 极轻量；协议核心独立、90 个 JVM 单测、`tools/e2e_control_point.py` 可脚本化 E2E；社区实测：Fire TV、索尼、雷鸟、E900V22C 等；中英文/遥控器 OSD | 不做 AirPlay/Miracast/Google Cast；无 PIN/密码准入；社区真机矩阵仍小；targetSdk 28 为 sideload 取向 | **首选基线**：直接装 APK 验证；或复用 `domain/` 协议核心，自写产品层/UI |
| **weenas/castbay（映湾投屏）** | Android TV/盒子/车机接收端；Kotlin + Compose + C JNI；UxPlay/libplist/ALAC/OpenSSL | **GPL-3.0** | AirPlay 镜像/音乐/视频 + DLNA DMR（SSDP/AVTransport/RenderingControl/GENA）；含 miconnect 音乐接收 | Media3/ExoPlayer（DLNA 视频/音乐、AirPlay HLS）；Android MediaCodec | 功能多、NDK/OpenSSL 编译链复杂；装包/内存明显大于 LeanCast | 功能最全；DLNA + AirPlay 一套；PIN/密码/允许-拒绝设备；中英繁体；`tools/sim` 模拟发送端可无手机调试；v1.14 活跃 | GPL-3.0 强 Copyleft：修改/分发要开源；不能拷进非 GPL 项目；编译需 NDK 27、OpenSSL 子模块、CMake；包体/复杂度高 | 需要 AirPlay 或“装完就能用的完整接收器”时直接推荐 APK；只作架构参考也可（注意 GPL） |
| **mikeaifetel/screenatic** | Android TV/Google TV 接收端；UxPlay + DLNA | **GPL-3.0** | AirPlay + DLNA MediaRenderer | 硬件 H.264 解码 | 中等 | Android TV 7.1+，armv7/arm64；界面面向 TV；有 GitHub release | 较新、闭测阶段；已知 DLNA 期间偶发连接重置（播放器下次轮询恢复）；4K/H.265 镜像不支持 | 备选；可观察其 DLNA 与 UxPlay 整合方式 |
| **lovecodefree/ming-tv**（Gitee） | Android TV/投影/平板播放器；Java；TVBox 生态 | 见仓库 | DLNA DMR：`DlnaService`，SSDP 1900 + HTTP 9754 | ExoPlayer (Media3 1.4.1) / IJK 双内核；m3u8、直播、网盘、字幕、请求头透传 | 体积中上 | 国产 TVBox 风格完整播放器 + DMR；Java 实现可读；Android 5+，arm64/armv7/x86_64 | 非 GitHub 主仓；投屏只覆盖视频；TVBox 源生态合规注意 | 参考 Java 版 DMR 如何与播放器/爬虫/本地代理集成；若我们要做“TVBox 式播放器 + 投屏”可借鉴 |
| **zxc72/vlcdlna**（Gitee） | Android TV DMR；Java | Apache-2.0 | AVTransport/RenderingControl；SSDP；UDN 持久化；每 800ms 上报进度 | libVLC；RTSP/HTTP/HLS/RTMP；仅视频 | 含 libVLC，包体较大 | 格式覆盖广，老盒子/直播源友好 | 仅视频；依赖 libVLC ABI；项目较新、社区验证少 | 当需要 libVLC 解码时的参考实现 |
| **YAACC** | Android UPnP/DLNA 客户端/服务端/渲染器；Android 8.1+ | GPL-3.0 | DMC/DMS/DMR + proxy；OpenHome/MusicCast/FCast/Snapcast/Sendspin | 自建播放器 | 大而全 | 协议能力最全；2026-12 仍活跃（6.1.0）；可整体当参考或独立 App | 体量大、GPL 强 Copyleft，不适合拆库嵌入 | 查协议边界/状态机/兼容行为；不建议直接搬代码 |
| **PlainApp（技术文章）** | Android 全功能文件/媒体工具；Kotlin Multiplatform；同时有 DLNA 发送端和接收端 | 见项目 | 自写 SSDP + SOAP + DIDL-Lite + GENA + 本地 HTTP 媒体服务 | 接收端引擎 | — | 文章完整讲清接收端 `DlnaReceiverEngine/DlnaHttpRouter/DlnaSoapHandler`、206/DLNA 头、发送方 IP 信任模型 | 不是 TV 盒子专用；无 Leanback OSD | 架构学习：尤其本地 HTTP 服务、206 和 DLNA 头、无鉴权协议的局域网信任模型 |
| **hzeller/gmrender-resurrect** | Linux C；UPnP/DLNA 音频渲染器 | GPLv2+ | UPnP AV Renderer（libupnp） | GStreamer（音频为主） | 很轻 | 树莓派/Linux/NAS 上把老音响变 DLNA 接收器 | 不是 Android APK；音频向，不解决电视视频投屏 | 若未来做“Linux 盒子/主机侧”投屏接收才用；也可拿来做协议对照 |
| **主流商业 App（乐播/当贝/系统投屏等）** | 闭源 | 商业许可 | 通常含乐播/厂商 DMR + AirPlay/Miracast/专有投屏 | 自带 | — | 兼容性好、生态全 | 闭源、广告/会员、签名/云端鉴权绑定；不适合作为我们可审计方案 | 不逆向、不集束；只作为用户体验参照 |

---

## 4. 主流做法 vs 自研：具体建议

### 4.1 先用 LeanCast 验证，避免重复造轮子

LeanCast 的仓库结构非常适合“拿来主义”：
- `domain/`：纯 Kotlin 协议核心（SSDP 解析/应答、UPnP device.xml/SCPD、SOAP 解析与路由、AVTransport 状态机、播放器端口），JVM 单测 90 个，可脱离 Android 运行；
- `app/`：Android 壳层（`ControlServer` 最小 HTTP/1.1、`SsdpAgent` 多播锁、`ExoPlayerPort`、`ReceiverService` 前台服务）；
- `tools/e2e_control_point.py`：从 PC 当控制点，向真机发 SSDP + SOAP，验证完整投屏链路。

这意味着：
- 如果只想**快速可用**：从 GitHub Releases 下载 LeanCast APK 装到电视/盒子即可（约 5 MB，Android 5+，无广告、无账号），先用 B 站/爱奇艺/优酷/腾讯的 `[TV]` 按钮实测。
- 如果要**做成我们自己的电视盒子接收端**：fork LeanCast；保留 Apache-2.0 声明，复用 `domain/`（以及 `ControlServer`/`SsdpAgent` 的骨架），把 UI、投屏名称、设置、开机自启、准入控制、日志和我们的品牌换掉；播放器用 Media3 1.3.1 或升级到与盒子系统兼容的版本。这样相当于“协议核心用成熟开源，产品层我们自己构建”，远比从零写 SSDP/SOAP/GENA 稳妥。
- 如果我们需要 **AirPlay**：不要自研。直接用 CastBay APK（GPL-3.0）或单独引入 UxPlay（GPL-3.0，AirPlay 部分要开源）；如果要求项目整体闭源，只能考虑官方 Apple 授权/MFi 方案或不开 AirPlay。

### 4.2 为什么不建议自研协议层

协议规范本身不复杂（LeanCast 的 `domain/` 体量很小），但真实兼容坑集中在：
- 不同手机 App 的 SOAP 前缀/命名空间、缺字段、DIDL-Lite 两次转义；  
- 刚启动没等 SSDP alive 完成就搜不到、路由器 AP 隔离、多网卡/热点、Wi-Fi 休眠导致组播丢包；  
- 部分控制点依赖 GENA 事件 `LastChange`，只实现轮询可能导致进度/暂停状态不同步；  
- 视频源是 `127.0.0.1` 手机本地代理时，盒子需要真的能路由到手机局域网 IP；HLS 相对分片/密钥需由手机代理重写（与我们发送端 maccms 代理是同一问题）；  
- Android TV 前台服务/MediaSession/遥控器焦点/息屏保活，以及各盒子系统对后台服务的限制。  

这些坑 LeanCast/CastBay/ming-tv 已经经历过，自研只有在“我们要做差异化产品或协议核心需要完全掌控”时才值得；即使自研，也建议**参考 LeanCast `domain/` 的 TDD 结构**，先把协议核心做成可脱离 Android 单测的 JVM 模块，再套 Android 壳。

### 4.3 发送端与接收端不要混淆

| 方向 | 角色 | 参考实现 |
|---|---|---|
| 手机 App → 电视/盒子 | 发送端（DMC / 控制点）：SSDP 搜索 MediaRenderer、SOAP 控制、必要时自建手机局域网代理 | `CarGuo/GSYVideoPlayer` 的 `gsyvideoplayer-cast`（jUPnP 3.0.3，Apache-2.0，带 Loopback 自测接收器）；jUPnP；go2tv（PC 测试） |
| 电视/盒子 → 手机 App | 接收端（DMR）：SSDP 应答、HTTP 服务、SOAP 设备端、GENA、播放器 | LeanCast、CastBay、Screenatic、ming-tv、VLCDLNA、YAACC |

如果未来我们两端都自控（自己的手机 App + 自己的电视端 APK），可以：
- 协议仍遵守标准 DLNA DMR，这样 B 站/爱奇艺/腾讯/优酷等第三方手机 App 也能投进来；
- 同时在两端增加“自有增强协议”（如直连发现、鉴权、字幕/音轨同步、进度同步），但不要破坏标准 DMR 的兼容性。

---

## 5. 推荐落地方案（供立项）

### 方案 A：直接使用现成 APK（最快，适合先玩）
- 电视/盒子安装 **LeanCast APK**（DLNA，轻量，Apache-2.0）→ 手机 B 站/爱奇艺/腾讯/优酷/斗鱼/虎牙/夸克投屏按钮测试。
- 若需要 iPhone 屏幕镜像/AirPlay，安装 **CastBay APK**（GPL-3.0，功能全，带 PIN 准入）。
- 适合验证“盒子/电视本身能否被 DLNA 发现、源站是否允许盒子直连”。

### 方案 B：基于 LeanCast 协议核心自建（推荐给我们）
1. **基线验证**：真机/模拟器装 LeanCast，抓包或用 `tools/e2e_control_point.py` 跑通 `SSDP → desc.xml → SOAP SetAVTransportURI/Play → 播放`。
2. **Fork/抽取**：基于 Apache-2.0 的 `domain/` 协议核心，保留版权/NOTICE；自建 Android 壳：
   - `ControlServer`（device.xml、SCPD、SOAP 路由、GENA）；
   - `SsdpAgent`（MulticastLock + alive/byebye）；
   - `ReceiverService`（前台服务 + MediaSession）；
   - `PlayerEngine`（Media3/ExoPlayer，硬解，HLS/MP4/MKV，字幕/音轨）；
   - TV UI（Leanback/遥控器 OSD，中英文，投屏名称可改）。
3. **产品化增强**：开机自启、PIN/白名单准入、允许/拒绝设备、播放进度/片名/封面展示、日志诊断、可选的本地 HTTP 媒体服务（带 Range/206/DLNA 头）。
4. **验收**：LeanCast 的 E2E 脚本 + 至少 3 个发送端（B站/爱奇艺/Windows Cast to Device 或 BubbleUPnP）+ 至少 2 台盒子/电视。

### 方案 C：自研协议层（不推荐作为第一步）
仅当需要深度定制协议（如特殊厂商投屏、私有发现/鉴权、与现有 Java 主 App 深度融合）时再考虑；否则投入产出比低。

### 工作量粗估（不含真机兼容反复）
| 方案 | 时间估算 | 风险 |
|---|---|---|
| A 直接装 LeanCast/CastBay | 0.5–1 天 | 极低；受限于现成 App 的 UI/功能边界 |
| B 基于 LeanCast 协议核心自建 | 3–5 天做出 MVP（改包名/品牌/UI/设置/自启/准入），1–2 周做多设备兼容 | 中低；Apache-2.0 合规简单；需真机测试 |
| C 从零自研 | 2–4 周起 | 高；协议边界/兼容坑多，易陷入“能演示但不稳定” |
| 加 AirPlay | 直接用 CastBay（1 天部署）或引 UxPlay（1–2 周以上） | GPL 合规 + 原生编译复杂度高 |

---

## 6. 关键踩坑清单（从各项目汇总）

1. **组播锁**：`WifiManager.MulticastLock.acquire()`，否则 Android 上 SSDP 收不到；排查手机/盒子同一 Wi-Fi、关闭路由器 AP 隔离。
2. **UDN 持久化**：设备 uuid 别每次启动都变，否则手机端设备列表反复刷新/旧设备残留；LeanCast 由设备 ID 派生，VLCDLNA 也做了持久化。
3. **SOAPAction/命名空间**：每个服务用自己的命名空间；`SOAPAction` 某些客户端严格校验；响应要按 SOAP 1.1 信封返回。
4. **DIDL-Lite 二次转义**：`CurrentURIMetaData` 里的标题要转义两次；接收端解析要宽容前缀/实体，不能因为缺封面/字段就失败。
5. **GENA 事件**：订阅后先推一次初始 `LastChange`，变化再推；否则只靠轮询状态会延迟。
6. **本地代理 URL**：如果发送端给的是 `127.0.0.1`/手机本地地址，电视端必须换成手机局域网 IP；HLS 分片/密钥/字幕相对路径由发送端代理重写，接收端只拉最终 URL。
7. **前台服务/MediaSession**：Android 14+ 没 `mediaPlayback` FGS 类型和 MediaSession 会被拒；TV 返回键/Home 键行为要实测。
8. **格式兼容**：H.264/AAC 最稳；HEVC/AV1/AC3/DTS 看盒子硬件；FLV/DASH 视播放器；直播不支持 Seek/倍速要禁用。
9. **无鉴权**：DLNA 协议本身没有认证；局域网内任何设备都能投。CastBay 提供 PIN/密码/允许-拒绝设备，自建时应至少提供“允许/拒绝”开关和可改名，不要把任意 URL 的媒体服务暴露给公网。
10. **许可证**：Apache-2.0（LeanCast）可改可闭源分发但要保留版权/NOTICE；GPL-3.0（CastBay/Screenatic/YAACC）修改/分发须开源，不能把代码拷进非 GPL 项目。

---

## 7. 参考链接

- LeanCast（Apache-2.0，TV DLNA DMR）：https://github.com/addozhang/leancast  
  - 构建文件：`app/build.gradle.kts`（Media3 1.3.1、minSdk 21）、`domain/build.gradle.kts`  
  - 项目介绍：https://www.cnblogs.com/addozhang/p/23527161
- CastBay（GPL-3.0，AirPlay + DLNA，Android TV/盒子）：https://github.com/weenas/castbay ，官网 https://castbay.weenas.com/zh/
- Screenatic（GPL-3.0，Android TV AirPlay + DLNA）：https://github.com/mikeaifetel/screenatic
- ming-tv（Gitee，Java，TVBox 播放器 + DLNA DMR）：https://gitee.com/lovecodefree/ming-tv
- VLCDLNA（Gitee，libVLC DLNA DMR）：https://gitee.com/zxc72/vlcdlna
- YAACC（GPL-3.0，Android UPnP/DLNA 全套）：https://fossdroid.com/a/yaacc.html ，https://tobexyz.github.io/yaacc-code/
- PlainApp DLNA 实现文章（SSDP/SOAP/DIDL/206/GENA）：https://plainapp.app/zh/blog/dlna-cast
- “从零实现 DLNA 投屏接收端”实践文（Kotlin + ExoPlayer + Android 14 前台服务）：https://bbs.huaweicloud.com/blogs/538709
- gmrender-resurrect（Linux/树莓派音频 DMR）：https://github.com/hzeller/gmrender-resurrect
- 发送端参考：GSYVideoPlayer cast（Apache-2.0，jUPnP）：https://gitee.com/funcgroup/GSYVideoPlayer

## 8. 3.5.110 实施与验证结果（2026-12-25）

- **LeanCast 原版基线**：`v0.3.9-beta.1` APK（`app.solocraft.leancast`，5,532,637 B，SHA-256 `0c98243fd05103495bc0c3b5abe93f5451a250e4e96c7d4f64783cb1d4c88008`）安装五号机 `2020ba9a`，`tools/e2e_control_point.py` 对本地 MP4 全链路 `E2E PASS`（SSDP/desc/SCPD/SetAVTransportURI/Play/Seek 1:00/Pause/Resume/Stop；证据 `artifacts/_cast110/e2e_leancast.log`、`leancast_playback.png`）。
- **自建独立 APK**：工程 `D:\work\virtual\cast-receiver\`，产物 `artifacts/cast110-receiver/AgentOS-CastReceiver-1.0.0.apk`（`com.agentos.castreceiver`，versionName 1.0.0 / versionCode 1，5,472,204 B，纯 Kotlin 无原生库）。功能：完整 DMR、中文 TV UI、可改投屏名、开机自启默认开、Leanback 入口、遥控器 OSD、前台服务 + MediaSession、设备准入允许/拒绝（默认关）、诊断日志；保留 Apache-2.0 LICENSE + NOTICE。
- **自建 APK 五号机验证**：MP4 与 HLS（本地 `cast-test.mp4` / `cast-test.m3u8`）均 `E2E PASS`（证据 `artifacts/cast110-receiver/e2e_mp4_final.log`、`e2e_hls.log`）；截图 `screenshot_home2.png`、`screenshot_playing.png`；`dumpsys media_session` 显示 `AgentOSCastReceiver` active。
- **发布**：已开独立辅助仓 `https://gitee.com/smalleryuan/debian-app-cast-receiver`（初始提交 `920da81`），Release `castreceiver-v1.0.0`（Release ID `1515318`），APK 直链 `https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/download/castreceiver-v1.0.0/AgentOS-CastReceiver-1.0.0.apk`（5,472,204 B，SHA-256 `42b24cc68d55a2c9ed57afc1eac7f83d9721f3d917ff8ac51e776d3e9cd2d37d`），匿名下载校验通过。
- **下一步**：后续再做手机侧 DLNA 发送端 UI 集成与 maccms 播放页投屏代理。