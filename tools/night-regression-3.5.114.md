# 3.5.114 夜间真机回归清单（五号机 `2020ba9a`）

> 目的：五号机上线后一次跑完 3.5.111 / 3.5.112 / 3.5.113 / 3.5.114 积累的主 App 真机回归，重点验收 3.5.114 投屏前台服务、通知栏停止、诊断入口、标准 MKV 经代理播放与接收端 1.0.1。
> 设备离线时不要空等；上线后先执行 `tools/night-regression-3.5.114.ps1` 做安装/启动/采集，再按本清单逐项验收并回填 release 文档与 roadmap。

## 0. 前置与保留标注

- 设备：五号机 `2020ba9a`（`192.168.0.5:5555`）。`adb devices -l` 确认在线后再开始。
- 待验版本：3.5.111（402）、3.5.112（403）、3.5.113（404）、3.5.114（405）。本版安装 `build-35114/app/outputs/apk/debug/app-debug.apk`（`191,957,811 B`，SHA-256 `6e9937ff9af6bd8e11337ce8b4acf4a530d5ffb5bc0189c8263a5946aefc6944`）。
- 五号机在 3.5.111 / 3.5.112 / 3.5.113 发版时离线，对应 release/roadmap 中「五号机待补测」标注**保持原样，不得提前改为已验证**；只有本轮真机通过后才回填「五号机已验证（3.5.114 夜间回归）」。
- 接收端 1.0.1：`artifacts/cast114-receiver/AgentOS-CastReceiver-1.0.1.apk`（`6,892,518 B`，SHA-256 `6969ea4cbb0d890b0b4c1d41e3dd46ff4712355b206f8a644bd0b30907c9c6c3`，versionName 1.0.1 / versionCode 2，minSdk 21 兼容 Android 6/10）。五号机安装接收端（`adb -s 2020ba9a install -r ...`），打开「AgentOS 投屏」并保持投屏服务开启；若 X500 `ZSSWOR59U8TCSKNF` 在线，可作为第二接收端验证。
- 准备 PC 侧 mock DMR：在 `D:\work\virtual\artifacts\cast111-test` 执行
  - `CAST_GENA_TIMEOUT=25 python mock_dmr.py`（mock DMR，监听 `0.0.0.0:49170`，回调 `0.0.0.0:8180`）
  - `python origin_server.py`（源站 `192.168.0.63:8766`，含 `/mock-play.html`、`/mock-play-mp4.html`、`/mock-play-mkv.html`（标准 MKV `cast-standard.mkv`，1,040,215 B）、`/mock-play-mkv-old.html`（旧 remux 源）、`/mock-play-next.html`（换集测试））
  - PC 防火墙/同网段确认：手机能访问 `http://192.168.0.63:8766/mock-play.html`，PC 能访问手机代理 `http://<手机IP>:8170/`、回调 `http://<手机IP>:8180/`。
