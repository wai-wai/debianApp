# 3.5.117 · 投屏通知栏控制与低电保护联动

## 新增与修复

- **投屏通知栏可操作控制（`CastService` / `SiteView`）**
  - 通知栏动作从仅「停止投屏」升级为：**暂停/继续**（随远端状态动态切换文案与图标：播放中显示「暂停」，`PAUSED_PLAYBACK` 显示「继续」）、**下一集**（仅在页面播放器报告有下一集且可切换时显示，复用 3.5.116 的 `__agentosGoNext()` 手动下一集链路）、**停止投屏**。
  - 点击通知正文回到 App 播放页（`PendingIntent` 指向 `SiteView`，`SINGLE_TOP | CLEAR_TOP`；页面已在任务栈时走 `onNewIntent` 重连当前会话）。
  - 状态/进度/下一集可见性变化时同步刷新通知（结构变化强制刷新，进度变化随轮询/事件更新；实测通知副标题从 `00:10 / 01:20` 刷新到 `00:51 / 01:20` 等）。
  - 停止/失败/完成/退出/低电保护结束时统一 `stopForeground(STOP_FOREGROUND_REMOVE)` + `NotificationManager.cancel(NOTIFY_ID)` 移除通知并释放 WakeLock/WifiLock（不等待远端 Stop 异步收尾；低电要求立即释放）。
  - Android 13+ 通知权限沿用 `POST_NOTIFICATIONS` 申请；Android 14+ FGS 类型合规：`AndroidManifest.xml` 增加 `FOREGROUND_SERVICE_MEDIA_PLAYBACK` 权限并为 `CastService` 声明 `android:foregroundServiceType="mediaPlayback"`，`startForeground(..., FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)`（API 29+）。实测 APK manifest `foregroundServiceType=0x2`，`dumpsys activity services` 显示 `isForeground=true types=0x00000002`（mediaPlayback）。
  - 页面下一集可用性：`SiteView.maybeRefreshNextAvailability()` 递归 iframe 查找并调用 `__agentosNextState()`（返回 `{found, hasNext, busy, dbg}`），同步给 `CastService.setPageNextAvailable()`；播完自动连播过渡中、无 `__agentosNextState` 的页面或最后一集时隐藏通知栏「下一集」并禁用面板「下一集」按钮；`CastService` 新增 `pendingManualNext` / `onNextRequested()` 支持 Activity 暂不在监听时补发。

- **低电保护联动投屏（`PowerGuard` / `MainActivity` / `CastService` / `SiteView`）**
  - `PowerGuard.castBlockedByPower(ctx)`：低电保护中且仍低于阈值/未充电时拦截；当前电量已低于阈值且未充电也拦截；充电中或电量恢复到阈值以上不再拦截（**不自动恢复投屏**，允许用户手动重新投屏）。
  - `CastService` 增加低电兜底：服务存活期间监听 `ACTION_BATTERY_CHANGED`，并在 1.5s 轮询和 GENA 事件中检查 `PowerGuard.castBlockedByPower()`；满足低电条件立即调用 `stopForLowBattery()` → `endSession("low_battery", "低电量已停止投屏，已回到本地播放")`：停止旧会话/关闭代理端口、移除通知、释放 WakeLock/WifiLock、异步向接收端发送 Stop、回退本地并保留进度。
  - `MainActivity.triggerLowBattery()` 在 `PowerGuard.markActive()` 后、停止其它服务之前显式调用 `CastService.stopForLowBattery(...)`（即使没有登记在册的 rootfs 服务也会停投屏），写低电日志「低电保护：已停止投屏会话并回到本地播放」；低电停服流程不遗漏 CastService，投屏前台服务不阻断低电保护。
  - `SiteView.startCasting()` 与 `CastService.startCast()/handleStart()` 双重拦截低电期间新建投屏，并给出明确提示「低电保护中 / 当前电量低于保护阈值且未充电，已禁止新建投屏。请先充电或等电量恢复后再手动投屏。」；`handleCastEnded` 新增 `low_battery` 分支：按远端进度恢复本地播放、toast「低电量已停止投屏」并弹窗「低电量已停止投屏 / 低电量已停止投屏，已回到本地播放。充电或电量恢复后可手动重新投屏。」。

