# 3.5.118 夜间真机回归清单（五号机 `2020ba9a`）

> 目的：五号机上线后一次跑完 3.5.111~3.5.118 积累的主 App 真机回归，重点验收 3.5.118 LanPortal 共享文件夹媒体预览页一键 DLNA 投屏（视频/音频/图片、`LanCastBridge` + `/api/cast/*` + `/castmedia` token 直连 + `MainActivity` 真机 Host）与接收端 1.0.3 图片投屏，并保留 3.5.117 通知栏控制/低电保护联动、3.5.116 自动连播、3.5.115 DASH/接收端 1.0.2、3.5.114 前台服务回归。
> 设备离线时不要空等；上线后先执行 `tools/night-regression-3.5.118.ps1` 做安装/启动/采集，再按本清单逐项验收并回填 release 文档与 roadmap。

## 0. 前置与保留标注

- 设备：五号机 `2020ba9a`（`192.168.0.5:5555`）。`adb devices -l` 确认在线后再开始。
- 待验版本：3.5.111（402）~3.5.117（408）、3.5.118（409）。本版安装 `build-35118/app/outputs/apk/debug/app-debug.apk`（`191,991,063 B`，SHA-256 `d574a59163fe8fafb681e9ff0b397905931d9882f9a6747376b27f41914cdcb8`）。
- 五号机在 3.5.111~3.5.118 发版时离线，对应 release/roadmap 中「五号机待补测」标注**保持原样，不得提前改为已验证**；只有本轮真机通过后才回填「五号机已验证（3.5.118 夜间回归）」。
- 接收端 1.0.3（图片投屏，兼容 1.0.2 的 DASH/字幕/音频）：`artifacts/castreceiver-1.0.3/AgentOS-CastReceiver-1.0.3.apk`（`6,934,925 B`，SHA-256 `a9dc349c754c6b74d7cac872e8ec04e84e7e97b9a2d2ef8c6dd87a19399cf35e`，versionName 1.0.3 / versionCode 4，minSdk 21 兼容 Android 6/10）。五号机安装接收端（`adb -s 2020ba9a install -r ...`），打开「AgentOS 投屏」并保持投屏服务开启；若 X500 `ZSSWOR59U8TCSKNF` 在线，可作为第二接收端验证。旧版 1.0.2 不支持图片投屏，图片用例需 1.0.3+，通用电视需自行验证图片 MIME 支持。
- 准备 PC 侧源站：在 `D:\work\virtual\artifacts\cast111-test` 执行 `python origin_server.py`（源站 `192.168.0.63:8766`，含 3.5.116 专属 `/mock-auto-mp4.html?ep=1`、`/mock-auto-hls.html?ep=1`、`/mock-auto-frame.html` 与 `/origin/auto/{mp4,hls}/...`，3 集各 3s 短媒体；3.5.117 新增 `/mock-auto-long.html?ep=1`（3 集各 80s 长片，iframe 暴露 `__agentosGoNext`/`__agentosNextState`，用于通知栏操作与低电长时播放测试，媒体 `/origin/cast-test.mp4?long=1..3`）；以及既有 `/mock-play.html`、`/mock-play-mp4.html`、`/mock-play-dash.html`、`/mock-play-dash-base.html`、`/mock-play-mkv.html`、`/mock-play-mkv-old.html`、`/mock-play-next.html`、`/mock-play-hls-real.html`、`/mock-play-flv.html`）。可选 `CAST_GENA_TIMEOUT=25 python mock_dmr.py`（`0.0.0.0:49170`）；本轮 3.5.116 在 AVD 中因 multicast/SSDP 限制自然播完改用真实接收端 1.0.2 验证。
- PC 防火墙/同网段确认：手机能访问 `http://192.168.0.63:8766/...`，PC 能访问手机代理 `http://<手机IP>:8170/`、回调 `http://<手机IP>:8180/`。
- 说明：五号机若为 Android 10（API 29）无 `POST_NOTIFICATIONS` 运行时权限，通知应直接可见；若设备为 Android 13+，首次投屏会弹通知权限请求，分别验证「允许」与「拒绝」。自动连播依赖接收端正确上报 `PLAYING`→`STOPPED`/`NO_MEDIA_PRESENT` 或 GENA `LastChange`；接收端的 `PlayerActivity` 保持前台，勿频繁切走（切走可能暂停在片尾不触发结束）。
- 证据目录：`D:\work\virtual\artifacts\night-3.5.117\`（脚本自动创建；以下截图均存此目录）。

## 1. 安装与启动自检（脚本自动完成）

```powershell
powershell -ExecutionPolicy Bypass -File D:\work\virtual\tools\night-regression-3.5.117.ps1
```

- [ ] `adb -s 2020ba9a install -r build-35118/app/outputs/apk/debug/app-debug.apk` 成功（如为 Android 10 出现外部来源确认页，按既有流程自动点掉；不要等待人工点击）。
- [ ] `dumpsys package com.agentos.vmprobe` 显示 `versionName=3.5.118`、`versionCode=409`；`dumpsys package com.agentos.vmprobe | Select-String FOREGROUND_SERVICE_MEDIA_PLAYBACK` 命中；APK manifest CastService `foregroundServiceType=0x00000002`（mediaPlayback）。
- [ ] `dumpsys package com.agentos.castreceiver` 显示 `versionName=1.0.3`、`versionCode=4`。
- [ ] 启动主 App 后等 8 秒，截图 `01-startup.png`，保存 `ui-01-startup.xml`、`logcat-01-startup.txt`、`dumpsys-services-01.txt`、`dumpsys-notification-01.txt`、`dumpsys-power-01.txt`、`dumpsys-wifi-01.txt`。
- [ ] logcat 出现 `dplayer-sync[startup]` 或 UI maccms 服务详情页出现「播放页投屏脚本」卡片（3.5.113/3.5.116 回归）。

## 2. 3.5.118 核心：LanPortal 共享文件夹预览一键 DLNA 投屏（视频/音频/图片）+ 接收端 1.0.3 图片投屏

- 前置：主 App 3.5.118 / 409 安装启动后，打开主 App 的 LanPortal 共享文件夹（HTTP 默认端口 `8086`，若被占用按界面显示为准；HTTP Basic 账号 `agentos` + App 内显示的口令）。在共享目录放入：80s MP4、20s WAV/MP3、`photo.jpg`、`photo.png`、`photo.webp`、`photo.bmp`、`photo.gif`、`bad.jpg`（非图片文本）、`notes.txt`。真实接收端 1.0.3 打开并保持前台/投屏服务开启；若测试机与接收端同机，先打开接收端主界面（Android 15 BAL 会拦截后台拉起 `PlayerActivity`）。记录端口：`PORT=8086`（示例）。
- [ ] **真机 Host 与设备发现**：浏览器（手机/电脑）登录 LanPortal 打开视频预览页 `/files/preview?inline=1&path=<80s mp4>`，页面出现「📺 投屏到电视」卡片；点「打开设备列表」3s 内列出局域网 TV/盒子（含「AgentOS 投屏」名称/IP）；若接收端未启动/不在同网段显示中文「未发现投屏设备…」提示；`curl -u agentos:<pwd> "http://127.0.0.1:$PORT/api/cast/devices?refresh=1"`（`adb forward tcp:$PORT tcp:$PORT` 后）返回 `name/ip/udn/model`。保存 `40-cast-card.png`、`logcat-cast-devices.txt`。
- [ ] **视频一键投屏（带起始进度）**：预览页把本地视频播放到约 5s，选真实接收端 1.0.3 点「开始投屏」→ 本地预览暂停；页面显示「正在投屏到 AgentOS 投屏（IP） · 缓冲中/正在播放 · 00:0x / 01:20」与停止按钮；电视进入全屏播放且从约 5s 开始；logcat 主 App `CastService: session start direct ... source=lanportal`、`DlnaSender: cast ok ... seekOk=true`，通知栏显示「正在投屏到 …」且**无「下一集」动作**，`dumpsys activity services com.agentos.vmprobe` 的 `CastService` 仍为 FGS mediaPlayback；无 8170 代理监听（直连模式）。保存 `41-video-casting-page.png`、`42-tv-video-casting.png`、`dumpsys-notif-direct.txt`、`logcat-video-direct.txt`。
- [ ] **页面停止与 token 失效**：点页面「停止投屏」→ 电视停止并回到接收端界面，页面提示「已停止投屏，本地预览已恢复」；`/api/cast/status` 返回 `active:false,owned:false,direct:false,tokenValid:false`；原 `http://<手机IP>:$PORT/castmedia/<token>/<file>` 返回 404；通知消失、无残留 FGS。保存 `43-video-stopped.png`、`logcat-stop-direct.txt`。
- [ ] **音频页投屏**：打开音频预览页（`/files/preview?inline=1&path=<音频>`）出现同一投屏卡片；播放到约 2s 点开始投屏 → 接收端音频播放并从约 2s 开始（`Seek`/`seekOk=true`）；自然播完后 `CastService: natural end ... direct=true` → `session end kind=completed`，不触发自动连播、无「下一集」；页面显示结束/可重新投屏。保存 `44-audio-casting.png`、`logcat-audio-direct.txt`。
- [ ] **图片页投屏（接收端 1.0.3）**：图片预览页显示图片及「投屏到电视」卡片和「需 AgentOS 投屏 1.0.3+ 或支持图片的 DLNA 设备」提示；选上次设备投 `photo.jpg` → 电视黑底全屏居中完整显示、页面「正在投屏到 … · 正在播放」；依次验证 PNG/WebP/BMP/GIF（GIF 静态首帧属已知限制）；保存 `45-image-jpeg-tv.png`、`46-image-webp-tv.png`、`47-image-casting-page.png`。
- [ ] **错误图片 URL/内容**：投 `bad.jpg` → 接收端 Toast「图片加载失败：…」并回退 `STOPPED`（接收端界面显示「连接异常」），主 App 会话收到 STOPPED 以 `interrupted` 结束并清理 token；页面给出中文失败/结束提示。保存 `48-image-bad-toast.png`、`logcat-image-bad.txt`。
- [ ] **token 访问控制与 Range**：用首页拿到的 token 验证：无 token `/castmedia//x` 或错 token 32 个 0 → 404；有效 token 换其它文件名 → 404；`--path-as-is .../castmedia/<token>/../other.wav` → 403；HEAD → 200 `Content-Type/Content-Length/Accept-Ranges`；`Range: bytes=0-99` → 206 100 B。`/api/cast/start` 传 `../x.mp4` → 400「路径不允许」，`notes.txt` → 415 中文提示，未 Basic 认证 `/api/cast/*` → 401；验证客户端不能传任意 location/url（接口不接受这些字段）。保存 `logcat-token.txt`、`token-range.bin`。
- [ ] **maccms 互斥**：先用 maccms 播放页向真实接收端/PC Mock 发起投屏，再在 LanPortal 预览页点开始投屏 → 页面显示 409「已有投屏会话进行中，请先停止当前投屏」，原 maccms 投屏不受影响；反向先开共享文件投屏再从 maccms 面板投屏 → 提示已有投屏会话；共享文件投屏中点 `/api/cast/stop` 正常，maccms 会话占用时调 `/api/cast/stop` → 409「当前投屏不是内网共享文件会话，未停止」。保存 `logcat-cast-conflict.txt`。
- [ ] **低电联动（直连模式）**：共享文件投屏中模拟 `dumpsys battery unplug` + `set level 8/9` + `set status 3` → 投屏立即停止、token 失效、通知清除、接收端收到 Stop；低电期间新建投屏返回 409「低电量保护中…」中文提示；`dumpsys battery set level 50`（或充电）后不自动恢复，手动重投成功；结束 `dumpsys battery reset`。保存 `logcat-direct-lowbattery.txt`、`dumpsys-after-lowbattery-direct.txt`。
- [ ] **手机/电脑双端 UI 与设备记忆**：分别用手机浏览器与电脑浏览器完成一次视频投屏（`localStorage` 记住上次设备，第二次打开设备列表默认选中并标注上次设备）；刷新页面后仍能记住；无痕窗口首次无记忆正常显示；切换设备后更新记忆。保存 `49-mobile-ui.png`、`50-desktop-ui.png`。
- [ ] **真实电视/盒子兼容记录**：若在线有非 AgentOS 接收端（如 X500 安装 1.0.3 或通用电视），记录品牌/型号、视频与音频是否可播、图片格式支持情况（通用 DLNA 设备可能不支持图片或仅支持 JPEG/PNG）；失败场景记录中文提示。保存 `51-tv-compat.txt`。

