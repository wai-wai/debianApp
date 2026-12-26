# Release 3.5.111 · maccms 播放页 DLNA 投屏发送端 + 手机局域网媒体代理（MVP）

## 基本信息

- 版本：`versionName 3.5.111` / `versionCode 402`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.111`（Release ID `1516507`，发布名 `v3.5.111 maccms 投屏发送端与手机局域网媒体代理 MVP`）
- 构建：clean 离线构建 `app-debug.apk`，`191,933,507 B`，SHA-256 `b0cdf83accc9e4ff3893735c67791fc6b42ceec37d1de17754af32aa5dfd7134`（arm64-v8a，包名 `com.agentos.vmprobe`）
- 构建命令：`JAVA_HOME=D:\android\jdk17`、`ANDROID_HOME=D:\android\sdk`，`.\gradlew.bat -I artifacts\_build35111.gradle clean assembleDebug --offline`（日志 `artifacts\_build35111_clean.log`）
- 分卷：`artifacts/apk-parts-3.5.111/`（16 MiB/卷，`apk.part0` ~ `apk.part11` + `apk-manifest.json`）
- 附件：本次上传 `apk.part0` ~ `apk.part11`（各 16 MiB，末卷 7,384,131 B）+ `apk-manifest.json`，共 13 附件 191,935,539 B；匿名下载逐卷 SHA-256 及拼接全量 SHA-256（`b0cdf83a…7134`）全部校验通过（`artifacts/_verify_35111.py`）。
- 配额处理：仓库 1 GB 附件配额已被静态 `rootfs`/`tpl`/`lib` 与旧 APK 占满，首次上传 `apk.part0` 报「文件大小已超出仓库附件配额：1 GB」。按既有「清理旧 APK 附件」惯例删除 v3.5.109 的 13 个旧分卷附件（183 MB）后上传成功；v3.5.109 Release 说明、标题、tag 与源码归档保留未改，旧包本地完整备份在 `artifacts/apk-parts-3.5.109/`（13 文件 191,902,709 B）与 `build-35109/app/outputs/apk/debug/app-debug.apk`（191,900,679 B，SHA-256 `86c6a642a7db460a890211471009933c21b39e42981fb3ad8ebfa838097f3261`）。辅助仓 `debian-app-cast-receiver` 的 `castreceiver-v1.0.0`（Release ID `1515318`）未改动。

## 变更内容

- **新增 `DlnaSender.java`（纯 Java DLNA DMC，不引入 jUPnP/GSY/AndroidX）**
  - SSDP：`WifiManager.MulticastLock`，枚举本机 IPv4 网卡并按 `wlan/wifi > ap > eth` 排序，每个接口发送 `M-SEARCH ST=urn:schemas-upnp-org:device:MediaRenderer:1` 到 `239.255.255.250:1900`，解析回应并按 `LOCATION` 去重。
  - 设备描述：拉 `device.xml` 解析 `friendlyName`/`manufacturer`/`modelName`/`UDN`/`deviceType` 与 AVTransport/RenderingControl 的 `controlURL`/`SCPDURL`，并 best-effort 解析 SCPD 动作表。
  - SOAP（SOAP 1.1 + `SOAPACTION`）：`SetAVTransportURI`、`Play`、`Pause`、`Stop`、`Seek`、`GetTransportInfo`、`GetPositionInfo`、`GetVolume`/`SetVolume`/`GetMute`/`SetMute`；`cast()` 在后台线程按 `SetAVTransportURI → Play →（起始进度 >1.5s）Seek REL_TIME（失败重试一次）` 投递，DIDL-Lite 带标题/类型/协议信息。
- **新增 `CastMediaProxy.java`（Java 层局域网媒体代理）**
  - 端口池 `8170–8177`，`ServerSocket.bind(0.0.0.0, p)` 逐个占用探测；有 `start/stop/port/isRunning`；线程池 + 每 20 秒清理。
  - 会话：`SecureRandom` 生成 sid（8B hex）与 token（16B Base64 URL-safe），路径 `/c/<sid>/<token>/r/<rid>/<name>`；`rid = sha256(token + "\n" + url)` 前 20 hex；只允许已登记会话与资源，未知/错误令牌/绝对形式/非 GET HEAD 一律拒绝，不开放代理。
  - HLS 重写：master/media playlist、所有 `#EXT-X-... URI="..."` 属性（`EXT-X-MEDIA` 字幕、`EXT-X-KEY`/`SESSION-KEY`、`EXT-X-MAP`、`EXT-X-PART`、`EXT-X-PRELOAD-HINT`、`EXT-X-RENDITION-REPORT` 等）与所有非注释 URI 行；相对/绝对 URI 基于最终响应 URL 解析；`data:/skd:/file:/blob:` 原样；无扩展名字幕补 `.m3u8`；SRT→WebVTT（时间戳逗号转点、补 `WEBVTT` 头）；playlist 返回 `application/vnd.apple.mpegurl; charset=utf-8` + `Cache-Control: no-store`。
  - 回源/安全：仅 http/https；最多 5 次重定向；`User-Agent`/`Referer`/`Origin`/`Cookie`（按目标 URL 从 `CookieManager` 取，源主机回退初始 cookie）/`Range`/`Accept-Encoding: identity` 只在手机侧携带；不向电视转发 Cookie/Referer；私网 HTTPS 允许自签证书；限制公网 playlist 引用 localhost/127.0.0.1/0.0.0.0/.local。
  - 二进制/Range：206 + `Content-Range` 原样透传；源 206 缺 `Content-Range` 降级 200；源忽略 Range 返回 200 时标 `Accept-Ranges: none`；416 透传 `Content-Range`；HEAD 支持；Content-Type 取源或按扩展名推断。
  - 生命周期：空闲 5 分钟/绝对 6 小时回收；主资源失败或累计失败 ≥2 时通知 `Listener.onProxyFailure`（一次）；`stopSession/stop` 清会话并关监听；`SiteView` 轮询心跳 `touchSession`。
