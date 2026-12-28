# Release 3.5.114 · 投屏前台服务与通知栏停止、接收端 1.0.1、标准 MKV 修复

## 基本信息

- 版本：`versionName 3.5.114` / `versionCode 405`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.114`（Release ID `1528768`，发布名 `v3.5.114 投屏前台服务与接收端 1.0.1`，创建于 `2026-12-28 11:32:55`；tag `v3.5.114` 指向代码提交 `e30542a`）
- 构建：clean 离线构建 `app-debug.apk`，`191,957,811 B`，SHA-256 `6e9937ff9af6bd8e11337ce8b4acf4a530d5ffb5bc0189c8263a5946aefc6944`（arm64-v8a，包名 `com.agentos.vmprobe`，minSdk 26 / targetSdk 28）
- 构建命令：`JAVA_HOME=D:\android\jdk17`、`ANDROID_HOME=D:\android\sdk`，`.\gradlew.bat -I artifacts\_build35114.gradle clean assembleDebug --offline --console=plain`（`BUILD SUCCESSFUL in 1m 40s`，日志 `artifacts\cast114-test\build-clean-35114.log`）
- 分卷：`artifacts/apk-parts-3.5.114/`（16 MiB/卷，`apk.part0` ~ `apk.part11` + `apk-manifest.json`；末卷 `7,408,435 B`，manifest `versionName 3.5.114 / versionCode 405 / size 191957811 / sha256 6e9937ff...c6944`，12 卷拼接复核一致）
- 附件：本次上传 12 分卷 + `apk-manifest.json`，共 13 个 APK 附件（附件 id `4401875`、`4401876`、`4401877`、`4401879`、`4401882`、`4401884`、`4401888`、`4401890`、`4401891`、`4401892`、`4401897`、`4401900`、`4401901`）；匿名逐卷下载 SHA-256 及拼接全量 SHA-256 全部校验通过（`artifacts/_verify_35114.py`，日志 `artifacts/_verify_35114.log`，`all_ok True`）。上传前按仓库 1 GB 附件配额先删除 v3.5.113 的 13 个旧 APK 分卷/清单附件（id `4399692`、`4399693`、`4399696`、`4399700`、`4399702`、`4399703`、`4399706`、`4399710`、`4399714`、`4399715`、`4399720`、`4399723`、`4399724`），v3.5.113 Release（ID `1527981`）的标题、说明、tag 与源码归档保留；旧包本地完整备份在 `artifacts/apk-parts-3.5.113/`（13 文件，191,959,779 B）。辅助仓 `debian-app-cast-receiver` 的 `castreceiver-v1.0.0`（Release ID `1515318`）未改动。
- 代码提交：`e30542a feat(3.5.114): 投屏前台服务与通知栏停止、诊断入口、MKV 代理修复`（5 文件，+1651 / -526）；本文档与 README/roadmap/app-update/casting-research/夜间清单回填随后提交。
- 辅助仓（接收端 1.0.1）：`D:\work\virtual\cast-receiver`，提交 `0b7720db70af38519bc6c2539b6824df8fccb8d2`（14 文件，+349 / -8），tag `castreceiver-v1.0.1`（远端 `3d8902e` → `0b7720d`），Release ID `1528459`，`https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.1`，附件 `AgentOS-CastReceiver-1.0.1.apk`（`6,892,518 B`，SHA-256 `6969ea4cbb0d890b0b4c1d41e3dd46ff4712355b206f8a644bd0b30907c9c6c3`）、`SHA256SUMS.txt`、`RELEASE_NOTES.md`、`VERIFY.md`（匿名下载哈希一致）。

## 变更内容

### 1）投屏会话解耦到前台服务（`CastService`）

- 新增 `app/src/main/java/com/agentos/vmprobe/CastService.java`（public 前台 Service）：
  - 持有 `CastMediaProxy`、`DlnaSender.Device/SessionInfo/MediaInfo`、Handler、`cast-service` 线程池、代际 `gen`、状态/进度/事件/错误字段；静态 API `startCast(Context, MediaInfo, Device, ua, page, pageTitle)`（`ACTION_START`，用 `startForegroundService`/`startService`，extras 传 URL/kind/title/page/ua/pos/dur 与 Device）、`ACTION_STOP`（通知栏动作）、`addListener/removeListener`、`peek()`、`isCasting()`、`currentSnapshot()`、`consumePendingEnd()`、`diagnosticText()`；`Listener` 回调 `onCastState(Snapshot)` / `onCastEnded(EndInfo)` / `onCastNotice(String)`，`EndInfo.kind = manual / notification / interrupted / start_failed / navigation`。
  - `handleStart` 开头先 `startForeground(NOTIFY_ID=1002, buildNotification())` 防止 Android O+ 超时；`beginSession` 做 lanIp、代理端口 8170–8177、`proxy.createSession`、`DlnaSender.cast`、`saveLastDevice`（`cast_prefs`）、`attachEvents`、`startPolling`（1.5s `DlnaSender.status` + `proxy.touchSession`）；连续 3 次失败或收到 `STOPPED`/`NO_MEDIA_PRESENT` 且 `seenActive || elapsed>12s` 时 `fail("接收端已停止播放")`。
  - 控制接口：`togglePause/seekTo/adjustVolume/toggleMute/switchDevice/switchMedia/stopForUser/stopForNavigation/requestStopFromNotification/failFromUi`；`switchMedia(info)`（换集）停旧 session、新建 session、先 Stop 旧远端再投新地址、重新 attachEvents/startPolling；`endSession` 立即 `proxy.stopSession` + `proxy.stop()`、`stopForeground(true)`、回调/存 pendingEnd，异步 `DlnaSender.stop(dev)` 后释放 WakeLock/WifiLock 并 `stopSelf`；`manual/notification` 不写错误文案。
  - 通知：渠道 `agentos-cast`「投屏到设备」，`IMPORTANCE_DEFAULT` 无声无振动、`VISIBILITY_PUBLIC`；`NOTIFY_ID=1002`；标题 `"正在投屏到 " + displayName()`；正文状态/时长/进度与 `· 代理 :端口`；`ongoing`、`onlyAlertOnce`，动作「停止投屏」`PendingIntent.getService(ACTION_STOP)`（`FLAG_IMMUTABLE`）；contentIntent 打开 `SiteView`（`ACTION_VIEW pageUrl` 或 `http://127.0.0.1:8091/`，`SINGLE_TOP|CLEAR_TOP`）。
  - 锁：`PARTIAL_WAKE_LOCK` `agentos:cast` + `WifiManager.WIFI_MODE_FULL` WifiLock，实测 `dumpsys power/wifi` 持有；`onDestroy` 取消定时/停止轮询/`proxy.stop`/释放锁/`exec.shutdownNow`/`instance=null`。
  - 诊断：`formatDiag` 输出「投屏诊断（3.5.114）」状态、设备（IP）、手机代理端口、会话 ID、控制方式、片名、最近错误、最近结束原因；服务非活动回退静态 `lastDiag` 或「当前没有投屏会话。」。
