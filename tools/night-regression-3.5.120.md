# 3.5.120 夜间真机回归清单（五号机 `2020ba9a`）

> 目的：五号机上线后一次跑完 3.5.111~3.5.120 积累的主 App 真机回归，重点验收 3.5.120 LanPortal 共享文件夹音视频播放列表投屏连播（`/api/cast/status` 新增 `lastEnd/path/playlistIndex/currentKind/udn`；预览页远端自然 `completed` 后按顺序/列表循环/单曲循环/随机自动投同一设备下一项；最后一集/自动连播关闭/手动停止/低电/失败/中断不误触发；刷新恢复后继续；页面关闭不自动连播），并保留 3.5.119 完整遥控面板（暂停/继续/Seek/音量/静音/切换设备/刷新恢复）、3.5.118 共享文件投屏与图片、3.5.117 通知栏控制/低电保护、3.5.116 自动连播、3.5.115 DASH/字幕、3.5.114 前台服务回归。
> 设备离线时不要空等；上线后先执行 `tools/night-regression-3.5.120.ps1` 做安装/启动/采集，再按本清单逐项验收并回填 release 文档与 roadmap。

## 0. 前置与保留标注

- 设备：五号机 `2020ba9a`（`192.168.0.5:5555`）。`adb devices -l` 确认在线后再开始。
- 待验版本：3.5.111（402）~3.5.119（410）、3.5.120（411）。本版安装 `build-35120/app/outputs/apk/debug/app-debug.apk`（`192,007,451 B`，SHA-256 `b88b5fb772d9bfb6961710086ca4bec1dfa75342e409d03a3367a495ecea9797`）。
- 五号机在 3.5.111~3.5.119 发版时离线，对应 release/roadmap 中「五号机待补测」标注**保持原样，不得提前改为已验证**；只有本轮真机通过后才回填「五号机已验证（3.5.119 夜间回归）」。
- 接收端 1.0.4（GIF 动画 + 图片拟合切换，兼容 1.0.2 DASH/字幕与 1.0.3 图片格式）：`artifacts/castreceiver-1.0.4/AgentOS-CastReceiver-1.0.4.apk`（`6,937,789 B`，SHA-256 `9cb3d9307224a0603996472758a445f1b5c56d43933caf51b8616d09d0e9a479`，versionName 1.0.4 / versionCode 5，minSdk 21 兼容 Android 6/10）。五号机安装接收端（`adb -s 2020ba9a install -r ...`），打开「AgentOS 投屏」并保持投屏服务开启；若 X500 `ZSSWOR59U8TCSKNF` 在线，可作为第二接收端验证。Android 8 及以下 GIF 仅静态首帧属预期，GIF 动画需 Android 9+；通用电视需自行验证图片 MIME 与 RenderingControl 音量支持。
- 准备 PC 侧源站：在 `D:\work\virtual\artifacts\cast111-test` 执行 `python origin_server.py`（源站 `192.168.0.63:8766`，含 3.5.116 专属 `/mock-auto-mp4.html?ep=1`、`/mock-auto-hls.html?ep=1`、`/mock-auto-frame.html` 与 `/origin/auto/{mp4,hls}/...`，3 集各 3s 短媒体；3.5.117 新增 `/mock-auto-long.html?ep=1`（3 集各 80s 长片，iframe 暴露 `__agentosGoNext`/`__agentosNextState`，用于通知栏操作与低电长时播放测试，媒体 `/origin/cast-test.mp4?long=1..3`）；以及既有 `/mock-play.html`、`/mock-play-mp4.html`、`/mock-play-dash.html`、`/mock-play-dash-base.html`、`/mock-play-mkv.html`、`/mock-play-mkv-old.html`、`/mock-play-next.html`、`/mock-play-hls-real.html`、`/mock-play-flv.html`）。可选 `CAST_GENA_TIMEOUT=25 python mock_dmr.py`（`0.0.0.0:49170`）；本轮 3.5.116 在 AVD 中因 multicast/SSDP 限制自然播完改用真实接收端 1.0.2 验证。
- PC 防火墙/同网段确认：手机能访问 `http://192.168.0.63:8766/...`，PC 能访问手机代理 `http://<手机IP>:8170/`、回调 `http://<手机IP>:8180/`。
- 说明：五号机若为 Android 10（API 29）无 `POST_NOTIFICATIONS` 运行时权限，通知应直接可见；若设备为 Android 13+，首次投屏会弹通知权限请求，分别验证「允许」与「拒绝」。自动连播依赖接收端正确上报 `PLAYING`→`STOPPED`/`NO_MEDIA_PRESENT` 或 GENA `LastChange`；接收端的 `PlayerActivity` 保持前台，勿频繁切走（切走可能暂停在片尾不触发结束）。
- 证据目录：`D:\work\virtual\artifacts\night-3.5.117\`（脚本自动创建；以下截图均存此目录）。

## 1. 安装与启动自检（脚本自动完成）

```powershell
powershell -ExecutionPolicy Bypass -File D:\work\virtual\tools\night-regression-3.5.117.ps1
```

- [ ] `adb -s 2020ba9a install -r build-35119/app/outputs/apk/debug/app-debug.apk` 成功（如为 Android 10 出现外部来源确认页，按既有流程自动点掉；不要等待人工点击）。
- [ ] `dumpsys package com.agentos.vmprobe` 显示 `versionName=3.5.120`、`versionCode=411`；`dumpsys package com.agentos.vmprobe | Select-String FOREGROUND_SERVICE_MEDIA_PLAYBACK` 命中；APK manifest CastService `foregroundServiceType=0x00000002`（mediaPlayback）。
- [ ] `dumpsys package com.agentos.castreceiver` 显示 `versionName=1.0.4`、`versionCode=5`。
- [ ] 启动主 App 后等 8 秒，截图 `01-startup.png`，保存 `ui-01-startup.xml`、`logcat-01-startup.txt`、`dumpsys-services-01.txt`、`dumpsys-notification-01.txt`、`dumpsys-power-01.txt`、`dumpsys-wifi-01.txt`。
- [ ] logcat 出现 `dplayer-sync[startup]` 或 UI maccms 服务详情页出现「播放页投屏脚本」卡片（3.5.113/3.5.116 回归）。

## 2. 3.5.120 核心：LanPortal 共享文件夹音视频播放列表投屏连播（五号机待补验）

- 前置：五号机安装 3.5.120 / 411；`PORT=8086`；共享目录放同目录 3 集短媒体 `plt/ep1.mp4`、`plt/ep2.mp4`、`plt/ep3.mp4`（可用本机已有的 6s 或更短 MP4/MP3，确保单集自然播完时间足够 GENA 订阅），并保留 80s `demo-video.mp4`、20s `demo-audio20.wav`、`bad.jpg`。真实接收端 1.0.4 保持前台；手机/电脑浏览器打开 `http://<手机IP>:$PORT/files/preview?inline=1&path=plt%2Fep1.mp4`，确认出现同目录播放列表（ep1/ep2/ep3）、播放模式下拉 `#playMode`（顺序/列表循环/单曲循环/随机）与「播完自动播放下一项」`#autoNext`。
- [ ] **状态接口字段与 lastEnd**：投 `plt/ep1.mp4` 中 `GET /api/cast/status` 返回 `path=plt/ep1.mp4`、`playlistIndex=0`、`currentKind=video`、`udn=<当前设备UDN>`、`lastEnd=null`；自然播完后 30s 内 `owned=false`、`path=""`、`playlistIndex=-1`、`lastEnd={reason:"completed",at,title:"ep1.mp4",path:"plt/ep1.mp4"}`；再次 `POST /api/cast/start` 后 `lastEnd=null`。手动停止/低电/中断/失败分别核对 `reason=stopped/low_battery/interrupted/failed` 且 `title/path` 为当前项；`/api/cast/start` 传 `playlistIndex=1` 后 status 返回 1，非法/越界按 -1。
- [ ] **顺序模式 ep1→ep2→ep3 与最后一集停止**：勾选自动连播、`playMode=seq`，从 ep1 点开始投屏；ep1 在电视自然播完后，浏览器自动跳到 ep2 预览页并自动 `POST /api/cast/start`（同设备 UDN），面板出现，播放列表高亮 ep2、`#plCurPos` 第 2/3 个、本地预览源切到 ep2 且保持暂停、提示「已自动连播下一项：ep2.mp4」；ep2 播完自动 ep3（第 3/3）；ep3 播完后不跳转/不再新建投屏，面板隐藏并提示「投屏播放结束」，日志 `natural end detected ... pos=6000 dur=6000`、`session end kind=completed`，无额外 `lan cast start`。保存 `ui-playlist-e2e.json`、`01-seq-ep2-autonext.png`、`logcat-playlist-auto.txt`。
- [ ] **列表循环 ep3→ep1**：`playMode=list`，从 ep3 播放到自然结束 → 自动跳到 ep1（高亮、源、index=0、同设备），面板出现；随后手动停止，status `lastEnd.reason=stopped,path=plt/ep1.mp4,title=ep1.mp4`，不继续连播。保存 `02-list-loop-ep1.png`。
- [ ] **单曲循环重复当前项**：`playMode=one`，投 ep2；首遍播完后页面重载并再次投 ep2（`playlistIndex=1`、同设备、位置从头开始），不是切到 ep3；核对面板/本地暂停/自动连播仍开启。保存 `logcat-playlist-one.txt`。
- [ ] **随机不重复卡死**：`playMode=shuffle`，从 ep1 开始，ep1 播完跳到非 ep1 项且真正投屏；该项播完再跳到非当前项，不循环卡在原项/不无下一项空转。保存 `logcat-playlist-shuffle.txt`。
- [ ] **自动连播关闭播完即止**：取消勾选 `#autoNext`（`playMode=seq`），ep2 自然播完 → status `lastEnd.reason=completed`、页面停留 ep2、3s 后面板隐藏、提示「投屏播放结束」，无新投屏；刷新/切换后 `#autoNext` 保持未勾选。保存 `logcat-playlist-autooff.txt`。
- [ ] **手动停止/低电/中断/失败不误触发**：长片 `demo-video.mp4` 投屏中分别：①面板「停止投屏」→ `lastEnd.reason=stopped`、提示「已停止投屏，本地预览已恢复」、不自动连播；②模拟低电（`dumpsys battery unplug` + `set level 8` + `set status 3`）→ `lastEnd.reason=low_battery`、提示「低电量已停止投屏」、不自动连播，`dumpsys battery reset`；③`am force-stop com.agentos.castreceiver` → `lastEnd.reason=interrupted|failed`、提示「投屏中断/投屏失败」、不自动连播；④`bad.jpg` 失败 → `lastEnd.path=bad.jpg`、`reason=interrupted|failed`、面板隐藏+中文提示、不自动连播。保存 `logcat-playlist-noncompleted.txt`、`logcat-lowbattery-direct.txt`。
- [ ] **刷新恢复后继续等待自然结束**：投 ep1 后点面板「暂停」→ 整页刷新 → 面板自动恢复（暂停按钮「继续」、`playMode=seq`、`#autoNext` 勾选、进度/时长/当前项高亮 ep1）；点「继续」→ 自然播完后仍自动投 ep2（index=1）。截图 `03-refresh-restore.png`、保存 `logcat-playlist-refresh.txt`。
- [ ] **3.5.119 控制面板回归**：投 80s `demo-video.mp4`（可先本地播到约 3s）；面板进度条/`00:xx / 01:20`、暂停→「继续」、Seek 30000 保持、继续、音量±/静音开关、刷新恢复（含 `path/playlistIndex`）、切换设备保 `playlistIndex` 与进度、停止回退本地全部通过。截图 `04-control-panel-regression.png`。
- [ ] **限制说明核对**：页面关闭/离开后（或浏览器后台彻底冻结页面定时器时）不会自动连播下一项——这是当前纯页面轮询实现的设计限制；需保持预览页打开并处于可轮询状态。若手机浏览器切后台被厂商省电冻结，回到前台后若 `lastEnd` 仍在 30s 保留期内可恢复判断，超过 30s 则按普通结束处理。