## 验证（AVD + 真实接收端，五号机仍待夜间补测）

- **环境**：AVD `agentos35`（Android 15 x86_64，`emulator-5554`，IP `10.0.2.15`）+ 真实 `AgentOS 投屏` 接收端 1.0.2；PC 源站 `origin_server.py`（`192.168.0.63:8766`，新增 `/mock-auto-long.html?ep=1` 长片 80s×3 集、iframe 暴露 `__agentosGoNext`/`__agentosNextState`，用于通知栏操作与手动下一集验证）；测试壳 `com.agentos.vmprobe.testcast`（3.5.117-emu，versionCode 7，同源码构建，仅测试不入库）；证据目录 `artifacts/cast117-test/`。
- **通知栏暂停/继续（真实点击，非仅显示）**：`/mock-auto-long.html?ep=1` 投真实接收端，通知展开显示「暂停 / 下一集 / 停止投屏」3 个动作；通知栏点「暂停」→ `CastService: notification pause/resume requested state=PLAYING`、接收端 `Pause`、通知动作变「继续」、文本「已暂停 · 00:xx / 01:20 · 代理 :8170」；再次点「继续」→ `notification pause/resume requested state=PAUSED_PLAYBACK`、接收端恢复 `PLAYING`、通知动作恢复「暂停」。证据：`notif-01-playing.txt`、`notif-02-paused.txt`、`notif-04-after-notif-resume.txt`、`03-notif-paused.png`、`04-notif-resumed.png`。
- **通知栏下一集**：长片第 2 集播放中通知栏点「下一集」→ `CastService: notification next requested`、`SiteView: manual next requested source=notification`、`manual next play_ok`、`CastService: switchMedia gen=4`；接收端先 `Stop` 旧会话再 `SetAVTransportURI/Play` 新一集；进入最后一集后 `page next available=false`，通知动作自动减为「暂停 / 停止投屏」（隐藏「下一集」），面板「下一集」按钮禁用。证据：`logcat-notif-next-full.txt`、`logcat-current.txt`、`logcat-panel-next-full.txt`。
- **通知栏停止投屏**：通知栏点「停止投屏」→ `notification stop requested` → `session end kind=notification gen=5 pos=45000 reason=投屏已在通知栏停止，回到本地播放`；通知从 `dumpsys notification` 消失、代理端口 8170 关闭、`agentos:cast` WakeLock 记录 `REL`、WifiLock 移除、UI 回到本地界面。证据：`logcat-notif-stop.txt`。
- **点击通知回到播放页**：按 Home 到桌面（`topResumedActivity=NexusLauncherActivity`）后展开通知点正文「正在投屏到 AgentOS 投屏」→ `topResumedActivity=com.agentos.vmprobe.testcast/com.agentos.vmprobe.SiteView`，回到原播放页且投屏不断。证据：`logcat-notif-content-click.txt`、前台化前后 `dumpsys activity activities`。
- **补验 3.5.116 面板手动「下一集」**：长片第 1 集点面板「下一集」→ `SiteView: manual next requested source=panel` → `manual next play_ok, waiting media change` → `CastService: switchMedia gen=2`；接收端日志旧会话 `Stop` 后新会话 `SetAVTransportURI`/`Play`；页面切到「第2集 · ?long=2」，通知重新显示「下一集」且面板按钮可用；再次点击切到「第3集 · ?long=3」，随后通知隐藏「下一集」、面板按钮 `enabled=false`。证据：`logcat-panel-next-full.txt`、`logcat-panel-next2-partial.txt`、`07-panel-manual-next-ep2.png`、`ui07-panel-next-ep2.txt`、`notif-06-panel-next-later.txt`、`notif-07-panel-next-ep3.txt`。
- **低电保护联动停投屏（真实投屏中）**：投屏第 3 集播放到约 35s 时 `adb shell dumpsys battery unplug` + `dumpsys battery set level 8` + `dumpsys battery set status 3`（低于阈值 20 且未充电）→ `CastService: low-battery broadcast detected during casting` → `low-battery stop requested: 低电量已停止投屏，已回到本地播放` → `session end kind=low_battery gen=4 pos=35000`；接收端收到 `Stop`（06:59:00.413）、`CastService service destroy`；`dumpsys notification` 无 testcast 通知、`/proc/net/tcp` 无 8170、`dumpsys power` 显示 `REL agentos:cast`（06:58:59.579）、`dumpsys wifi` 无 `agentos:cast`；UI 弹窗「低电量已停止投屏 / 低电量已停止投屏，已回到本地播放。充电或电量恢复后可手动重新投屏。」，本地播放恢复到 00:35。证据：`logcat-lowbattery2.txt`、`09-lowbattery-dialog.png`。
- **低电保护期间禁止新建投屏**：保持低电未充电，点「投屏」→「投上次设备」→ 弹窗「低电保护中 / 当前电量低于保护阈值且未充电，已禁止新建投屏。请先充电或等电量恢复后再手动投屏。」，日志 `SiteView: cast blocked: low battery protection`，无 CastService 启动/通知/代理端口。证据：`logcat-lowbattery-block.txt`、`10-lowbattery-blocked.png`。
- **恢复后不自动恢复投屏、可手动重新投**：`dumpsys battery set level 50 / status 3` 后等待 3s 无任何 CastService 自动启动（`after-recover-auto-check: (no cast auto-start)`）；随后手动点「投屏」→「投上次设备」成功 `CastService: service create` / `session start gen=1`（07:07:02），说明充电/电量恢复不自动拉回投屏但允许用户手动重投。证据：`logcat-recovered-manual-cast.txt`。
- **3.5.116 回归（保留）**：
  - 自动连播：`/mock-auto-mp4.html?ep=1` 投真实接收端，ep1→ep2→ep3 自动换集，第三集 `next_fail nonext` 后 `auto_next_end` 弹「投屏已结束 / 当前已是最后一集或没有下一集…」。证据：`logcat-reg-auto-mp4.txt`、`11-reg-auto-last-ended.png`。
  - 开关关闭：面板取消勾选「播完自动连播下一集」（`cast auto-next pref=false`，`cast_prefs.xml autoNext=false`），自然播完 `natural end detected gen=1 autoNext=false pos=3000 dur=3000` → `session end kind=completed`，无 auto-next。证据：`logcat-reg-toggle-off.txt`、`12-reg-toggle-off.png`。
  - 手动停止：长片 `/mock-play-mp4.html` 点面板「停止」→ `session end kind=manual gen=2 pos=7000`，无 auto-next，回本地「本地播放就绪 · 时长 80s」。证据：`logcat-reg-manual-stop.txt`。
  - 失败/提前停止回退：长片播放到 55s 用 SOAP `Stop` 让接收端提前停止 → `GENA event state=STOPPED` → `cast session failed: 接收端已停止播放` → `session end kind=interrupted gen=2 pos=55000`，UI「投屏中断 / 接收端已停止播放 / 已自动切回本地播放，保留进度 00:55。」，无 auto-next。证据：`logcat-reg-early-stop.txt`、`14-reg-early-stop.png`。
  - `DplayerSyncTest`：14/14 PASS（dplayer 模板仍为 3.5.116，本轮未改 dplayer，老站点同步回归通过）。