## 3. 3.5.117 核心（回归）：通知栏控制与低电保护联动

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

## 4. 3.5.116 核心（回归）：投屏自然播完自动连播下一集（真实接收端 1.0.3）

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

## 5. 3.5.115 DASH 与接收端 1.0.2：DASH/字幕/音轨、TV UI、标准 MKV、停止投屏（回归）

- [ ] **DASH（.mpd）经主 App 代理 + 真实接收端 1.0.2**：打开 `/mock-play-dash.html` 点「投屏」→ 兼容提示应含「需 AgentOS 投屏 1.0.2+」与「通用电视/盒子对 DASH 支持不一」，确认后选真实接收端。发送端日志 `CastProxy ... session ... created kind=dash`、`mpd ok bytes=... refs=... templates=2 bases=0`；接收端日志 `DashMediaSource`、中文音轨 id=1、中文字幕 id=3、`PLAYING dur=11000`、`active cues=2`、22sp 字幕可见、自然 `STOPPED` 无 `playback error` / `ParserException` / `Invalid NAL length`（注意：自然结束后会走 3.5.116 自动连播兜底，页面无 `__agentosGoNext` 应提示 `nofn` 并回退本地，属预期）。保存 `logcat-dash.txt`、`logcat-receiver-dash.txt`、`13-dash-subtitle.png`、`13b-dash-ended.png`。
- [ ] **DASH BaseURL/SegmentList + mock DMR 控制**：打开 `/mock-play-dash-base.html` 投 `PC-Mock-DMR`，日志 `mpd ok ... templates=0 bases>=1`（保留 query）；mock 面板 7 按钮、暂停/继续/Seek/Stop 生效，代理 Range/206 与无 token 403 符合预期。保存 `logcat-dash-base.txt`、`14-dash-mock.png`。
- [ ] 接收端 1.0.2 首屏「就绪 / 局域网地址: <手机IP>:49152 / 投屏服务 已开启」；投屏中显示发送端 IP 与状态；保存 `15-receiver-home.png`、`16-receiver-playing.png`。
- [ ] **标准 MKV 经主 App 代理**：`/mock-play-mkv.html` 兼容提示确认后选真实接收端 → `ProgressiveMediaSource`、`PLAYING dur=12000`、自然播完 `STOPPED`；无 `playback error`；3.5.116 下自动连播 `nofn` 提示后清理。截图 `17-mkv-playing.png`、`17b-mkv-ended.png`，保存 `logcat-mkv.txt`、`logcat-receiver-mkv.txt`。
- [ ] **旧重封装 MKV 记录**：`/mock-play-mkv-old.html` 只记录结果（若失败记录 `Invalid integer size` / `No valid varint length mask found`，不作为通过项）。
- [ ] **接收端「停止投屏」按钮**：投屏中点接收端「停止投屏」→ 主 App `session end kind=interrupted ... reason=接收端已停止播放`，代理端口关闭、通知消失、本地恢复；3.5.116 下不得触发自动连播。截图 `18-receiver-stop.png`，保存 `logcat-receiver-stop.txt`。
- [ ] **音频投屏（接收端能力）**：接收端 1.0.2 支持 M4A/MP3/AAC/OGG/FLAC/WAV 与封面；若有音频 DLNA 发送端可选验，否则如实记录「继承接收端仓验证，五号机未复测」。
- [ ] **暂停/继续/Seek/音量/静音**：对真实接收端重复基本控制并保存 logcat/截图。