## 3. 3.5.119 核心：LanPortal 投屏完整遥控面板 + 接收端 1.0.4 GIF 动画与图片拟合切换

- 前置：主 App 3.5.119 / 410 安装启动，LanPortal 共享目录放 80s MP4、20s WAV、`photo.jpg`、`animated.gif`（真实多帧 GIF，8 帧左右）、单帧 `photo.gif`、`photo.png`/`photo.webp`/`photo.bmp`、`bad.jpg`、`notes.txt`。接收端升至 1.0.4 / 5 并保持前台；Android 9+ 用于 GIF 动画，低版本仅验证静态首帧兜底。`PORT=8086`（示例），`curl -u agentos:<pwd>` 访问 `/api/cast/status` 与 `/api/cast/control`。
- [ ] **控制 API 基本动作**：直连投视频后 `curl -u agentos:<pwd> -X POST -d 'action=pause' http://127.0.0.1:$PORT/api/cast/control` → `ok:true`，status `state=PAUSED_PLAYBACK, paused=true, playing=false`；`action=resume` → `PLAYING`；`action=toggle` 两次自动在暂停/播放间切换；`action=pause` 后 `action=seek&posMs=30000` → `ok:true`，`positionMs=30000` 且 2~3s 内不回跳；`action=resume` 后位置从约 30s 继续。保存 `logcat-control-basic.txt`、`ctrl-basic.json`。
- [ ] **音量与静音**：`action=volume&delta=10` 或 `volume=30` → `ok:true`，status `volume/volumeKnown` 更新且接收端音量确实变化（或按设备返回）；`action=volume&volume=20` 成功；`action=mute&muted=1` → `muted=true`，`action=mute&muted=0` → `muted=false`，无 `muted` 参数再次调用应翻转；无 RenderingControl 的接收端返回 409 中文错误（记录设备型号并如实标注兼容性差异）。保存 `logcat-control-volume.txt`、`ctrl-volume.json`。
- [ ] **状态字段与错误**：`GET /api/cast/status` 含 `deviceName,paused,playing,positionMs,durationMs,canSeek,canPause,canVolume,volume,volumeKnown,muted,mime,image`；图片会话 `image=true, can*=false, volume=-1, volumeKnown=false`；图片 `action=pause` → 409「图片投屏不支持暂停/继续」，`action=seek` → 409「图片投屏不支持调整进度」；`action=unknown` → 400「不支持的控制动作，仅支持 pause/resume/toggle/seek/volume/mute」；直播源（若有）seek 应被拒。保存 `ctrl-errors.log`。
- [ ] **页面遥控面板（手机/电脑浏览器）**：视频预览页投屏后显示进度条+`00:xx / 01:20`、暂停/继续（文案随状态）、停止、音量−/静音/音量+（支持时）、切换设备；拖动进度条（移动端松手/桌面 change）提交 Seek 后进度与时间更新；点暂停/继续、音量±、静音/取消静音、停止均与 status 一致并显示中文提示；投屏中手动调用本地 `video.play()` 被拦截并提示「投屏中已暂停本地视频；停止投屏后可继续本地播放」，本地保持暂停；停止后提示「已停止投屏，本地预览已恢复」并自动恢复本地播放，原有字幕/快捷键/播放列表可用。保存 `60-video-panel.png`、`61-video-seek.png`、`62-video-stopped.png`、`logcat-ui-panel.txt`。
- [ ] **刷新恢复面板**：投屏中刷新预览页或新开同文件预览页 → 约 1~2s 内自动恢复投屏面板（含当前进度、时长、暂停/停止/音量/切换设备、本地暂停）；停止后刷新不再恢复。图片页刷新同样恢复状态/停止/切换设备。保存 `63-refresh-restored.png`。
- [ ] **切换设备**：面板「切换设备」选择另一台真实接收端或 Mock DMR → 旧设备停止、新设备从当前进度继续（日志 `switch` 与 `CastService` 新会话），提示「已切换到 …，从 00:xx 继续播放」，面板设备名/IP 更新；若只有一台设备，记录只有当前设备/其它设备的可用情况。切换后再次停止可清理会话。保存 `64-switched-device.png`、`logcat-switch.txt`。
- [ ] **图片页面板**：图片预览页投屏后仅显示状态/停止/切换设备（无进度条、暂停、音量）；刷新自动恢复，停止恢复；`photo.jpg` 正常显示。保存 `65-image-panel.png`。
- [ ] **接收端 1.0.4 GIF 动画**：投真实多帧 `animated.gif`（非单帧）→ 接收端日志 `image decoded animated=true`、`image loaded ... animated=true`；隔 0.5~1s 连续截图至少两帧不同（画面/颜色/帧号变化），确认循环播放；投单帧 `photo.gif` 日志 `animated=false` 静态显示属正常；若手头有 Android 8 及以下设备，补验 GIF 仅静态首帧不崩溃。保存 `66-gif-frame-a.png`、`67-gif-frame-b.png`、`logcat-gif.txt`。
- [ ] **接收端 1.0.4 图片拟合切换**：图片页按遥控器 OK/中心键 → OSD 显示「图片显示：裁切铺满 / 按遥控器 OK 键切换『适应屏幕 / 裁切铺满』」且画面放大裁切（`image fit mode=CENTER_CROP` 日志）；再按恢复「适应屏幕（FIT_CENTER）」完整显示；换一张图片应自动重置为适应屏幕；MENU/INFO/UP 只提示不切换，播放/暂停与方向键不暂停图片，BACK 两段退出。保存 `68-gif-crop-osd.png`、`69-gif-crop.png`、`logcat-fit.txt`。
- [ ] **格式回归与失败回退**：`photo.jpg`、`photo.png`、`photo.webp`、`photo.bmp`、`photo.gif`、`animated.gif` 均 `PLAYING` 且显示正确；`bad.jpg` → 接收端失败提示并回退 `STOPPED`，主端 `/api/cast/status` 最终 `active=false, owned=false, tokenValid=false`、`lastError=接收端已停止播放`（短暂过渡后可清空），页面中文提示/回退本地。保存 `70-image-bad.png`、`logcat-image-bad.txt`。
- [ ] **访问控制与 token 回归**：maccms 投屏（`SiteView` 播测试页投真实接收端/PC Mock）期间：`/api/cast/status` 返回 `owned=false, direct=false, canSeek/canPause/canVolume=false`；无 Basic 调 `/api/cast/control` → 401 HTML；Basic `action=pause` → 409「当前投屏会话不属于内网共享文件投屏，无法控制」；`/api/cast/stop` → 409「当前投屏不是内网共享文件会话，未停止」且原 maccms 会话保持 `PLAYING`；直连会话 `/castmedia/<token>/<file>`：HEAD 200 `Content-Length` 正确、`Range: bytes=0-99` → 206 100 B、错 token/换文件名 → 404、`..%2fnotes.txt` → 403、`start notes.txt` → 415；停止后 status `active=false, owned=false, tokenValid=false`。保存 `logcat-access.txt`、`token-range.bin`。
- [ ] **音频面板回归**：音频预览页投屏（`startMs=5000`）→ 暂停后 Seek `posMs=12000` 保持、继续后约 13s 继续；音量/静音按设备支持显示或提示；停止正常。保存 `71-audio-panel.png`、`logcat-audio-control.txt`。
- [ ] **既有回归**：3.5.118 共享文件投屏/互斥/低电、3.5.117 通知栏控制与低电、3.5.116 自动连播、3.5.115 DASH/字幕、3.5.114 前台服务按后续章节抽验；重点记录真实电视/盒子 RenderingControl 音量/静音兼容差异（页面隐藏或 409 提示是否符合预期），验收以状态/停止/暂停/Seek 为主。