- `app/src/main/java/com/agentos/vmprobe/SiteView.java` 改为服务适配：
  - 删除 Activity 自持代理/会话字段，保留镜像字段 + `CastService.Listener castListener`；`onStart()` 绑定 `attachCastUi()`，`onStop()` 移除 listener，`onNewIntent`（通知点击回打开 `pageUrl` 并 attach）。
  - `applyCastSnapshot/clearCastLocalUi/handleCastEnded`：`navigation` 只清理；`manual/notification` 调 `resumeLocalAt(pos)` + Toast；`start_failed` 弹「投屏失败」；`interrupted` 弹「投屏中断」；`onDestroy` `castLeaving=true`，仅 `isFinishing()` 时 `stopCastForNavigation()`。
  - `buildCastPanel` 新增第 7 个「诊断」按钮（暂停/停止/换设备/音量−/静音/音量+/诊断，y 2220–2295）；点击 `showCastDiagnostic()` 以 `AlertDialog` 展示 `CastService.diagnosticText()`，正向「复制」写剪贴板并 Toast「诊断信息已复制」，负向「关闭」。
  - `startCasting`：本地 lanIp 预检、UI 乐观镜像 `TRANSITIONING`、`pauseLocalMedia()`、`ensureCastNotificationPermission()`（API 33+ 校验/请求 `POST_NOTIFICATIONS`，requestCode 90114），调用 `CastService.startCast(...)`，失败清理并 `resumeLocalAt` + 弹窗；控制按钮全部转调 `CastService`；`onCastButton` 若服务正在投屏先 `applyCastSnapshot(currentSnapshot())` 再显示面板；`onPageStarted/goBackOrFinish` 调 `stopCastForNavigation`；`checkMediaChanged` 支持换集 `svc.failFromUi`/`switchCastTo`。
  - MKV 兼容提示更新为「AgentOS 投屏 1.0.1 接收端已验证可播放（旧版 1.0.0 对部分非标准封装 MKV 可能解析失败，建议接收端升级到 1.0.1）」；FLV 兼容提示与「取消 / 继续选择设备」保留。
