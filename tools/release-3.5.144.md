# Release 3.5.144 — vivo 后台弹出引导 + 低电自动恢复/队列重启恢复 + 接收端 1.0.15

> 版本：主 App **3.5.144 / versionCode 435**；接收端 **1.0.15 / versionCode 16**。
> 日期：2026-12-30。真机与遗留详见 `tools/night-regression-3.5.144.md`。

## 主 App 3.5.144 改动

1. **低电自动恢复（滞回）**
   - 新增纯 JVM `LowBatteryPolicy`：`HYSTERESIS=5`、`restoreLevel=min(100, threshold+5)`、`restoreReady = present && charging && level >= restoreLevel`；`PowerGuard.castBlockedByPower` 改用 `restoreReady`。
   - `MainActivity.evaluateLowBattery`：低电保护 active 且 `restoreReady` 时 toast「正在自动解除低电保护并恢复服务」，`lowBattAutoDispatched` 防重，自动调用 `restoreLowBatteryServices(true)`；未到恢复线重置提示/派发标记；日志区分「自动/手动」；UI 文案改为「充电且电量≥恢复线 X% 自动恢复」。
2. **maccms 一次拉起完整服务栈**
   - `Templates.maccmsAfter` 生成的 `/opt/maccms10/start-all.sh`：先 `pkill` 残留 mariadbd / 删除 `@agentos-mysql` / `setsid mariadbd ...` 等待最多 40s 并做 DB-ready 检查。
   - `MainActivity.restartSvcCmd` 对 start3 含 `/opt/maccms10/start-all.sh` 的服务前置 `maccmsDbBootstrapCmd()`（探测 `mariadb --socket=@agentos-mysql -uroot -N -e 'select 1'`，未就绪则清理并启动 MariaDB 等最多 40s）；`restartAllServices` 同路径。
3. **安装队列进程重启恢复**
   - `TplRun` 新增 `volatile boolean interrupted` 并持久化 `interrupted`。
   - `loadTplTasksIfNeeded`：孤儿 `RUNNING` → `FAILED + interrupted=true +「已中断 · 可重试」`（error 写明停在百分比）；`QUEUED` 保留，text「排队中（上次进程中断，待自动继续）」，写回盘。
   - `onResume` post 一次性 `recoverTplQueueOnResume()`：对持久化 `QUEUED` 且 `worker==null` 的任务逐个 `retryTplTask` 重建 worker 串行续跑，写日志「安装队列恢复」；失败保留明确状态。
   - `tplTaskStateLabel`/`tplTaskColor` 展示中断态；`retryTplTask`/`installTemplateGo` 复用条目时清 `interrupted`。
4. **LanPortal vivo 接收端提示**
   - `castUiHtml` 新增 `#castVivoTip` 提示条、`isVivoDevice(d)`（model/name/displayName/originalName/alias 含 vivo）、`updateVivoTip()` 并随设备选择刷新；`screenState` 对 vivo 当前设备追加「若 vivo 接收端在后台不显示画面，请允许『后台弹出界面 / 全屏通知』或先打开 AgentOS 投屏」；`probeBtn` 诊断追加「发现 N 台 vivo 接收端…」。
5. 版本号：`app/build.gradle.kts` 435 / 3.5.144。

## 接收端 1.0.15（vc16）改动