## 4. 3.5.118 核心（回归）：LanPortal 共享文件夹预览一键 DLNA 投屏（视频/音频/图片）+ 接收端 1.0.4 图片投屏

- 前置：主 App 3.5.118 / 409 安装启动后，打开主 App 的 LanPortal 共享文件夹（HTTP 默认端口 `8086`，若被占用按界面显示为准；HTTP Basic 账号 `agentos` + App 内显示的口令）。在共享目录放入：80s MP4、20s WAV/MP3、`photo.jpg`、`photo.png`、`photo.webp`、`photo.bmp`、`photo.gif`、`bad.jpg`（非图片文本）、`notes.txt`。真实接收端 1.0.3 打开并保持前台/投屏服务开启；若测试机与接收端同机，先打开接收端主界面（Android 15 BAL 会拦截后台拉起 `PlayerActivity`）。记录端口：`PORT=8086`（示例）。
- [ ] **真机 Host 与设备发现**：浏览器（手机/电脑）登录 LanPortal 打开视频预览页 `/files/preview?inline=1&path=<80s mp4>`，页面出现「📺 投屏到电视」卡片；点「打开设备列表」3s 内列出局域网 TV/盒子（含「AgentOS 投屏」名称/IP）；若接收端未启动/不在同网段显示中文「未发现投屏设备…」提示；`curl -u agentos:<pwd> "http://127.0.0.1:$PORT/api/cast/devices?refresh=1"`（`adb forward tcp:$PORT tcp:$PORT` 后）返回 `name/ip/udn/model`。保存 `40-cast-card.png`、`logcat-cast-devices.txt`。
- [ ] **视频一键投屏（带起始进度）**：预览页把本地视频播放到约 5s，选真实接收端 1.0.4 点「开始投屏」→ 本地预览暂停；页面显示「正在投屏到 AgentOS 投屏（IP） · 缓冲中/正在播放 · 00:0x / 01:20」与停止按钮；电视进入全屏播放且从约 5s 开始；logcat 主 App `CastService: session start direct ... source=lanportal`、`DlnaSender: cast ok ... seekOk=true`，通知栏显示「正在投屏到 …」且**无「下一集」动作**，`dumpsys activity services com.agentos.vmprobe` 的 `CastService` 仍为 FGS mediaPlayback；无 8170 代理监听（直连模式）。保存 `41-video-casting-page.png`、`42-tv-video-casting.png`、`dumpsys-notif-direct.txt`、`logcat-video-direct.txt`。
- [ ] **页面停止与 token 失效**：点页面「停止投屏」→ 电视停止并回到接收端界面，页面提示「已停止投屏，本地预览已恢复」；`/api/cast/status` 返回 `active:false,owned:false,direct:false,tokenValid:false`；原 `http://<手机IP>:$PORT/castmedia/<token>/<file>` 返回 404；通知消失、无残留 FGS。保存 `43-video-stopped.png`、`logcat-stop-direct.txt`。
- [ ] **音频页投屏**：打开音频预览页（`/files/preview?inline=1&path=<音频>`）出现同一投屏卡片；播放到约 2s 点开始投屏 → 接收端音频播放并从约 2s 开始（`Seek`/`seekOk=true`）；自然播完后 `CastService: natural end ... direct=true` → `session end kind=completed`，不触发自动连播、无「下一集」；页面显示结束/可重新投屏。保存 `44-audio-casting.png`、`logcat-audio-direct.txt`。
- [ ] **图片页投屏（接收端 1.0.3）**：图片预览页显示图片及「投屏到电视」卡片和「需 AgentOS 投屏 1.0.3+ 或支持图片的 DLNA 设备」提示；选上次设备投 `photo.jpg` → 电视黑底全屏居中完整显示、页面「正在投屏到 … · 正在播放」；依次验证 PNG/WebP/BMP/GIF（GIF 静态首帧属已知限制）；保存 `45-image-jpeg-tv.png`、`46-image-webp-tv.png`、`47-image-casting-page.png`。
- [ ] **错误图片 URL/内容**：投 `bad.jpg` → 接收端 Toast「图片加载失败：…」并回退 `STOPPED`（接收端界面显示「连接异常」），主 App 会话收到 STOPPED 以 `interrupted` 结束并清理 token；页面给出中文失败/结束提示。保存 `48-image-bad-toast.png`、`logcat-image-bad.txt`。
- [ ] **token 访问控制与 Range**：用首页拿到的 token 验证：无 token `/castmedia//x` 或错 token 32 个 0 → 404；有效 token 换其它文件名 → 404；`--path-as-is .../castmedia/<token>/../other.wav` → 403；HEAD → 200 `Content-Type/Content-Length/Accept-Ranges`；`Range: bytes=0-99` → 206 100 B。`/api/cast/start` 传 `../x.mp4` → 400「路径不允许」，`notes.txt` → 415 中文提示，未 Basic 认证 `/api/cast/*` → 401；验证客户端不能传任意 location/url（接口不接受这些字段）。保存 `logcat-token.txt`、`token-range.bin`。
- [ ] **maccms 互斥**：先用 maccms 播放页向真实接收端/PC Mock 发起投屏，再在 LanPortal 预览页点开始投屏 → 页面显示 409「已有投屏会话进行中，请先停止当前投屏」，原 maccms 投屏不受影响；反向先开共享文件投屏再从 maccms 面板投屏 → 提示已有投屏会话；共享文件投屏中点 `/api/cast/stop` 正常，maccms 会话占用时调 `/api/cast/stop` → 409「当前投屏不是内网共享文件会话，未停止」。保存 `logcat-cast-conflict.txt`。
- [ ] **低电联动（直连模式）**：共享文件投屏中模拟 `dumpsys battery unplug` + `set level 8/9` + `set status 3` → 投屏立即停止、token 失效、通知清除、接收端收到 Stop；低电期间新建投屏返回 409「低电量保护中…」中文提示；`dumpsys battery set level 50`（或充电）后不自动恢复，手动重投成功；结束 `dumpsys battery reset`。保存 `logcat-direct-lowbattery.txt`、`dumpsys-after-lowbattery-direct.txt`。
- [ ] **手机/电脑双端 UI 与设备记忆**：分别用手机浏览器与电脑浏览器完成一次视频投屏（`localStorage` 记住上次设备，第二次打开设备列表默认选中并标注上次设备）；刷新页面后仍能记住；无痕窗口首次无记忆正常显示；切换设备后更新记忆。保存 `49-mobile-ui.png`、`50-desktop-ui.png`。
- [ ] **真实电视/盒子兼容记录**：若在线有非 AgentOS 接收端（如 X500 安装 1.0.3 或通用电视），记录品牌/型号、视频与音频是否可播、图片格式支持情况（通用 DLNA 设备可能不支持图片或仅支持 JPEG/PNG）；失败场景记录中文提示。保存 `51-tv-compat.txt`。