## 6. 3.5.114 投屏前台服务：通知、Home/后台、息屏存活与停止（回归）

- [ ] 面板可见 7 个按钮（暂停/停止/换设备/音量−/静音/音量+/诊断）+ 3.5.116 新增的「下一集」与 CheckBox「播完自动连播下一集」；状态含「正在播放 · 手机代理 :8170 · 实时事件/1.5s 轮询」。截图 `19-casting-panel.png`。
- [ ] 下拉通知栏常驻通知标题「正在投屏到 <设备名>」、正文含状态/进度/`· 代理 :端口`、动作「停止投屏」；`dumpsys activity services com.agentos.vmprobe` 含 `CastService` 且 `isForeground=true foregroundId=1002`；保存 `dumpsys-svc-casting.txt`、`dumpsys-notif-casting.txt`。
- [ ] Home 进后台 15s：mock/源站日志持续，`dumpsys-svc-home.txt` 仍 `isForeground=true`；息屏 20~25s：`dumpsys power` 有 `agentos:cast` PARTIAL_WAKE_LOCK、`dumpsys wifi` 有 `WifiLock{agentos:cast type=1}`；唤醒返回面板自动重连进度。保存 `dumpsys-power-lock.txt`、`dumpsys-wifi-lock.txt`、`dumpsys-svc-lock.txt`、`05-return-reconnect.png`。
- [ ] 通知栏「停止投屏」→ `session end kind=notification`，mock 收到 `Stop`，端口关闭、通知消失、本地恢复；面板停止见 3.5.116 核心；退出播放页 `✕` → `session end kind=navigation ... reason=离开播放页`，端口关闭，无「投屏中断」弹窗。保存 `logcat-notif-stop.txt`、`logcat-exit.txt`。
- [ ] 诊断：面板「诊断」弹「投屏诊断（3.5.118）」，活动会话与空闲态各截一次；「复制」→ Toast「诊断信息已复制」，粘贴校验完整。保存 `20-diagnostic.png`、`ui-20-diag.xml`。