- `app/src/main/AndroidManifest.xml`：新增 `CHANGE_WIFI_STATE`、`POST_NOTIFICATIONS` 权限与 `<service android:name=".CastService" android:exported="false" />`；`app/build.gradle.kts`：`versionCode 405` / `versionName 3.5.114`；`artifacts/_build35114.gradle` 指向 `D:/work/virtual/build-35114/`。

### 2）标准 MKV 经主 App 代理播放修复（`CastMediaProxy`）

- 根因：标准 MKV（`ffmpeg` 封装 H.264 Constrained Baseline 640x360 + AAC 44.1kHz 立体声，1,040,215 B）在接收端 Media3 1.3.1 上随机读（Cues/Seek）发起多个 Range 请求；源站带 `Connection: close` 响应时，Android 15 `HttpURLConnection`/OkHttp 在响应体接近 1 MB 时抛 `ProtocolException: unexpected end of stream`（`Http1xStream$FixedLengthSource.read`），代理上游被截断约 10–20 KB，接收端 `MatroskaExtractor` 报 `ERROR_CODE_PARSING_CONTAINER_MALFORMED` / `Invalid integer size` / `FORMAT`。源站直连 8/8 完整、模拟器 `nc` 直连完整，确认非源站或 206 分片问题。
- 修复：`openOrigin` 移除 `conn.setRequestProperty("Connection", "close")`（保留说明注释），由连接按 `Content-Length` 完整读完并在 finally `disconnect()`；`serveResource` 对单个资源的 `ProtocolException` 记录 `protocol glitch ignored ...` 后返回，不再升级为整条投屏会话失败。
- 修复后验证：mock `FETCH ... -> 200 len=1040215 ct=video/x-matroska`；host 经 adb forward 对活动代理逐项下载比对（无 Range 两次 200 均 1,040,215 B；`bytes=0-` 两次 206 全量一致；`bytes=765-` 两次 206 1,039,450 B 一致；`bytes=1040186-` 两次 206 29 B 一致）；接收端识别 `video/avc(avc1.42C016) 640x360` + `audio/mp4a-latm(mp4a.40.2) 44100Hz 2ch`，视频/音频解码器与 AudioTrack 初始化，GENA `PLAYING pos=0 dur=12000`（03:26:09）→ `STOPPED`（03:26:22.610），无 `playback error`；`CastProxy` 仅正常 `client closed early ... after=587552`。
- 旧 `cast-test.mkv` 失败根因：该文件由 MP4 经 ffmpeg 重封装，容器内 EBML 元素尺寸字段不规范；Media3 `MatroskaExtractor` 约 9s 后读到错误位置（`No valid varint length mask found` / `ArrayIndexOutOfBounds`），`ffmpeg/ffplay` 容忍可解码。属测试源文件问题，非标准 MKV 解析缺陷；Media3 保持 1.3.1 未升级。

### 3）接收端 1.0.1（辅助仓 `debian-app-cast-receiver`）