## 5. 3.5.117 核心（回归）：通知栏控制与低电保护联动

- [ ] **通知栏三动作与进度刷新**：打开 `/mock-auto-long.html?ep=1` 投真实接收端。下拉通知栏展开：标题「正在投屏到 <设备>」、正文「正在播放 · 00:xx / 01:20 · 代理 :8170」、动作 `[暂停]`、`[下一集]`、`[停止投屏]`；等 10s 观察正文进度文本刷新（`00:xx / 01:20` 递增）。保存 `dumpsys-notif-playing.txt`、`22-notif-playing.png`、`22b-notif-expanded.png`。
- [ ] **通知栏暂停/继续（真实点击）**：点通知栏「暂停」→ logcat `CastService: notification pause/resume requested state=PLAYING`、接收端 `Pause`、通知正文「已暂停 · 00:xx / 01:20」且动作变 `[继续]`；再点「继续」→ `notification pause/resume requested state=PAUSED_PLAYBACK`、接收端恢复 `PLAYING`、通知动作恢复 `[暂停]`、面板状态同步刷新。保存 `23-notif-paused.png`、`24-notif-resumed.png`、`logcat-notif-pause-resume.txt`、`dumpsys-notif-paused.txt`、`dumpsys-notif-resumed.txt`。
- [ ] **通知栏下一集**：在第 2 集播放中从通知栏点「下一集」→ `CastService: notification next requested` → `SiteView: manual next requested source=notification` → `manual next play_ok` → `CastService: switchMedia` → 接收端旧会话 `Stop` 后新一集 `SetAVTransportURI/Play`；进入最后一集后通知动作自动只剩 `[暂停]`、`[停止投屏]`（隐藏「下一集」），面板按钮禁用。保存 `logcat-notif-next.txt`、`25-notif-next-ep.png`、`dumpsys-notif-last-ep.txt`。
- [ ] **通知栏停止投屏**：通知栏点「停止投屏」→ `notification stop requested` → `session end kind=notification ... reason=投屏已在通知栏停止，回到本地播放`；接收端收到 `Stop`，`dumpsys notification` 无投屏通知、`/proc/net/tcp` 无 8170 监听、`dumpsys power` 显示 `agentos:cast` WakeLock `REL`、`dumpsys wifi` 无 `WifiLock{agentos:cast}`，UI 回到本地并保留进度。保存 `logcat-notif-stop.txt`、`26-notif-stopped.png`。
- [ ] **点击通知回播放页**：投屏中按 Home 到桌面（`dumpsys activity activities` 顶部为 `NexusLauncherActivity`），展开通知点正文 → `topResumedActivity=com.agentos.vmprobe/.SiteView`，面板重连当前会话与进度，投屏不中断；日志见 `START u0 ... SiteView`。保存 `logcat-notif-content-click.txt`、`27-notif-content-click.png`、`dumpsys-activities-click.txt`。
- [ ] **FGS mediaPlayback 类型**：投屏中 `dumpsys activity services com.agentos.vmprobe` 的 `CastService` 显示 `isForeground=true foregroundId=1002 types=0x00000002`（Android 14+ 必需），保存 `dumpsys-svc-mediaPlayback.txt`；Android 13+ 分别验证通知权限「允许」（通知可见、可操作）与「拒绝」（投屏仍可进行，通知不可见时面板控制与前台服务不崩溃，权限 UI 与提示符合预期）。
- [ ] **低电触发自动停止投屏（真机页面流程）**：投 `/mock-auto-long.html?ep=1` 真实接收端并播放到第 2/3 集 >30s，记录进度；模拟低电：`adb -s 2020ba9a shell dumpsys battery unplug`、`set level 8`、`set status 3`（低于阈值 20 且未充电；若 `PowerGuard` 需要 `status 3` 才触发，按 AVD 经验执行）。期待：`MainActivity` 低电日志含「低电保护」与 `CastService` `low-battery` 停止，`CastService: session end kind=low_battery ... reason=低电量已停止投屏，已回到本地播放`；接收端收到 `Stop`；通知消失、8170 端口关闭、`agentos:cast` WakeLock `REL`、WifiLock 移除；弹「低电量已停止投屏 / 低电量已停止投屏，已回到本地播放。充电或电量恢复后可手动重新投屏。」，关闭后本地播放恢复到投屏前进度；不自动恢复投屏。保存 `logcat-lowbattery-trigger.txt`、`28-lowbattery-dialog.png`、`28b-lowbattery-ended.png`、`dumpsys-after-lowbattery.txt`。
- [ ] **低电期间禁止新建投屏**：保持低电未充电，打开任意可投屏页点「投屏」→ 选设备 → 弹「低电保护中 / 当前电量低于保护阈值且未充电，已禁止新建投屏。请先充电或等电量恢复后再手动投屏。」或 toast「低电保护中，已禁止新建投屏」，日志 `SiteView: cast blocked: low battery protection`；无 CastService 启动、无通知、无代理端口。保存 `logcat-lowbattery-block.txt`、`29-lowbattery-blocked.png`。
- [ ] **充电/恢复后不自动恢复、可手动重投**：`dumpsys battery set level 50`、`set status 3`（或 `set status 2` 充电）等 3~5s，确认无 CastService 自动启动/无通知（不自动恢复投屏）；随后手动点「投屏」→「投上次设备」成功 `CastService: service create` / `session start ... proxyPort=8170`；测试完 `dumpsys battery reset` 并检查电量。保存 `logcat-recovered-manual-cast.txt`、`30-recovered-manual-cast.png`。
- [ ] **低电保护不阻断停服**：低电触发时如 rootfs 服务在运行，确认原有低电停服流程继续执行（不被 CastService 前台服务阻断），CastService 也一并停止；保存 `logcat-lowbattery-services.txt`、`dumpsys-svc-after-lowbattery.txt`。
- [ ] **通知栏「下一集」不可用提示**：在无下一集页面/过渡中触发通知栏下一集（若 UI 未隐藏动作或通过面板触发）应提示「当前没有下一集或正在切换」/「当前没有下一集，已停止投屏并回到本地播放」类中文提示，不崩溃、不空转。保存 `logcat-next-unavailable.txt`。

