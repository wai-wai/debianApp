# 3.5.113 夜间真机回归清单（五号机 `2020ba9a`）

> 目的：五号机上线后一次跑完 3.5.111 / 3.5.112 / 3.5.113 积累的主 App 真机回归。
> 设备离线时不要空等；上线后先执行 `tools/night-regression-3.5.113.ps1` 做安装/启动/采集，再按本清单逐项验收并回填 release 文档与 roadmap。

## 0. 前置与保留标注

- 设备：五号机 `2020ba9a`（`192.168.0.5:5555`）。`adb devices -l` 确认在线后再开始。
- 待验版本：3.5.111（402）、3.5.112（403）、3.5.113（404）。本版安装 `build-35113/app/outputs/apk/debug/app-debug.apk`（`191,957,747 B`，SHA-256 `5a849429a625fe4be8eb99fe13921444e2c69a884d5a9340cd659377925eedd4`）。
- 五号机在 3.5.111/3.5.112 发版时离线，对应 release/roadmap 中「五号机待补测」标注**保持原样，不得提前改为已验证**；只有本轮真机通过后才回填「五号机已验证（3.5.113 夜间回归）」。
- 准备 PC 侧 mock DMR：在 `D:\work\virtual\artifacts\cast111-test` 执行
  - `CAST_GENA_TIMEOUT=25 python mock_dmr.py`（mock DMR，监听 `0.0.0.0:49170`，回调 `0.0.0.0:8180`）
  - `python origin_server.py`（源站 `192.168.0.63:8766`）
  - PC 防火墙/同网段确认：手机能访问 `http://192.168.0.63:8766/mock-play.html`，PC 能访问手机代理 `http://<手机IP>:8170/`、回调 `http://<手机IP>:8180/`。