- **权限引导**：新增 `ReceiverPermissions.kt`：`canDrawOverlays`、`canUseFullScreenIntent`（SDK>=34）、`canShowInBackground`、`isIgnoringBatteryOptimizations`、`notificationsEnabled`（SDK>=24 `NotificationManager.areNotificationsEnabled`）、`statusLine` 中文状态（上层显示/后台弹出、全屏通知、电池优化、通知）、`openOverlaySettings`/`openFullScreenIntentSettings`/`openBatteryOptimizationSettings`/`openNotificationSettings`/`openAppDetails`。
- **异步有界日志**：`DiagLog` 新增异步有界轮转文件 sink（`ArrayBlockingQueue<String>(256)` 非阻塞 offer、单线程 daemon 写 `files/logs/cast-receiver.log`、4096B 批量、256KiB 轮转 `.1`、无 fsync）；`ReceiverService.onCreate` 启动 sink 并记录权限状态。
- **健康/诊断**：`ReceiverService.logHealth()` 随 LAN 轮询（60s/5s）记录 pid/state/heap/缓存可用空间/权限/sink 队列；`rendererDescription().modelName` 去重厂商前缀（避免 `vivo vivo X21A`）。
- **前台恢复增强**：前台常驻通知固定在低优先级 `receiver` 频道；全屏通知改为独立通知 ID `FSI_NOTIFICATION_ID=3` 发布到 `IMPORTANCE_HIGH` 的 `receiver_playback` 频道（修复同 ID 改频道不触发 FSI 的问题）；`surfacePlayerActivity` 未授权时记录中文诊断日志；FSI 允许但解锁态系统不拉起时由引导卡说明。
- **首页引导 UI**：`MainActivity.buildCards()` 顶部按 `!canDrawOverlays` 显示「⚠ 后台弹出界面未授权（点此去授权）」卡（区分 FSI 已允许/未允许的中文说明，含 TRANSITIONING/只出声不显示画面说明）；`!isIgnoringBatteryOptimizations` 显示「⚠ 后台可能被系统冻结（点此允许后台高耗电）」卡；`!notificationsEnabled` 显示「⚠ 通知权限未授权（点此开启通知）」卡；`showBackgroundPermissionDialog` 三选项中文对话框；`showBatteryOptimizationDialog` 中文说明→系统请求忽略电池优化页；`onResume`/`onRequestPermissionsResult` 权限变化自动 `renderCards()`；`diagnosticHeader`/诊断行追加权限与 `DiagLog.fileSinkStatus()`。
- **Manifest**：新增 `USE_FULL_SCREEN_INTENT`、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`（`POST_NOTIFICATIONS` 原有）。
- 版本号：`cast-receiver/app/build.gradle.kts` 16 / 1.0.15。

## 构建与产物（clean 离线）

- 主 App：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35144.gradle --console=plain --no-daemon`
  - 日志 `artifacts/3.5.144-main/clean-build.log`（BUILD SUCCESSFUL）。
  - APK `build-35144/app/outputs/apk/debug/app-debug.apk`：**192,161,084 B**，SHA-256 `45C20771F915B2FD7A7C2AAEC5B1D2D189711E5E526A3ECB9751A3D73C3EB6FF`，MD5 `114CB8C3214463D7D2947559278A726D`；aapt 复核 `com.agentos.vmprobe` versionCode **435** / versionName **3.5.144**。
  - 分卷：`artifacts/apk-parts-3.5.144/`（manifest + `apk.part0`~`apk.part11`，12 卷/16MiB），重组 `parts 12 total 192161084 sha256 45c20771…3eb6ff`、`recombine 192161084 True`（`artifacts/3.5.144-main/split.log`）。
- 接收端：`gradlew.bat :app:assembleDebug --offline --console=plain --no-daemon`（`artifacts/castreceiver-1.0.15/build8.log` 最终 BUILD SUCCESSFUL；build5~8 为 1.0.15 迭代，最终以 build8 为准）。
  - APK `artifacts/castreceiver-1.0.15/AgentOS-CastReceiver-1.0.15.apk`：**7,140,940 B**，SHA-256 `9C42AD4324C7BC65DA40C02CFC351F1DADDD1EE4C67CDB811987597DED200636`，MD5 `5A0903AF8AD378DDD3AD0AFB36603137`。
  - `:domain:test` 离线执行 exit 0（FROM-CACHE，83 tests，`artifacts/castreceiver-1.0.15/domain-test.log`）。

## 真机验证摘要（2026-12-30 21:00~22:30，在线物理机 5 台：2020ba9a / 平板 A3FEUN4104H03842 / d803a8e7 / V2055A / X500）