## 6. 3.5.116 核心（回归）：投屏自然播完自动连播下一集（真实接收端 1.0.3）

- [ ] **默认开与持久化**：安装后首次投屏（未写过 `cast_prefs`）打开面板，CheckBox「播完自动连播下一集」默认勾选，状态显示「· 自动连播下一集」；取消勾选后 `run-as com.agentos.vmprobe cat shared_prefs/cast_prefs.xml` 含 `<boolean name="autoNext" value="false" />`，日志 `SiteView: cast auto-next pref=false`；重开面板仍为未勾选；再勾选恢复 `true`。保存 `02-panel-autonext.png`、`cast-prefs.txt`。
- [ ] **MP4 三集全链路**：打开 `/mock-auto-mp4.html?ep=1`（页面底部 `#dbg` 显示收到的 `mac-player` 消息）投真实接收端 1.0.2。三集各 3s，期待日志：ep1 `CastService: natural end detected gen=1 autoNext=true pos=3000 dur=3000` → `auto-next requested gen=2` → `SiteView: auto-next request gen=2 casting=true` → `auto-next media ready gen=2` → `switchMedia gen=3 ... autoNext=true` → 接收端 `SetAVTransportURI/Play` ep2；ep2 同链条 gen=3→4→5 投 ep3；ep3 播完 `auto-next requested gen=6` → 立即 `auto-next failed: 当前已是最后一集或没有下一集，已停止投屏并回到本地播放` → `session end kind=auto_next_end`；页面停留 ep3、`#dbg` 见 `next_fail nonext`、对话框「投屏已结束 / 当前已是最后一集或没有下一集，已停止投屏并回到本地播放 / 已切回本地播放。」；源站日志捕获 ep1/ep2/ep3。保存 `logcat-mp4-auto.txt`、`03-mp4-ep1.png`、`04-mp4-ep2-playing.png`、`05-mp4-last-ended.png`、`origin.log`。
- [ ] **HLS 三集全链路**：打开 `/mock-auto-hls.html?ep=1` 投真实接收端，重复上述链条 ep1→ep2→ep3 自动连播，面板显示「正在播放 · 自动连播下一集 · 手机代理 :8170」与 `00:0x / 00:03`，第三集 `next_fail nonext` 停止回退本地。保存 `logcat-hls-auto.txt`、`06-hls-auto-panel.png`、`07-hls-ended.png`。
- [ ] **开关关闭自然播完**：取消勾选后打开 `/mock-auto-mp4.html?ep=1` 投真实接收端；日志 `natural end detected ... autoNext=false pos=3000 dur=3000` → `session end kind=completed ... reason=播放结束，已停止投屏，回到本地播放`，无 `auto-next requested`，页面停留 ep1、无对话框。保存 `logcat-toggle-off.txt`、`08-toggle-off.png`。
- [ ] **手动停止绝不触发**：长片 `/mock-play-mp4.html` 投屏中点面板「停止」（开关开与关各一次）：仅 `session end kind=manual ... reason=已停止投屏，回到本地播放`，无 `auto-next`，返回本地播放就绪（时长 80s）。保存 `logcat-manual-stop-on.txt`、`logcat-manual-stop-off.txt`。
- [ ] **远端提前停止不误触发**：长片投屏中用主机 `adb shell am broadcast`/SOAP `Stop`（或接收端「停止投屏」）提前停止接收端（未接近片尾）：日志 `GENA event state=STOPPED` → `cast session failed: 接收端已停止播放` → `session end kind=interrupted ... reason=接收端已停止播放`，无 auto-next，UI「投屏中断」并保留进度。保存 `logcat-remote-early-stop.txt`、`09-remote-early-stop.png`。
- [ ] **最后一集/无下一集明确提示**：第三集 `next_fail nonext` 与 `mode=hang` 两种均出现中文「当前已是最后一集或没有下一集，已停止投屏并回到本地播放」对话框并停止投屏，不无限重试。保存 `10-last-episode-dialog.png`。
- [ ] **`__agentosGoNext` 无回调超时兜底**：打开 `/mock-auto-mp4.html?ep=1&mode=hang` 投真实接收端；ep1 自然结束后脚本不回消息，约 7s 后 `auto-next failed: 当前已是最后一集或没有下一集，已停止投屏并回到本地播放` → `session end kind=auto_next_end`，页面不卡住。保存 `logcat-hang-timeout.txt`、`11-hang-timeout.png`。
- [ ] **页面无接口兜底（nofn）**：`/mock-play-dash.html`（11s）或 `/mock-play-mkv.html`（12s）自然播完，触发自动请求但页面无 `__agentosGoNext` → `auto-next failed: 当前页面播放器不支持自动连播（nofn），已停止投屏并回到本地播放` → `session end kind=auto_next_end`。保存 `logcat-nofn.txt`。
- [ ] **面板与通知栏「下一集」（3.5.117 已用长片补验，五号机复测）**：打开 `/mock-auto-long.html?ep=1` 投真实接收端，先点面板「下一集」→ 日志 `SiteView: manual next requested source=panel`、`manual next play_ok`、`CastService: switchMedia`，接收端 `Stop` 旧会话后 `SetAVTransportURI/Play` 新一集、页面到第 2 集；再从通知栏点「下一集」→ `CastService: notification next requested` + `source=notification` 同样换集；到第 3 集（最后一集）面板按钮禁用、通知栏「下一集」隐藏只剩「暂停/停止投屏」。保存 `12-manual-next-panel.png`、`12b-manual-next-notif.png`、`12c-last-ep-panel.png`、`dumpsys-notif-last-ep.txt`。