- 真实接收端：手机安装 `artifacts/cast110-receiver/AgentOS-CastReceiver-1.0.0.apk`（`com.agentos.castreceiver`），打开「AgentOS 投屏」保持前台/后台服务开启；可选 X500 `ZSSWOR59U8TCSKNF` 作为第二接收端。
- 证据目录：`D:\work\virtual\artifacts\night-3.5.113\`（脚本自动创建；以下截图均存此目录）。

## 1. 安装与启动自检（脚本自动完成）

```powershell
powershell -ExecutionPolicy Bypass -File D:\work\virtual\tools\night-regression-3.5.113.ps1
```

- [ ] `adb -s 2020ba9a install -r build-35113/app/outputs/apk/debug/app-debug.apk` 成功。
- [ ] `dumpsys package com.agentos.vmprobe` 显示 `versionName=3.5.113`、`versionCode=404`。
- [ ] 启动主 App 后等 8 秒，截图 `01-startup.png`，保存 `ui-01-startup.txt`、`logcat-01-startup.txt`。
- [ ] logcat 出现 `dplayer-sync[startup]: ...`（已变更更新/无需更新/失败原因），或 UI maccms 服务详情页出现「播放页投屏脚本」卡片。

## 2. 已装 maccms 站点 dplayer 自动同步（3.5.113 核心）

- [ ] 五号机上已有安装好的 maccms（`/opt/maccms10` 存在）；若未安装，先在模板中心安装 maccms。
- [ ] 从主 App 启动进入「我的服务」→ maccms（端口 8091）详情页，截图 `02-maccms-cast-script-card.png`。
- [ ] 卡片状态显示以下之一并记录：
  - 「播放页投屏脚本：已是最新」（目标 hash 与模板 hash 一致：`36db20bf...`）
  - 「播放页投屏脚本：已更新」（同步后 10 分钟内，显示备份存在）
  - 「播放页投屏脚本：可更新」（详情页点「同步 ›」后变「已更新」）
  - 「未安装」（站点目录/nginx 配置未检测到）
- [ ] 若为「可更新」：点「立即同步最新脚本 ›」，确认 Toast/日志 `dplayer-sync[manual]`，状态变「已更新」；检查站点 `static/player/dplayer.html` 含 `agentos-dplayer:3.5.113` 版本标记且大小 52,357 B。
- [ ] 确认同步前备份存在：`static/player/dplayer.html.bak-agentos`；点「回滚到同步前备份 ›」可恢复原文件（回滚后状态回到「可更新」；需要时再同步回来）。
- [ ] 查看持久日志 `rootfs/var/log/agentos-dplayer-sync.log`（App 日志/文件管理器），记录同步结果与错误信息（如有）。
- [ ] 打开 maccms 真实播放页，确认 `__agentos*` 兜底生效：投屏捕获成功（见第 4 节）。

## 3. 投屏设备发现与「记住上次 DMR」

- [ ] 打开 maccms 真实播放页，点页内「投屏」按钮 → 弹出设备列表，截图 `03-device-dialog-first.png`。
- [ ] 首次投 `PC-Mock-DMR`，面板显示「投屏到 PC-Mock-DMR（192.168.0.63）· 正在播放 · 手机代理 :8170 · 实时事件/1.5s 轮询」。
- [ ] 停止后再次点投屏：弹层标题「选择投屏设备」，状态栏显示 `★ 上次使用的「PC-Mock-DMR」已置顶并默认选中`，行首 `★ 上次使用 · PC-Mock-DMR`，按钮有「投上次设备」；截图 `04-last-device-top.png`。
- [ ] 点「投上次设备」直接投到 PC mock，截图 `05-last-device-casting.png`。
- [ ] 投屏中点面板「换设备」：弹层标题「切换投屏设备」，按钮「重新搜索 / 取消 / 切到上次设备」；选另一台（如真实 `AgentOS 投屏`），旧 mock 收到 `UNSUBSCRIBE` + `Stop`，新设备起播，截图 `06-switch-device.png`。
- [ ] 设备离线提示：关闭 mock DMR 后点投屏/重新搜索，状态栏显示 `上次使用的「…」当前离线或未发现，已列出当前设备`，底栏按钮为「上次设备离线」不可点；重新开启 mock 后点「重新搜索」恢复；截图 `07-last-device-offline.png`。

## 4. maccms 真实播放页投屏 E2E（HLS / MP4）

- [ ] 打开 maccms 真实影片播放页（aPlayer/DPlayer 页面），确认 dplayer hook 已加载（`__agentosDp/__agentosHls/__agentosGetMedia` 存在或页面转发 `__agentosMediaUrl`）。
- [ ] HLS（m3u8）片源点「投屏」→ 选 `PC-Mock-DMR`：日志 `DlnaSender: cast ok ... seekOk=true`、`CastProxy: session ... created kind=hls`、`GENA subscribe ok`；mock 日志 `GENA NOTIFY state=PLAYING`；面板显示正在播放且进度推进（`00:xx / mm:ss`）；截图 `08-hls-casting.png`，保存 `logcat-08-hls.txt`、`dmr.log` 副本。
- [ ] MP4 片源重复起播（可在 mock 的 `/mock-play-mp4.html` 或真实站点 MP4 影片）：`created kind=mp4`，起播成功；截图 `09-mp4-casting.png`。
- [ ] 真实 `AgentOS 投屏` 接收端：设备弹层选「AgentOS 投屏」；接收端进入播放画面、`transport state: PLAYING`，发送端面板显示「实时事件」与正确时长；截图 `10-receiver-playing.png`（接收端画面可另截 `10b-receiver-screen.png`）。
- [ ] 播放控制：暂停 → 面板「已暂停」/按钮「继续」/接收端 `PAUSED_PLAYBACK`；继续 → `PLAYING`；拖动进度 Seek → 接收端/面板进度跳变；停止 → 发送端退订 `GENA unsubscribe HTTP 200`、mock/接收端收到 UNSUBSCRIBE，面板隐藏并回到本地播放；分别截图 `11-pause.png`、`12-resume-seek.png`、`13-stopped.png`。
- [ ] 失败回退保进度：播放到 ≥10 秒后访问 `/mock-play-bad.html`（源站 500）并点投屏，出现「投屏中断 / 拉流失败（origin HTTP 500）已自动切回本地播放，保留进度 00:xx」；确认本地播放进度保留且可继续；截图 `14-fallback-progress.png`、保存 `logcat-14-fallback.txt`。
- [ ] 退出清理：投屏中按返回退出 SiteView/播放页或退出 App，日志确认 `CastProxy: proxy stopped`、`GENA unsubscribe`/`UNSUBSCRIBE`，接收端回到就绪/停止；截图 `15-exit-cleanup.png`，保存 `logcat-15-exit.txt`。

## 5. GENA 方言与兼容增强（3.5.113）

- [ ] 方言宽容：PC mock 以 `CAST_GENA_DIALECT=weird` 启动后投屏，日志仍出现 `SiteView: GENA event state=PLAYING ...`，面板显示「实时事件」。
- [ ] 无 eventSubURL：`CAST_NO_EVENT_SUB=1` 启动 mock，投屏后日志 `cast GENA skipped: no eventSubURL, using 1.5s polling`，面板显示「· 1.5s 轮询」，播放/进度正常。
- [ ] 订阅被拒：`CAST_GENA_REJECT=1` 启动 mock，3 次 `GENA subscribe failed HTTP 500` 后日志 `cast GENA fallback -> 1.5s polling (event subscription failed)`，面板自动回落「· 1.5s 轮询」，投屏不断播。

## 6. FLV / MKV 边界

- [ ] FLV（`/mock-play-flv.html`）：点投屏出现「FLV 投屏兼容性提示」，确认「AgentOS 投屏 接收端已验证可播放」提示；继续选真实接收端，接收端 `prepare ... cast-test.flv`、`video decoder init`、`transport state: PLAYING`；截图 `16-flv-receiver-playing.png`。
- [ ] MKV（`/mock-play-mkv.html`）：提示中标注「接收端对 MKV 兼容性有限」；只记录结果，不作为通过项（模拟器中 MKV 经代理后 media3 Matroska 解析失败 `No valid varint length mask found`，已列入后续候选）。若真机可播，记录并截图；若失败，记录日志 `17-mkv-result.txt`。

## 7. 证据落盘与收尾

- [ ] `artifacts/night-3.5.113/` 包含：`01-startup.png` ~ `17-mkv-result.txt`、`ui-*.txt`、`logcat-*.txt`、`dmr.log`、`device-info.txt`（`getprop ro.product.model`/`ro.build.version.release`/`dumpsys package`）。
- [ ] 回填 `tools/release-3.5.113.md`、`README.md`、`tools/roadmap.md`：把五号机 3.5.111/3.5.112/3.5.113 待补测改为实际结果；如失败，如实记录失败项与日志路径，不伪造通过。
- [ ] 提交文档更新并推送；不改动已发布 tag 与代码提交。

## 附：常用采集命令

```powershell
$adb = 'D:\android\sdk\platform-tools\adb.exe'
& $adb -s 2020ba9a get-state
& $adb -s 2020ba9a exec-out screencap -p > D:\work\virtual\artifacts\night-3.5.113\screen.png
& $adb -s 2020ba9a logcat -d -v time > D:\work\virtual\artifacts\night-3.5.113\logcat-all.txt
& $adb -s 2020ba9a logcat -d -v time | Select-String 'DlnaSender|SiteView|CastProxy|CastReceiver|dplayer-sync'
& $adb -s 2020ba9a shell uiautomator dump /sdcard/ui.xml; & $adb -s 2020ba9a shell cat /sdcard/ui.xml > D:\work\virtual\artifacts\night-3.5.113\ui.xml
```