- **修改 `SiteView.java`**
  - 顶部工具栏新增「投屏」按钮；底部投屏控制面板（状态、时间/SeekBar、暂停/继续、停止、音量±、静音）。
  - 注入 `CAST_HOOK_JS`（递归同源 iframe）：优先 `MacPlayer.PlayUrl`（pri 10）→ `player_aaaa.url`（含 encrypt 1/2，pri 9）→ DPlayer（pri 8）→ `hlsInstances`/`Hls.prototype.loadSource` 钩子（pri 7/6）→ `<video>.currentSrc`（pri 5，blob 仅末位）→ fetch/XHR 网络钩子（pri 4）；同时读取 `currentTime/duration/paused` 与 `<track>` 字幕；监听 `mac-player` 的 `play_ok/switch_line_ok/switch_next/play_fail` 消息回传 App。
  - 捕获失败/格式不支持（blob/MSE、FLV/MKV/DASH、无视频）弹「无法投屏」并保持本地播放。
  - 设备弹层：名称/IP/能力两行显示、刷新、取消丢弃旧回调；建投前检查局域网 IP、启动代理、创建会话、保存源/页面/设备/会话、暂停本地、`DlnaSender.cast`（带起始进度）；失败自动清理并回退本地。
  - 控制与轮询：1.5 秒轮询 `GetTransportInfo/GetPositionInfo`；暂停/继续、拖动 SeekBar 松手 `Seek`、音量 ±5（先 `GetVolume` 再 `SetVolume`）、静音切换；停止立即停会话/代理、回退本地保留进度并异步 Stop 远端。
  - 换集：收到页面消息 700ms 后重新捕获并比较 URL；变化且受支持则停旧会话、建新会话、Stop 旧设备、投新地址（起始 0）并重轮询；不支持则按投屏中断回退本地。
  - 生命周期：页面主框架 URL 变化/返回/退出/`onDestroy` 时 Stop 远端并清理代理与会话；退出用独立守护线程避免被 `shutdownNow` 打断。
- **AndroidManifest / build.gradle**：新增 `ACCESS_WIFI_STATE`、`CHANGE_WIFI_MULTICAST_STATE`；`versionCode 402` / `versionName "3.5.111"`；`abiFilters` 保持仅 `arm64-v8a`。

## 验证

### clean 构建静态核验

- `aapt dump badging`：`package: name='com.agentos.vmprobe' versionCode='402' versionName='3.5.111'`，含新增两项普通权限；APK 内 `lib/arm64-v8a/libprobe.so`。
- `:app:compileDebugJavaWithJavac --offline` 与 `clean assembleDebug --offline` 均成功（`BUILD SUCCESSFUL in 1m 12s`）。

### 模拟器 + PC 模拟 DMR + 真实 `AgentOS 投屏` 接收端