## 7. 3.5.115 DASH 与接收端 1.0.2：DASH/字幕/音轨、TV UI、标准 MKV、停止投屏（回归）

- [ ] **DASH（.mpd）经主 App 代理 + 真实接收端 1.0.2**：打开 `/mock-play-dash.html` 点「投屏」→ 兼容提示应含「需 AgentOS 投屏 1.0.2+」与「通用电视/盒子对 DASH 支持不一」，确认后选真实接收端。发送端日志 `CastProxy ... session ... created kind=dash`、`mpd ok bytes=... refs=... templates=2 bases=0`；接收端日志 `DashMediaSource`、中文音轨 id=1、中文字幕 id=3、`PLAYING dur=11000`、`active cues=2`、22sp 字幕可见、自然 `STOPPED` 无 `playback error` / `ParserException` / `Invalid NAL length`（注意：自然结束后会走 3.5.116 自动连播兜底，页面无 `__agentosGoNext` 应提示 `nofn` 并回退本地，属预期）。保存 `logcat-dash.txt`、`logcat-receiver-dash.txt`、`13-dash-subtitle.png`、`13b-dash-ended.png`。
- [ ] **DASH BaseURL/SegmentList + mock DMR 控制**：打开 `/mock-play-dash-base.html` 投 `PC-Mock-DMR`，日志 `mpd ok ... templates=0 bases>=1`（保留 query）；mock 面板 7 按钮、暂停/继续/Seek/Stop 生效，代理 Range/206 与无 token 403 符合预期。保存 `logcat-dash-base.txt`、`14-dash-mock.png`。
- [ ] 接收端 1.0.2 首屏「就绪 / 局域网地址: <手机IP>:49152 / 投屏服务 已开启」；投屏中显示发送端 IP 与状态；保存 `15-receiver-home.png`、`16-receiver-playing.png`。
- [ ] **标准 MKV 经主 App 代理**：`/mock-play-mkv.html` 兼容提示确认后选真实接收端 → `ProgressiveMediaSource`、`PLAYING dur=12000`、自然播完 `STOPPED`；无 `playback error`；3.5.116 下自动连播 `nofn` 提示后清理。截图 `17-mkv-playing.png`、`17b-mkv-ended.png`，保存 `logcat-mkv.txt`、`logcat-receiver-mkv.txt`。
- [ ] **旧重封装 MKV 记录**：`/mock-play-mkv-old.html` 只记录结果（若失败记录 `Invalid integer size` / `No valid varint length mask found`，不作为通过项）。
- [ ] **接收端「停止投屏」按钮**：投屏中点接收端「停止投屏」→ 主 App `session end kind=interrupted ... reason=接收端已停止播放`，代理端口关闭、通知消失、本地恢复；3.5.116 下不得触发自动连播。截图 `18-receiver-stop.png`，保存 `logcat-receiver-stop.txt`。
- [ ] **音频投屏（接收端能力）**：接收端 1.0.2 支持 M4A/MP3/AAC/OGG/FLAC/WAV 与封面；若有音频 DLNA 发送端可选验，否则如实记录「继承接收端仓验证，五号机未复测」。
- [ ] **暂停/继续/Seek/音量/静音**：对真实接收端重复基本控制并保存 logcat/截图。