- **clean 构建**：`versionCode 408` / `versionName 3.5.117`，`build-35117/app/outputs/apk/debug/app-debug.apk` `191,991,067 B`，SHA-256 `b692c3d597ae2fdda1e4431ac69e301d91b2835b546f263e6ff7e542f86476f4`（arm64-v8a，包名 `com.agentos.vmprobe`，minSdk 26 / targetSdk 28），日志 `artifacts/cast117-test/build-clean-35117.log`；分卷 `artifacts/apk-parts-3.5.117/`（12 卷 + `apk-manifest.json`，recombine True）。
- **发布**：主仓 commit/tag `v3.5.117` 已推送；Gitee Release https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.117 上传 12 卷 + `apk-manifest.json`，匿名逐卷校验（`artifacts/_verify_35117.py`，日志 `_verify_35117.log`）12 卷大小/SHA-256 一致、重组总大小与完整 SHA-256 一致，`all_ok True`；按 1 GB 仓库附件配额清理 v3.5.116 旧 13 个 APK 附件（保留 `v3.5.116.zip`、`v3.5.116.tar.gz` 与本地备份）。
- **文档**：README（P233）、`tools/roadmap-remaining.md`（第 87 行）、`tools/casting-research.md`、`dist/app-update.json`、`tools/release-3.5.117.md` 已回填；新增 `tools/night-regression-3.5.117.md` / `.ps1`（覆盖 3.5.117 通知栏控制、低电保护联动与 3.5.111~3.5.116 回归）。