- 音频投屏：纯音频进入音频模式 UI（音乐图标/封面占位、标题、发送端信息）；`albumArtURI` 从 DIDL-Lite 解析，封面尽力加载、失败回退图标；音频源由 Extractor 嗅探识别（MP3/M4A/AAC/OGG/FLAC/WAV）；不强制 MIME（实测显式 `audio/mp4` 会收窄解封装导致 M4A 报 `CONTENT_IS_MALFORMED`），`MimeInference` 仅识别 HLS/DASH。
- TV UI：首屏与播放页显示发送端 IP + 状态（播放中/已暂停/缓冲中/已停止/错误），新增可聚焦「停止投屏」按钮（`CastBus.session.stop()`）；中英 strings 同步；会话记录音视频轨道状态；新增 `ic_osd_music.xml`。
- 版本：`versionCode 2` / `versionName 1.0.1`，minSdk 21 / targetSdk 28，纯 Kotlin 全 ABI，debug 签名；Gradle 8.9 / AGP 8.7.3 / Kotlin 2.0.21，Media3 1.3.1。
- 辅助仓文档（README / VERIFY.md / NOTICE / Release notes / SHA256SUMS）已更新 `docs/screenshots/home.png` 为 1.0.1 首屏；`git status` 干净，未提交构建产物/临时文件。

### 4）夜间真机回归清单/脚本（3.5.114）

- 新增 `tools/night-regression-3.5.114.md` 与 `tools/night-regression-3.5.114.ps1`：五号机 `2020ba9a` 上线后自动安装 3.5.114 APK（离线返回码 2 不阻塞）、核对主 App 3.5.114/405 与接收端 1.0.1/2、启动/截图/UI dump/logcat、采集 `dumpsys activity services` / `dumpsys notification --noredact` / `dumpsys power` / `dumpsys wifi` / `/proc/net/tcp` 并复制 PC mock/origin 日志；清单覆盖前台通知与权限、Home/后台 15s、息屏 20–25s、返回重连、通知栏停止/面板停止/退出清理、换集与诊断复制、接收端 1.0.1 TV UI/标准 MKV/停止投屏/可选音频投屏，以及 3.5.113 回归保留项。

## 验证

### clean 构建静态核验

- `aapt dump badging`：`package: name='com.agentos.vmprobe' versionCode='405' versionName='3.5.114'`；`sdkVersion:'26'`、`targetSdkVersion:'28'`；仅 `arm64-v8a`。
- `classes3.dex` 2,220,056 B（3.5.113 为 2,200,056 B），APK dex 中包含 `CastService`；Manifest 含 `CastService`、`POST_NOTIFICATIONS`、`CHANGE_WIFI_STATE`、`FOREGROUND_SERVICE`。
- `tools/noads/dplayer.html` 保持 52,357 B、SHA-256 `36db20bf4b8c3ce98ff204d74cea98a2244ebb840734ca43760813042e147bf2` 未变，与 `dist/maccms10-linux/maccms10/static/player/dplayer.html` 一致。

### 模拟器（AVD `agentos35` x86_64，Android 15，`emulator-5554`）+ PC mock DMR + 真实 `AgentOS 投屏` 1.0.1 接收端

- 说明：主 APK 仅 arm64，模拟器验证使用同源码测试壳 `artifacts/cast111-test/emu-app`（包名 `com.agentos.vmprobe.testcast`，版本 `3.5.114-emu`，仅测试不入库/不发版；已同步 `CastService`/`SiteView`/`CastMediaProxy` 与 Manifest 权限/服务声明，`POST_NOTIFICATIONS` 已 grant）；PC 侧 `origin_server.py`（`192.168.0.63:8766`）+ `mock_dmr.py`（`192.168.0.63:49170`，`CAST_GENA_DIALECT=normal`、`CAST_GENA_REJECT=0`、`CAST_NO_EVENT_SUB=0`、`CAST_GENA_TIMEOUT=25`、`CAST_FETCH_REWRITE='10.0.2.15:8170=127.0.0.1:18170'`、`CAST_CALLBACK_REWRITE='10.0.2.15:8180=127.0.0.1:18180'`）；同模拟器安装接收端 1.0.1（`com.agentos.castreceiver` versionCode 2 / versionName 1.0.1，首页显示「就绪 / 局域网地址: 10.0.2.15:49152 / 投屏服务 已开启」）。ADB forward `tcp:18170→8170`、`tcp:18180→8180`、`tcp:49152→49152`。证据统一在 `artifacts/cast114-test/`。