## 8. 3.5.114 投屏前台服务：通知、Home/后台、息屏存活与停止（回归）

- [ ] 面板可见 7 个按钮（暂停/停止/换设备/音量−/静音/音量+/诊断）+ 3.5.116 新增的「下一集」与 CheckBox「播完自动连播下一集」；状态含「正在播放 · 手机代理 :8170 · 实时事件/1.5s 轮询」。截图 `19-casting-panel.png`。
- [ ] 下拉通知栏常驻通知标题「正在投屏到 <设备名>」、正文含状态/进度/`· 代理 :端口`、动作「停止投屏」；`dumpsys activity services com.agentos.vmprobe` 含 `CastService` 且 `isForeground=true foregroundId=1002`；保存 `dumpsys-svc-casting.txt`、`dumpsys-notif-casting.txt`。
- [ ] Home 进后台 15s：mock/源站日志持续，`dumpsys-svc-home.txt` 仍 `isForeground=true`；息屏 20~25s：`dumpsys power` 有 `agentos:cast` PARTIAL_WAKE_LOCK、`dumpsys wifi` 有 `WifiLock{agentos:cast type=1}`；唤醒返回面板自动重连进度。保存 `dumpsys-power-lock.txt`、`dumpsys-wifi-lock.txt`、`dumpsys-svc-lock.txt`、`05-return-reconnect.png`。
- [ ] 通知栏「停止投屏」→ `session end kind=notification`，mock 收到 `Stop`，端口关闭、通知消失、本地恢复；面板停止见 3.5.116 核心；退出播放页 `✕` → `session end kind=navigation ... reason=离开播放页`，端口关闭，无「投屏中断」弹窗。保存 `logcat-notif-stop.txt`、`logcat-exit.txt`。
- [ ] 诊断：面板「诊断」弹「投屏诊断（3.5.119）」，活动会话与空闲态各截一次；「复制」→ Toast「诊断信息已复制」，粘贴校验完整。保存 `20-diagnostic.png`、`ui-20-diag.xml`。