## 7. 3.5.113 回归：DplayerSync 3.5.116 与真实 maccms 站

- [ ] maccms 服务详情页（8091）「播放页投屏脚本」卡片：模板目标 `agentos-dplayer:3.5.116`、54,303 B、哈希 `65f778e2...`；对旧站点显示「可更新」，点「立即同步」后变「已是最新」，提供备份与回滚；`DplayerSyncTest` 或在设备上直接确认 `dplayer.html` 已替换。保存 `21-dplayer-sync.png`。
- [ ] 真实 maccms 播放页投屏 HLS/MP4 起播；新版 dplayer 注入后 `__agentosGoNext`/`__agentosNextState` 可调用；自动连播在真实 maccms 播放页验证（如播放列表有下一集，播完自动切下一集；最后一集提示停止回退本地）。保存 `logcat-real-site-autonext.txt`。
- [ ] 上次设备记忆：弹层「★ 上次使用 · <设备>」置顶默认选中、「投上次设备」、离线显示「上次设备离线」；切换设备保留进度。
- [ ] 失败回退：源站 500 或不可达时弹「投屏中断」，保留本地进度；GENE 方言 `CAST_GENA_DIALECT=weird` 显示「实时事件」，`CAST_NO_EVENT_SUB=1` / `CAST_GENA_REJECT=1` 回落「1.5s 轮询」投屏不断。
- [ ] 3.5.115 格式回归：HLS 真实源（`/mock-play-hls-real.html`）/ MP4 / FLV（`/mock-play-flv.html`）/ 标准 MKV 经代理投真实接收端 1.0.2 均 `PLAYING` 无错误并记录 `HlsMediaSource` / `ProgressiveMediaSource`、`GENA PLAYING dur=...` 与 `STOPPED`。注意 3.5.116 下长片自然播完会进入自动连播请求（页面无接口则 `nofn` 提示并回退本地），属预期；如需只验证播放，可在播完前手动停止。

## 8. 证据落盘与收尾

- [ ] `artifacts/night-3.5.118/` 包含：`01-startup.png` ~ `30-recovered-manual-cast.png`、`ui-*.xml`、`logcat-*.txt`、`origin.log`、`dmr.log`（如有）、`device-info.txt`、`dumpsys-*.txt`、`cast-prefs.txt`。
- [ ] 回填 `tools/release-3.5.111.md`~`tools/release-3.5.118.md`、`README.md`、`tools/roadmap-remaining.md`：把五号机待补测改为实际结果；如失败，如实记录失败项与日志路径，不伪造通过。
- [ ] 提交文档更新并推送；不改动已发布 tag `v3.5.116`/`v3.5.117`/`v3.5.118` 与对应代码提交 `fe8b73b`/`f79a4d2`/`010f34f`。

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