## 剩余项与限制

- 五号机 `2020ba9a` 仍离线，3.5.111~3.5.117 主 App 真机回归未执行，夜间清单见 `tools/night-regression-3.5.117.md` / `.ps1`；release/roadmap 的「五号机待补测」标注如实保留。
- 本轮验证在 AVD（x86_64）+ 测试壳（`com.agentos.vmprobe.testcast`，不含 MainActivity/完整 rootfs UI）+ AVD 内真实 `AgentOS 投屏` 1.0.2 接收端完成；低电停投屏通过生产代码 `CastService` 电池广播/轮询兜底与 `SiteView` 拦截验证，`MainActivity.triggerLowBattery()` 调用 `CastService.stopForLowBattery()` 的完整低电停服页面流程与 `PowerGuard.markActive` 联动留待五号机真机回归；该路径已编译通过并写入夜间清单。
- Android 13+ 通知权限：AVD 安装时已授权；未授权场景沿用投屏前权限申请，五号机按夜间清单验证允许/拒绝两条路径。
- 通知栏 3 个动作在 Android 12+ 折叠态可能被系统合并/截断，展开通知可见全部动作；通用电视/盒子仍以正确上报 `PLAYING`→`STOPPED` 与 GENA 为前提。
- 本轮未重跑 DASH/FLV/MKV 全格式回归（3.5.116 已验证通过，本轮改动不涉及格式/代理协议）；五号机夜间清单保留全格式回归项。

## 发布记录

- 代码提交：`f79a4d2`（`feat(cast): 3.5.117 投屏通知栏暂停/继续/下一集/停止控制 + 低电保护联动停投屏与禁止新建投屏`，6 files changed +348/-22）
- Tag：`v3.5.117`（annotated，已推送 origin master）
- Gitee Release：ID `1530346`，https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.117
- 附件（15）：`v3.5.117.zip`、`v3.5.117.tar.gz`（源码归档）+ `apk-manifest.json`（id 4406466）+ `apk.part0`~`apk.part11`（id 4406469/4406471/4406473/4406480/4406483/4406485/4406492/4406495/4406498/4406500/4406506/4406507）
- 匿名逐卷校验：`artifacts/_verify_35117.log`，12 卷大小与 SHA-256 全部 `True`，重组总大小 191,991,067 B、完整 SHA-256 `b692c3d597ae2fdda1e4431ac69e301d91b2835b546f263e6ff7e542f86476f4` 一致，`all_ok True`
- 旧附件清理：Gitee 仓库 1 GB 附件配额所限，通过编辑页删除 v3.5.116 的 13 个 APK 附件（id 4404548/4404549/4404551/4404554/4404564/4404567/4404571/4404572/4404575/4404578/4404580/4404584/4404585），v3.5.116 仅保留 `v3.5.116.zip`、`v3.5.116.tar.gz`，本地备份 `artifacts/apk-parts-3.5.116/` 保留；`artifacts/_del_35116.log`、`artifacts/_upload_35117.log` 存证
- 分卷：`artifacts/apk-parts-3.5.117/`（12 卷 + `apk-manifest.json`，recombine True）；下载校验副本 `artifacts/apk-parts-3.5.117-dl/`