- **投屏面板与通知**：面板 7 按钮（暂停/停止/换设备/音量−/静音/音量+/诊断），投 `PC-Mock-DMR` 显示「正在播放 · 手机代理 :8170 · 实时事件」；`POST_NOTIFICATIONS` 授权后通知栏显示标题「正在投屏到 PC-Mock-DMR」、正文「正在播放 · 00:36 / 01:20 · 代理 :8170」与「停止投屏」按钮（`02-casting-mock.png`、`03-casting-fg.png`、`09-notif-shade.png`、`dumpsys-notif-02.txt`、`ui-12-shade.xml`）。`dumpsys activity services` 显示 `CastService isForeground=true foregroundId=1002 ... actions=1`（`dumpsys-svc-01.txt`）。未授权时 `AppSettings importance=NONE`、`numBlocked=20`，授权后 `importance=DEFAULT`、`numBlocked=0`（`dumpsys-notif-01.txt`、`dumpsys-notif-02.txt`）。
- **Home / 后台 12s 存活**：投屏中按 Home 12s，mock DMR `GetTransportInfo`/`GetPositionInfo` 每 ~1.5s 持续，origin 持续收到代理拉流；服务仍 `isForeground=true`（`04-home-background.png`、`dumpsys-svc-02-home.txt`）。
- **息屏 25s 存活**：按电源键息屏 25s，`mWakefulness=Asleep`，`dumpsys power` 持有 `PARTIAL_WAKE_LOCK 'agentos:cast'`，`dumpsys wifi` 持有 `WifiLock{agentos:cast type=1}`，mock 轮询持续（`dumpsys-power-lock.txt`、`dumpsys-wifi-lock.txt`、`dumpsys-svc-03-lock.txt`）。
- **返回重连与控制**：唤醒返回 App，面板自动显示 `00:40 / 01:20` 与实时事件（`05-return-reconnect.png`、`ui-05-return.xml`）；暂停 → mock `action=Pause`、`STATE Pause -> PAUSED_PLAYBACK`、面板「已暂停」/按钮「继续」（`07-paused.png`、`ui-07-paused.xml`）；继续 → `action=Play`、`PLAYING`；拖动进度（`input swipe 100 2165 520 2165 500` 避免右边缘手势返回）→ mock `action=Seek REL_TIME Target=0:00:02`、`STATE Seek ... -> 2.0`，UI 进度推进（`ui-11-seeked.xml`）；面板停止 → mock `Stop -> STOPPED`、`SESSION end kind=manual gen=2 pos=110000`、本地恢复（`ui-15-panel-stop.xml`）。
- **通知栏停止**：后台展开通知栏点「停止投屏」（`09-notif-shade.png`）→ 服务 `notification stop requested`、`session end kind=notification ... reason=已在通知栏停止投屏`、`service destroy active=false`，mock 收到 `action=Stop`、`STATE Stop -> STOPPED`，通知消失；设备 `/proc/net/tcp` 无 `8170`（`EA1F`）监听，host adb forward 18170 连接立即 EOF；重新打开 App 本地播放从 `0:46` 续播（`10-after-notif-stop.png`、`11-after-notif-stop-open-app.png`、`dumpsys-svc-04-stopped.txt`）。
- **退出播放页清理**：点顶部 `✕`(1018,192) → `session end kind=navigation gen=2 pos=7000 reason=离开播放页`、`service destroy`，mock `STATE Stop -> STOPPED`，设备 8170 无监听，服务记录为 0（`16-receiver-home.png`、`ui-36-mp4-exit-pick.xml`、`ui-37-before-exit.xml`）。
- **换集**：打开 `/mock-play-next.html`（MP4 起始 + `next_url=cast-standard.mkv`），点「下一集」→ `CastService: switchMedia gen=2 title=换集投屏测试`、旧 session closed、新 `session created kind=mkv resources=1`，mock 收到新 URI、`FETCH -> 200 len=1040215 ct=video/x-matroska`、GENA 重新 `SUBSCRIBE` 并 `PLAYING pos=0 dur=80000`，面板仍「正在播放 + 实时事件」（`14-next-before.png`、`15-next-switched.png`、`ui-17-next-before.xml`、`ui-18-next-after.xml`、mock 日志 `artifacts/cast111-test/dmr.log`）。
- **诊断入口**：弹窗「投屏诊断（3.5.114）」显示状态「投屏中 · 正在播放」、设备「PC-Mock-DMR（192.168.0.63）」、手机代理端口 `8170`、会话 ID、控制方式、片名「MP4 投屏测试」、最近错误「无」、最近结束原因；按钮「关闭/复制」；点「复制」出现 `ClipboardOverlay` 输入通道（`12-diagnostic-dialog.png`、`ui-14-diag.xml`、`13-diag-copied-toast.png`）。
- **真实接收端 1.0.1（同模拟器）**：
  - MP4 经代理投递：接收端 `SetAVTransportURI 200`、ExoPlayer 1.3.1 初始化、GENA `TRANSITIONING -> PLAYING dur=80000`，界面显示「MP4 投屏测试 / 发送端: 10.0.2.15 / 正在播放 / 停止投屏」（`17-cast-realreceiver-mp4.png`、`18-receiver-101-playing-mp4.png`、`logcat-114-receiver-mp4.txt`）。
  - 接收端点「停止投屏」：接收端回就绪并 `UNSUBSCRIBE`、`STOPPED`、`Stop`；主 App `session end kind=interrupted gen=2 pos=39000 reason=接收端已停止播放`，服务销毁（`19-receiver-stop-button.png`、`ui-15-panel-stop.xml`、`dumpsys-svc-04-stopped.txt`）。
  - 标准 MKV 经代理：修复前复现 `CastProxy resource: ProtocolException session=...`、`Invalid integer size: 417664` / `5004`、`ERROR_CODE_PARSING_CONTAINER_MALFORMED`（`logcat-114-proxy-mock-mkv.txt`、`logcat-114-receiver-mkv-run3.txt`、`logcat-114-receiver-mkv-run4.txt`）；修复后接收端识别 H.264/AAC 轨道、解码器初始化、`PLAYING pos=0 dur=12000` 到自然结束 `STOPPED`，无 `playback error`（`logcat-114-receiver-mkv-fixed.txt`、`25-mkv-fixed-end.png`、`21-cast-mkv-panel.png`）。旧 remux MKV 的 `FORMAT` 提示保留为测试源问题记录；MKV 兼容提示框文本更新（`20-mkv-dialog.png`、`ui-21-mkv-prompt.xml`）。