- **安装/哈希**：主 App 3.5.144/435 四台（2020/pad/d803/V2055A）安装，`sha256sum base.apk` 均 `45c20771…3eb6ff`；X500 按约束只装接收端 1.0.15。接收端 1.0.15 最终构建五台 `md5sum base.apk` 均 `5a0903af8ad378ddd3ad0afb36603137`；测试期间媒体音量压 0/静音。
- **权限引导**：d803（Android 9 vivo）首页显著未授权卡 + 中文三选项对话框 + 跳 `Settings$AppDrawOverlaySettingsActivity`（vivo 开关 `enabled=false`）+ 返回后卡仍保留不误报；2020 首页同样显示未授权卡；平板/V2055A（Android 14 全屏通知已允许）首页顶部显示「后台弹出界面未授权」引导卡并说明 FSI 解锁态限制；V2055A 允许「忽略电池优化」后电池卡消失、诊断显示 `电池优化=已忽略（后台高耗电已允许） · 通知=已允许`。证据 `artifacts/3.5.144-real/perm/`。
- **V2055A D 状态根因/缓解**：`/proc/<pid>/cgroup` 为 `4:freezer:/frozen`，是 vivo freezer 冻结后台进程而非磁盘 IO/日志/Media3 写盘（`V2055A-dstate/proc.txt`、`cgroup.txt`）；白名单前压测 0/12、SOAP 超时；允许后台高耗电后 cgroup `/`、`S`，从 2020 后台投 `demo-video.mp4`：`正在播放`、SOAP 200 `RelTime 0:00:06`、停止 `stopped:true`（`V2055A-dstate/V2055A-stress-detail.txt`、`perm/V2055A-bg-allowed.png`）。**但** `mCurrentFocus` 仍为 vmprobe，Android 14 FSI 已允许且通知已允许、分离高优先级频道后仍未自动拉起 `PlayerActivity`，判定为 vivo 解锁态后台启动/FSI 拦截，已用引导卡提示并如实记录为限制。
- **低电自动恢复（2020）**：`dumpsys battery` 设 35% 未充电 → 触发低电保护，停 30 个（28 停止 + 2 仍在线）；42% 充电仍保持保护（低于恢复线 45%）；46% 充电 → 日志「满足恢复线 45%，自动恢复服务」→ 100s 后「低电保护已解除：恢复 28 个服务（已起来 28 个）；跳过：Gatus/Syncthing(已在运行)」，`active=false`，8091 `/` 200、`/index.php/vod/type/id/1.html` 200/10846 B 带片库标题，`mariadbd`/`nginx`/`php-fpm` 进程存活（`artifacts/3.5.144-real/lowbatt/`）。`dumpsys battery reset` 已恢复。注：`index.php/ajax/data?mid=1&limit=2` 返回 500，mariadb 日志显示历史遗留表 `maccms10.mac_agentos_search_meta` crashed（非本版引入，记录待修）。
- **平板安装队列重启恢复**：真实旧数据 `tpltasks_v1.xml` 中 maccms `running/4%` 首启迁移为 `failed/pct=4/text=已中断 · 可重试/interrupted=true`，UI 服务商店「安装任务 · 4 项」显示「已中断 · 可重试」+ 原因 + 重试；受控注入 running+2 queued 后重启，日志「安装队列恢复：上次进程留下 2 个排队任务，自动重建执行器并串行继续」，队列自动串行处理：dufs 完成并登记服务，phpsysinfo 继续 apt 安装（UI 12%、`同一时刻只装 1 个 · 安装中 1 · 已完成 2 · 失败 1`），任务不丢、商店未闪退/重排（`artifacts/3.5.144-real/tablet-queue/`）。
- **主机 harness**：`Fix35144Harness` 39/39 PASS（`artifacts/3.5.144-integration/hostmatch/hostmatch-rerun.log`）。

## 已知局限 / 未完成（保留夜间清单）

- V2055A 解锁态后台投屏只出声/正常 SOAP，但 `PlayerActivity` 不自动到前台；需用户先打开 AgentOS 投屏或系统允许「后台弹出界面/显示在其他应用上层」（vivo 设置页可能不可开启）。
- d803 Android 9 vivo 系统设置页 `显示在其他应用上层` Switch 为禁用，普通用户无法通过该页授权；接收端保留提示卡不误报。
- 接收端 1.0.15 最终哈希（MD5 `5a0903af…`）后未重跑 86 项 E2E/字幕 16 项/轨道面板/SetNext/OSD/GENA/诊断导出；3.5.139/140/141/142 真机 UI、跨机矩阵、2020 maccms 自动下一集、d803 高级项、平板 phpsysinfo 最终状态尚未在本轮完成，详见 `tools/night-regression-3.5.144.md`。
- maccms `mac_agentos_search_meta` 表 crashed 为历史数据问题，未在本轮修复。

## 发布

- 主仓 commit/tag/push：`3.5.144: vivo background-popup guide + receiver 1.0.15 + low-battery auto restore/hysteresis + maccms full-stack bootstrap + tpl queue crash recovery`；annotated tag `v3.5.144`；Gitee Release `v3.5.144`（主 APK 12 分卷 + manifest，按惯例清理旧附件保留最近两版）。
- 接收端仓 commit/tag/push：tag `castreceiver-v1.0.15`；Gitee Release 附件 `AgentOS-CastReceiver-1.0.15.apk` + `SHA256SUMS.txt`。
- `dist/app-update.json`：435 / 3.5.144，apkUrl `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.144`。

### 发版回填（校验）
- 主仓 `v3.5.144` Gitee Release 已发布并校验：13 个附件（`apk-manifest.json` + `apk.part0`~`apk.part11`），页面可见全部下载链接；匿名 HEAD `.../releases/download/v3.5.144/apk.part11` 200 / `7,611,708 B`。为腾出仓库附件配额已清理 `v3.5.143` 旧附件（当前仓库仅保留 `v3.5.144` 附件，`v3.5.142`/`v3.5.141` 此前已无附件）。
- 接收端 `castreceiver-v1.0.15` Gitee Release 已发布并校验：附件 `AgentOS-CastReceiver-1.0.15.apk` + `SHA256SUMS.txt`，匿名 HEAD APK 200 / `7,140,940 B`。发布过程中误建的 `v3.5.143` 发行版与 tag 已删除清理。