- 环境：AVD `agentos35`（Android 15 x86_64，WebView 124，IP `10.0.2.16`）；主 APK 仅 arm64 无法在 x86_64 AVD 安装，另将**同一份** `SiteView.java`、`CastMediaProxy.java`、`DlnaSender.java` 与同等清单权限打成独立测试壳 APK（`artifacts/cast111-test/emu-app/`，包名 `com.agentos.vmprobe.testcast`，仅测试用，不入库/不发版）。
- 源站：`artifacts/cast111-test/origin_server.py`（PC `192.168.0.63:8766`，`/origin/*` 强制校验 UA 含 Mozilla/Chrome、`Referer` 以 `http://192.168.0.63:8766/` 开头、`Cookie` 含 `cast_auth=ok`，否则 403）；`mock_dmr.py`（PC 模拟 DMR：SSDP 1900 + HTTP 49170 + device.xml/SCPD/SOAP/拉流模拟）；真实 `AgentOS 投屏` 1.0.0 APK 安装在模拟器内作为第二台 DMR。
- 结果：
  1. SSDP 同时发现 `AgentOS 投屏 (10.0.2.15)` 与 `PC-Mock-DMR (192.168.0.63)` 两台设备（`emu-08-discover-two.png`）。
  2. 投 `PC-Mock-DMR`（HLS）：`SIMULATE done hls=True key=True subtitleVtt=True total=9`；master → `sub.m3u8` → `sub.srt`（`text/vtt`、`WEBVTT` 开头）、`360p.m3u8?token=origin-secret` → `init.mp4` + `enc.key` + `seg0/1/2.ts` 全部 200/206；源站日志确认所有 `/origin/*` 请求均带手机侧 `Referer`/`Cookie`/原 UA，WebView 直接请求缺 `Referer` 得 403。
  3. MP4：`Range: bytes=0-1023` 经代理返回 `206`、`Content-Range: bytes 0-1023/1266214`；`SIMULATE done range206=True mp4=True`。
  4. 起始进度：MP4 页本地播放 ~10s 后投屏，DMR 日志 `Play → Seek REL_TIME 0:00:10`，面板从 00:10 左右继续走时（`emu-02-casting.png`、控制日志）。
  5. 控制：`Pause` → `PAUSED_PLAYBACK`，面板显示「已暂停」；继续 → `PLAYING`；SeekBar 点击 → `Seek REL_TIME 0:01:02`；音量+ → `GetVolume 30 / SetVolume 35`；静音 → `SetMute 1`；停止 → `Stop` 并隐藏面板。
  6. 真实接收端：投 `AgentOS 投屏` 后 MediaSession `AgentOSCastReceiver` 状态 `PLAYING`，logcat `CastReceiverPlayer: audioTrack init enc=2 rate=44100 chCfg=4`，接收端通知显示「MP4 投屏测试 Status: PLAYING」，手机面板「投屏到 AgentOS 投屏（10.0.2.15）· 正在播放 · 手机代理 :8170」；接收端正常应答 `GetTransportInfo/GetPositionInfo`（`emu-09-receiver-playing.png`）。
  7. 换集：点击模拟页「下一集」后旧会话 `Stop`，新 MP4 会话 `SetAVTransportURI/Play`，206 拉流成功。
  8. 失败回退：源站 500 → 代理返回 502 并通知 → 弹「投屏中断：拉流失败（origin HTTP 500）已自动切回本地播放，保留进度 00:00。」并向 DMR 发 `Stop`（`emu-04-failure-fallback.png`）。
  9. 拒绝：FLV 页弹「FLV 片源格式暂不支持投屏」、无视频页弹「未在当前页面检测到正在播放的视频」，均保持本地（`emu-06-flv-reject.png`）。
  10. 代理访问控制（经 `adb forward tcp:18170 tcp:8170` 从 PC 直测）：`/` 403、错误 token 403、未知 rid 404、POST 405、绝对形式 `--request-target http://example.com/` 400、`../..` 路径穿越 403；合法会话带 `Range` 返回 206。
  11. 生命周期：退出播放页后 DMR 收到 `Stop`，代理端口关闭（curl 连接失败，返回码 000）。
- 证据目录：`artifacts/3.5.111/` 与 `artifacts/cast111-test/`（脚本、日志、截图、测试壳源码）。
- **五号机 `2020ba9a`**：当前离线（`adb devices` 仅见 X500 `ZSSWOR59U8TCSKNF` 与 `emulator-5554`；`adb connect 192.168.0.5:5555` 超时），未完成五号机上的主 App 实际 maccms 播放页投屏与本地播放回归，列为剩余项。

## 剩余项（MVP 边界）

- 五号机在线后安装 clean 3.5.111 / 402，实测 maccms 真实播放页投屏、本地播放与回退并补截图/日志。
- 真实电视/盒子兼容性（各厂商 AVTransport/SCPD 方言、RenderingControl、字幕）待现场验证；当前状态为 1.5s 轮询，未接 GENA 事件订阅。
- `tools/noads/dplayer.html` 的 `dp`/`hlsInstances` 为闭包局部变量，本版未改前端；捕获优先依赖 `MacPlayer.PlayUrl` 与网络/Hls 钩子。若真机页面首帧捕获不到，可在页面侧补充 `window.__agentosDp/__agentosHls` 暴露。
- 仅支持 HLS m3u8 / MP4；FLV/MKV/DASH 等明确提示不支持。

## 产物

- `D:\work\virtual\build-35111\app\outputs\apk\debug\app-debug.apk`
- `D:\work\virtual\artifacts\apk-parts-3.5.111\`（`apk.part0` ~ `apk.part11` + `apk-manifest.json`）
- `D:\work\virtual\artifacts\3.5.111\`（截图与日志）
- `D:\work\virtual\artifacts\cast111-test\`（源站、模拟 DMR、钩子语法检查、测试壳工程与构建产物）
- Gitee Release `v3.5.111`（Release ID `1516507`）已上传并匿名校验通过（见「基本信息」）