- **接收端仓独立实测（子任务，证据 `artifacts/cast114-receiver/`）**：`MKV_STANDARD_OK: true`；AVD MP4/FLV/标准 MKV/M4A/MP3 均 `PLAYING`；旧 remux MKV 复现失败；X500 Android 6 通过 root 通道 `pm install` 安装 1.0.1（`pm dump` versionName 1.0.1 / versionCode 2，服务监听 49152），M4A 音频 `PLAYING 0→8s`、`RelTime` 推进、无 FATAL（`logcat-x500-audio-m4a.txt`）；AVD `PlayerActivity` 后台拉起受 BAL 限制、X500 锁屏未能无人值守解锁，音频面板 UI 截图未取到（由 SOAP `GetPositionInfo` + 解码器日志确认）；辅助仓 Release `castreceiver-v1.0.1` 匿名 API/下载 4 附件哈希一致。
- **五号机 `2020ba9a`**：构建与验证时仍离线；3.5.111（402）、3.5.112（403）、3.5.113（404）、3.5.114（405）主 App 真机回归尚未执行，release/roadmap 中「五号机待补测」标注保持如实保留。夜间清单与脚本见 `tools/night-regression-3.5.114.md` / `.ps1`。

## 剩余项

- 五号机 `2020ba9a` 上线后按 `tools/night-regression-3.5.114.md` 补做 3.5.111/3.5.112/3.5.113/3.5.114 真机回归（前台服务 Home/息屏/通知停止/通知点击重连、诊断、真实 maccms 播放页投屏、接收端 1.0.1 标准 MKV/音频/停止投屏）并回填 release/roadmap。
- 旧版 `AgentOS 投屏` 1.0.0 对非规范封装 MKV 仍可能解析失败，建议升级 1.0.1；通用电视/盒子对 MKV、GENA、RenderingControl 与字幕的兼容待现场验证。
- 音频投屏目前接收端已验证（AVD M4A/MP3、X500 M4A）；主 App 捕获入口仍以视频页为主，音频页投屏入口未扩展。
- DASH 未支持（保持明确提示）；X500 真机接收端 1.0.1 UI 面板未截图（锁屏无法无人值守解锁）。