## 9. 3.5.113 回归：DplayerSync 3.5.116 与真实 maccms 站

- [ ] maccms 服务详情页（8091）「播放页投屏脚本」卡片：模板目标 `agentos-dplayer:3.5.116`、54,303 B、哈希 `65f778e2...`；对旧站点显示「可更新」，点「立即同步」后变「已是最新」，提供备份与回滚；`DplayerSyncTest` 或在设备上直接确认 `dplayer.html` 已替换。保存 `21-dplayer-sync.png`。
- [ ] 真实 maccms 播放页投屏 HLS/MP4 起播；新版 dplayer 注入后 `__agentosGoNext`/`__agentosNextState` 可调用；自动连播在真实 maccms 播放页验证（如播放列表有下一集，播完自动切下一集；最后一集提示停止回退本地）。保存 `logcat-real-site-autonext.txt`。
- [ ] 上次设备记忆：弹层「★ 上次使用 · <设备>」置顶默认选中、「投上次设备」、离线显示「上次设备离线」；切换设备保留进度。
- [ ] 失败回退：源站 500 或不可达时弹「投屏中断」，保留本地进度；GENE 方言 `CAST_GENA_DIALECT=weird` 显示「实时事件」，`CAST_NO_EVENT_SUB=1` / `CAST_GENA_REJECT=1` 回落「1.5s 轮询」投屏不断。
- [ ] 3.5.115 格式回归：HLS 真实源（`/mock-play-hls-real.html`）/ MP4 / FLV（`/mock-play-flv.html`）/ 标准 MKV 经代理投真实接收端 1.0.2 均 `PLAYING` 无错误并记录 `HlsMediaSource` / `ProgressiveMediaSource`、`GENA PLAYING dur=...` 与 `STOPPED`。注意 3.5.116 下长片自然播完会进入自动连播请求（页面无接口则 `nofn` 提示并回退本地），属预期；如需只验证播放，可在播完前手动停止。

## 10. 证据落盘与收尾

- [ ] `artifacts/night-3.5.120/` 包含：`01-startup.png` ~ `30-recovered-manual-cast.png`、`ui-*.xml`、`logcat-*.txt`、`origin.log`、`dmr.log`（如有）、`device-info.txt`、`dumpsys-*.txt`、`cast-prefs.txt`。
- [ ] 回填 `tools/release-3.5.111.md`~`tools/release-3.5.120.md`、`README.md`、`tools/roadmap-remaining.md`：把五号机待补测改为实际结果；如失败，如实记录失败项与日志路径，不伪造通过。
- [ ] 提交文档更新并推送；不改动已发布 tag `v3.5.116`/`v3.5.117`/`v3.5.118`/`v3.5.119` 与对应代码提交 `fe8b73b`/`f79a4d2`/`010f34f`/待回填。

## 附：常用采集命令

```powershell
$adb = 'D:\android\sdk\platform-tools\adb.exe'; $dev = '2020ba9a'
& $adb -s $dev shell dumpsys package com.agentos.vmprobe | Select-String 'versionName=|versionCode='
& $adb -s $dev shell run-as com.agentos.vmprobe cat shared_prefs/cast_prefs.xml
& $adb -s $dev shell dumpsys activity services com.agentos.vmprobe | Select-String 'CastService|isForeground|foregroundId'
& $adb -s $dev shell dumpsys power | Select-String 'mWakefulness|agentos:cast|PARTIAL_WAKE_LOCK'
& $adb -s $dev shell 'cat /proc/net/tcp' | Select-String 'EA1F'
& $adb -s $dev shell screencap -p /sdcard/s.png; & $adb -s $dev pull /sdcard/s.png .\shot.png
& $adb -s $dev logcat -d -v time | Select-String 'CastService|CastProxy|DlnaSender|SiteView|CastReceiver|auto-next|natural end'
```