- 说明：五号机若为 Android 10（API 29）无 `POST_NOTIFICATIONS` 运行时权限，通知应直接可见；若设备为 Android 13+，首次投屏会弹通知权限请求，分别验证「允许」与「拒绝」。
- 证据目录：`D:\work\virtual\artifacts\night-3.5.114\`（脚本自动创建；以下截图均存此目录）。

## 1. 安装与启动自检（脚本自动完成）

```powershell
powershell -ExecutionPolicy Bypass -File D:\work\virtual\tools\night-regression-3.5.114.ps1
```

- [ ] `adb -s 2020ba9a install -r build-35114/app/outputs/apk/debug/app-debug.apk` 成功（如为 Android 10 出现外部来源确认页，按既有流程自动点掉；不要等待人工点击）。
- [ ] `dumpsys package com.agentos.vmprobe` 显示 `versionName=3.5.114`、`versionCode=405`。
- [ ] `dumpsys package com.agentos.castreceiver` 显示 `versionName=1.0.1`、`versionCode=2`。
- [ ] 启动主 App 后等 8 秒，截图 `01-startup.png`，保存 `ui-01-startup.xml`、`logcat-01-startup.txt`、`dumpsys-services-01.txt`、`dumpsys-notification-01.txt`、`dumpsys-power-01.txt`、`dumpsys-wifi-01.txt`。
- [ ] logcat 出现 `dplayer-sync[startup]` 或 UI maccms 服务详情页出现「播放页投屏脚本」卡片（3.5.113 回归）。

## 2. 投屏前台服务：通知、Home/后台、息屏存活（3.5.114 核心）

- [ ] 打开 maccms 真实播放页（或 mock `/mock-play.html`）点「投屏」→ 选 `PC-Mock-DMR` 或真实接收端 1.0.1（旧 remux 测试页会弹兼容提示，按 1.0.1 提示确认）。
- [ ] 面板可见 7 个按钮：暂停 / 停止 / 换设备 / 音量− / 静音 / 音量+ / 诊断；状态显示「正在播放 · 手机代理 :8170 · 实时事件/1.5s 轮询」。截图 `02-casting-panel.png`。
- [ ] 下拉通知栏：常驻通知标题「正在投屏到 <设备名>」，正文含状态/进度/`· 代理 :端口`，动作按钮「停止投屏」。截图 `03-notification-shade.png`。
- [ ] `dumpsys activity services com.agentos.vmprobe`（或 `.testcast`）出现 `CastService` 且 `isForeground=true foregroundId=1002`；`dumpsys notification --noredact` 显示渠道 `agentos-cast`（「投屏到设备」）、`importance=DEFAULT`、`numBlocked=0`、动作「停止投屏」；保存 `dumpsys-svc-casting.txt`、`dumpsys-notif-casting.txt`。
- [ ] **Home/后台**：按 Home 让 App 进后台 15 秒，PC mock `dmr.log` 持续出现 `GetTransportInfo` / `GetPositionInfo`（约 1.5s 一次），源站日志显示代理继续拉流；`dumpsys-svc-home.txt` 仍 `isForeground=true`。截图 `04-home-background.png`。
- [ ] **息屏**：后台按电源键息屏 20~25 秒，`dumpsys power` 显示 `mWakefulness=Asleep` 且含 `'agentos:cast'` 的 `PARTIAL_WAKE_LOCK`，`dumpsys wifi` 显示 `WifiLock{agentos:cast type=1}`；mock 轮询与拉流持续；唤醒后保存 `dumpsys-power-lock.txt`、`dumpsys-wifi-lock.txt`、`dumpsys-svc-lock.txt`。
- [ ] **返回重连**：点亮唤醒并返回 App，`SiteView` 面板自动重连并显示当前进度（与 PC mock/接收端一致，例如 `00:40 / 01:20`），状态与「实时事件/1.5s 轮询」恢复，不需要重新选设备。截图 `05-return-reconnect.png`，保存 `ui-05-return.xml`。
- [ ] **通知权限（仅 Android 13+ 设备）**：首次投屏弹出通知权限请求；「允许」后通知可见；「拒绝」时投屏本身仍继续播放，仅通知不可见，`dumpsys notification` 中该应用 `importance=NONE`；在系统设置授权后再次投屏通知出现。记录实际设备 API 与结果。
- [ ] `dumpsys power`/`dumpsys wifi` 确认锁在投屏期间持有，停止后释放（重新执行 dumpsys 不再有 `agentos:cast`）。

## 3. 通知栏停止、面板停止、退出清理（3.5.114 核心）

- [ ] **通知栏「停止投屏」**：投屏中下拉通知栏点「停止投屏」→ 通知消失，日志 `CastService ... session end kind=notification ... reason=已在通知栏停止投屏`、`CastService ... service destroy ...`；mock 日志收到 `action=Stop`、`STATE Stop -> STOPPED`；手机 `cat /proc/net/tcp` 无 `8170`（`EA1F`）监听；本地播放恢复。截图 `06-after-notif-stop.png`，保存 `logcat-06-notif-stop.txt`、`dumpsys-svc-after-notif-stop.txt`。
- [ ] **面板停止**：重新投屏后点面板「停止」，日志 `session end kind=manual`，远端 `Stop -> STOPPED`，代理端口关闭，面板隐藏且本地播放恢复。截图 `07-panel-stop.png`。
- [ ] **退出播放页清理**：投屏中按页面右上角关闭 `✕` / 返回退出播放页，日志 `session end kind=navigation ... reason=离开播放页`、远端 `Stop -> STOPPED`、端口关闭、`CastService` 服务记录为 0，无「投屏中断」弹窗。截图 `08-exit-cleanup.png`，保存 `logcat-08-exit.txt`。
- [ ] **返回后再次投屏**：退出后重新进入播放页再次投屏可正常建立新会话（无残留通知/旧代理端口冲突）；保存 `09-recast-ok.png`。

## 4. 换集与诊断入口（3.5.114 核心）

- [ ] **换集**：打开 `/mock-play-next.html`（或 maccms 真实播放页切下一集），投屏到 PC mock（MP4）后在页面点「下一集」（切到标准 MKV 或另一集）：日志出现 `CastService: switchMedia ...`、`CastProxy session ... closed`、`session ... created kind=mkv`（或对应 kind），mock 收到新 URI 并 `FETCH -> 200 len=1040215`，GENA 重新 `SUBSCRIBE` 且 `PLAYING`；主 App 面板标题/状态刷新、通知标题/正文更新，旧代理会话端口不残留。截图 `10-next-episode.png`，保存 `logcat-10-next.txt`。
- [ ] **诊断入口**：点面板「诊断」弹出「投屏诊断（3.5.114）」：状态、设备与 IP、手机代理端口、会话 ID、控制方式、片名、最近一次错误、最近一次结束原因；活动会话与服务停止后（显示「当前没有投屏会话。」或最近结束信息）各截一次。截图 `11-diagnostic-dialog.png`、`11b-diagnostic-idle.png`，保存 `ui-11-diag.xml`。
- [ ] **诊断复制**：点「复制」→ Toast「诊断信息已复制」，系统出现剪贴板浮层/通知；粘贴校验内容为完整诊断文本。截图 `12-diagnostic-copied.png`。

## 5. 接收端 1.0.1：TV UI、标准 MKV、停止投屏

- [ ] 打开五号机上的「AgentOS 投屏」1.0.1：首屏显示「就绪 / 局域网地址: <手机IP>:49152 / 投屏服务 已开启」；投屏中首屏与播放页显示**发送端 IP** 与状态（播放中/已暂停/缓冲中/已停止/错误）。截图 `13-receiver-home.png`、`14-receiver-playing.png`。
- [ ] **标准 MKV 经主 App 代理**：打开 `/mock-play-mkv.html`（标准 ffmpeg H.264 Constrained Baseline + AAC MKV），点投屏——兼容提示应显示「AgentOS 投屏 1.0.1 接收端已验证可播放（旧版 1.0.0 对部分非标准封装 MKV 可能解析失败，建议接收端升级到 1.0.1）」，确认后选真实接收端。接收端日志 `CastReceiverPlayer: prepare ... cast-standard.mkv`、识别 `video/avc` + `audio/mp4a-latm` 轨道、解码器初始化、`transport state: PLAYING`；发送端面板/通知进度推进；自然播到片尾（`STOPPED`）且无 `playback error`；主 App 收到结束事件并清理。截图 `15-mkv-playing.png`、`15b-mkv-ended.png`，保存 `logcat-15-mkv.txt`、`logcat-receiver-15.txt`。
- [ ] **旧重封装 MKV 记录**：`/mock-play-mkv-old.html`（非规范 EBML 源）只记录结果：若失败，记录 `Invalid integer size` / `No valid varint length mask found`，标注为测试源问题，不作为 3.5.114 通过项。
- [ ] **接收端「停止投屏」按钮**：投屏中用遥控/点击接收端首屏或播放页的「停止投屏」按钮 → 接收端回到就绪，主 App 日志 `session end kind=interrupted ... reason=接收端已停止播放`，服务销毁、代理端口关闭、通知消失，本地播放恢复。截图 `16-receiver-stop.png`，保存 `logcat-16-receiver-stop.txt`。
- [ ] **音频投屏（接收端能力）**：接收端 1.0.1 支持 M4A/MP3/AAC/OGG/FLAC/WAV 与 `albumArtURI` 封面（已在 AVD 与 X500 验证 M4A/MP3，主 App 当前捕获入口以视频页为主）。夜间五号机可选验：如有音频 DLNA 发送端或仓库测试脚本，投 M4A/MP3 确认接收端进入音频模式 UI（音乐图标/封面占位、标题、发送端 IP/状态）与 `PLAYING`；未验则如实记录「继承接收端仓验证，五号机未复测」。
- [ ] **暂停/继续/Seek/音量/静音**：对真实接收端重复基本控制（面板暂停→接收端 `PAUSED_PLAYBACK`、继续→`PLAYING`、Seek→进度跳变、音量−/+ 与静音生效），保存对应 logcat/截图。

## 6. 3.5.113 回归保留项（真实 maccms 站）

- [ ] maccms 服务详情页（8091）「播放页投屏脚本」卡片状态与「立即同步/重新检查/回滚」可用（`dplayer.html` 52,357 B，含 `agentos-dplayer:3.5.113` 标记）。
- [ ] 上次设备记忆：停止后再开弹层「★ 上次使用 · <设备>」置顶并默认选中，「投上次设备」成功；离线时显示「上次设备离线」。
- [ ] 真实 maccms 播放页投屏 HLS / MP4 起播，失败回退保留进度（源站 500 或不可达时弹「投屏中断」，本地进度保留）。
- [ ] GENA 方言：`CAST_GENA_DIALECT=weird` 仍显示「实时事件」；`CAST_NO_EVENT_SUB=1` / `CAST_GENA_REJECT=1` 自动回落「1.5s 轮询」且投屏不断。
- [ ] FLV（`/mock-play-flv.html`）经代理投真实接收端可播；旧版 1.0.0 才有的问题可不再复测。

## 7. 证据落盘与收尾

- [ ] `artifacts/night-3.5.114/` 包含：`01-startup.png` ~ `16-receiver-stop.png`、`ui-*.xml`、`logcat-*.txt`、`dmr.log`、`origin.log`、`device-info.txt`、`dumpsys-services-*.txt`、`dumpsys-notification-*.txt`、`dumpsys-power-*.txt`、`dumpsys-wifi-*.txt`、`netstat-*.txt`、以及各测试页截图。
- [ ] 回填 `tools/release-3.5.114.md`、`README.md`、`tools/roadmap-remaining.md`（以及 3.5.111/3.5.112/3.5.113 release 文档如对应项已验证）：把五号机待补测改为实际结果；如失败，如实记录失败项与日志路径，不伪造通过。
- [ ] 提交文档更新并推送；不改动已发布 tag `v3.5.114` 与代码提交 `e30542a`。

## 附：常用采集命令

```powershell
$adb = 'D:\android\sdk\platform-tools\adb.exe'; $dev = '2020ba9a'
& $adb -s $dev shell dumpsys activity services com.agentos.vmprobe | Select-String 'CastService|isForeground|foregroundId'
& $adb -s $dev shell dumpsys notification --noredact | Select-String 'agentos-cast|正在投屏到|停止投屏|importance='
& $adb -s $dev shell dumpsys power | Select-String 'mWakefulness|agentos:cast|PARTIAL_WAKE_LOCK'
& $adb -s $dev shell dumpsys wifi | Select-String 'WifiLock|agentos:cast'
& $adb -s $dev shell 'cat /proc/net/tcp' | Select-String 'EA1F'
& $adb -s $dev shell screencap -p /sdcard/s.png; & $adb -s $dev pull /sdcard/s.png .\shot.png
& $adb -s $dev shell 'uiautomator dump /sdcard/ui.xml >/dev/null 2>&1'; & $adb -s $dev pull /sdcard/ui.xml .\ui.xml
& $adb -s $dev logcat -d -v time | Select-String 'CastService|CastProxy|DlnaSender|SiteView|CastReceiver'
```