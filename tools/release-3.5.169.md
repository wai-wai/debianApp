# 3.5.169 / 460 发布说明：睡眠定时新增「本集播完停止」

日期：2027-01-02。主 App `3.5.169 / 460`；接收端保持 `1.0.35 / 36`（不改不重发，无协议/权限改动）。

## 一、包信息

- 主 App `com.agentos.vmprobe`，versionName `3.5.169` / versionCode `460`，minSdk 26 / targetSdk 28。
- `AgentOS-3.5.169-debug.apk`：**192,402,898 B**，SHA-256 `555931b2fffeed81dca6ad3a5d3603a44e360b2ae16a4bc72bf26d9a09b92e56`，MD5 `412f9d66c622a561ad5b59d93cadb076`。
- 12 分卷（16 MiB/卷）+ `apk-manifest.json`，本地重组 SHA-256 与整包一致（`split.log`：`recombine 192402898 True`）；分卷目录 `artifacts/apk-parts-3.5.169/`，附件清单 `artifacts/3.5.169-main/upload-files.json`。
- clean 离线构建：`gradlew.bat --offline --init-script artifacts/_build35169.gradle clean :app:assembleDebug --no-daemon`，**BUILD SUCCESSFUL in 1m 33s**（`artifacts/3.5.169-main/build.log`）。
- 权限与 3.5.168 完全一致：aapt manifest 14 项 uses-permission（`badging.txt`），无新增危险权限、无 `.so`。
- 接收端保持 `1.0.35 / 36` 不变。

## 二、改动

1. **入口/交互**：
   - 主 App 睡眠定时弹窗（迷你条/通知动作/中断卡进入）首项新增「本集播完停止（不自动连播下一集）」，标题第二行「本集播完将自动停止」；预设 15/30/60/90 分钟、自定义 1–180 分钟、关闭定时保持原有索引与行为。
   - 已设置 EOI 时，迷你条显示「本集播完将自动停止」+「取消定时」；通知正文拼接 EOI 状态；LanPortal「正在投屏」面板下拉新增 `end_of_item` 选项、状态显示「本集播完将自动停止」、按钮「取消本集播完停止」。
   - `/api/cast/sleep` 支持 `mode` 参数与 EOI 设置/查询/取消；`mode=end_of_item` 或 `action=end_of_item/eoi/set_end_of_item` 均可设置；无活动会话返回 409 中文提示；状态新增 `mode`/`endOfItem`（`duration`/`end_of_item`）。
2. **语义**：
   - 仅当前活动投屏生效。当前媒体自然播放结束（`CastService.handleNaturalEnd`，由播放器自然结束事件驱动）时，若运行态为 EOI，经 `CastSleepTimerPolicy.naturalEndDecision` 判定后调用 `endSession("sleep_end_item", "睡眠定时：本集播完")`：发送 Stop、历史结果 `stopped`、记录结束位置与原因「睡眠定时：本集播完」，队列与历史保留可手动续播。
   - 不自动连播下一集：不进入 AutoNext/列表循环/后台预载；`LanCastBridge` Active 标记 `sleepEndOfItem` 时阻断 `nextUrl` 预载与提升，向接收端发送 `clearNextAVTransportURI`，并忽略旧预载完成回调；`maybeEnqueueRestorePrefetch`/`replayPendingRestorePrefetchInternal` 遇 EOI 取消队列返回；不触发换设备续播/中断卡。
   - 显式切集/新投屏/手动停止/低电保护/取消定时清理 EOI 并恢复预载；与墙钟定时互斥，先到者生效并清理状态；重复 completed 事件幂等（同一历史/重复事件不二次停止），跳过/失败/重试不触发。
   - 进程被杀/START_STICKY 重建/强停后重开沿用 3.5.168 启动恢复：`CastSleepStore` 持久化 v2 记录（`v2|base64url(sessionKey)|end_of_item|0|0|setAt`），`reconcile` 对同会话活动 EOI 返回 `ACTION_ARM`（不按墙钟 STOP），无活动/错会话静默清理；恢复/重连成功后重新应用预载阻断。
3. **策略/持久化**：
   - `CastSleepTimerPolicy` 升级 v2：`VERSION=2`，模式 `duration`/`end_of_item`（`normalizeMode` 支持 `end_of_item/end-of-item/endofitem/end/item_end/end_item/eoi/this_end/endafter`，非法回退 `duration`）；新增 `createEndOfItemTimer`、`isEndOfItemMode/isEndOfItem/isDuration`、`remainingFor`、`statusTextForMode`、`cancelMessageFor`、`naturalEndDecision(runtime, activeSessionKey, active, historyAlreadyRecorded, duplicateEvent)`、`chainCancelReason(kind)`；EOI 常量 `KIND_END_OF_ITEM=sleep_end_item`、`END_OF_ITEM_STOP_REASON=睡眠定时：本集播完`、`END_OF_ITEM_STATUS=本集播完将自动停止`、设置/取消/链取消中文文案；`isExpired` 对 EOI 恒 false；`encode` 对 EOI 的 deadline/minutes 非 0 返回空；`decode` 兼容旧 v1 五段记录升级为 v2 duration，未知版本/非法模式/字段不匹配/超长/损坏返回 null；`shouldBlockAutoNext` 增加 `sleep_end_item` 等。
   - `CastHistoryStore.resultFromKind` 将 `sleep_end_item`/`sleep_item_end`/`end_of_item` 归一为 `stopped`。
   - `CastService` 新增 `sleepMode` 运行态、`Snapshot.sleepMode/sleepEndOfItem`、`SleepOutcome.mode/endOfItem`、`setSleepTimerEndOfItem()`/`setSleepTimerEndOfItemForBridge()`、`notifySleepEndOfItemReceiverAdvanced()`、`applySleepEndItemModeToBridge`、`isSleepEndOfItemRuntime`、`runtimeSleepTimer`；`handleNaturalEnd` EOI 判定；通知/重连/恢复文案 EOI 状态；`clearSleepTimer("end_"+kind)` 等清理保留。
   - `LanCastBridge` Active 新增 `sleepEndOfItem`，`syncOnce`/`promoteToNextLocked`/`firePrefetch`/`restoreDirectSession`/`onRestorePrefetchReplay` 预载阻断与恢复，`applySleepEndOfItemMode`；`SleepResult` 新增 `mode/endOfItem`，`sleepAction(ctx, action, minutesRaw, modeRaw)` 4 参数重载；`statusJson` 新增 `sleepMode/sleepEndOfItem` 与 EOI `sleepStatusText`。
   - `LanPortal` Host.castSleep 3 参数默认兼容、`/api/cast/sleep` 读取 mode 与 action 别名、响应增加 `mode/endOfItem`、前端 `castSleepSel` 新增「本集播完停止」选项与 EOI 显示/取消逻辑；`MainActivity`/`LanPortalKeepAliveService` 实现 3 参数转发；`CastMiniBar` EOI 状态行与取消按钮。

## 三、主机测试（纯 JVM）

- 新增 `CastSleepTimerHarness`：**225 PASS / 0 FAIL**（`artifacts/3.5.169-main/cast-sleep-timer-harness.log`）——旧 135 项回归 + 模式枚举/别名/非法回退、EOI 创建与文案/标签/取消文案/链取消原因、`reconcile` EOI 保留、`naturalEndDecision` 触发/重复幂等/非活动/错会话/历史已记录/与墙钟互斥、v2 EOI 编解码与损坏回退/旧 v1 兼容、静态接线校验。
- 回归（3.5.169 `CastSleepTimerPolicy` class 覆盖旧 harness class）：`CastDeviceSwitchHarness` **63/0**、`CastInterruptedSwitchHarness` **116/0**、`CastHistorySwitchHarness` **107/0**、`CastFailureHintPolicyHarness` **168/0**、`CastSenderIdentityHarness` **25/0**（日志 `artifacts/3.5.169-main/cast-*-harness.log`）。

## 四、Gitee Release 与附件

- 主 App：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.169`，标题 `v3.5.169 睡眠定时新增本集播完停止发版`。
- 13 个附件：`apk-manifest.json`（attach `4513871`）+ `apk.part0`..`apk.part11`（attach `4513873,4513875,4513876,4513878,4513882,4513883,4513889,4513891,4513894,4513896,4513900,4513904`）。
- 匿名逐卷校验：`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192402898 manifest_sha256=555931b2fffeed81dca6ad3a5d3603a44e360b2ae16a4bc72bf26d9a09b92e56`（`artifacts/3.5.169-main/release-verify.log`、`upload.log`、`finish.log`、`submit.log`）。
- 配额处理：清理 v3.5.168 旧 13 附件（`cleanup-35168.log` 剩 0，Release 页面保留），再上传并绑定 v3.5.169；本地 `artifacts/3.5.168-main/AgentOS-3.5.168-debug.apk` 保留。接收端无新 Release。

## 五、真机验证（2027-01-02，KBUS 3.5.169/460 → d803 接收端 1.0.35/36，全程音量 0/静音）

- 脚本 `artifacts/3.5.169-main/eoi_e2e.py`，日志 `eoi-device-e2e.log`，截图 `artifacts/3.5.169-main/01_*`–`13_*`。
1. **API 校验（无活动投屏）**：`set + mode=end_of_item + minutes=0/999`、`mode=garbage` 均 HTTP 409「当前没有进行中的投屏，无法设置定时停止」；`status` 返回 `mode:"duration", endOfItem:false, active:false`。
2. **T1 自然结束 EOI**：
   - 启动 `casttest/v1.mp4` 队列 v1/v2/v3、`mode=seq`，`nextPrefetched=true`、queue 3 项。
   - `POST /api/cast/sleep action=set&mode=end_of_item` HTTP200：`ok:true, active:true, mode:"end_of_item", endOfItem:true, minutes:0, deadlineMs:0, statusText:"本集播完将自动停止", message:"已设置本集播完停止：本集播完将自动停止，不会自动连播下一集"`；`sleepTimerActive=true, sleepMode=end_of_item, sleepEndOfItem=true, nextPrefetched=false`，queue 三项保留、v2 `prefetched:false`。
   - KBUS 迷你条显示「定时停止 | 本集播完将自动停止 | 取消定时」（`01_kbus_eoi_minibar.png`）；点击「定时停止」弹窗含「本集播完停止（不自动连播下一集）」（`02_kbus_eoi_dialog.png`，`DIALOG_HAS_EOI=True`）。
   - seek 70000 后自然播到 80000：`active=false`，`lastEnd={reason:"stopped",detail:"睡眠定时：本集播完",title:"v1.mp4"}`、`interrupted=false`；无 v2 起播；历史最新 `lp-mydxcuzg-1`：v1、result `stopped`/「已停止」、reason「睡眠定时：本集播完」、positionMs 80000、mediaDurationMs 80000、queue 三项保留、switchable/replayable true（`03_kbus_after_eoi_stop.png`、`04_d803_after_eoi_stop.png`）。
3. **T2 force-stop/重开恢复 EOI**：
   - 新会话 v1 队列，`POST action=set_end_of_item` HTTP200 等同 EOI，`nextPrefetched=false`（`05_kbus_t2_eoi_set.png`）；`am force-stop com.agentos.vmprobe` 后 `pidof` 空（脚本 `set_eoi2` 因强停后立即查状态连接被拒抛异常，随后手动 `monkey` 重开）。
   - 重开恢复（约 12:33:43）：`active=true`、`state=PLAYING`、`pos=68000/80000`、`restoreMessage=上次投屏恢复成功：视频 · v1.mp4 · 进度 01:06 · 耗时 208ms · 已同步会话`；`sleepTimerActive=true, sleepMode=end_of_item, sleepEndOfItem=true, sleepStatusText=本集播完将自动停止, nextPrefetched=false`（`06_kbus_t2_reopened_eoi.png`）。
   - seek 70000 后自然结束：`active=false`；`lastEnd={reason:"stopped", detail:"睡眠定时：本集播完"}`；历史 `lp-mydxdzlc-2` result stopped、reason 同上、positionMs 80000、queue 三项保留；无 v2 自动连播（`07_kbus_t2_after_eoi_stop.png`、`08_d803_t2_after_eoi_stop.png`）。
4. **T3 取消后恢复自动连播**：
   - 新会话 v1 队列，EOI set 后 `nextPrefetched=false`（`09_kbus_t3_eoi_set.png`）。
   - `POST action=cancel` HTTP200：`active:false, mode:"duration", endOfItem:false, hadTimer:true, message:"已取消本集播完停止，自动连播保持原有设置"`；1s 后 `sleepTimerActive=false, sleepEndOfItem=false, nextPrefetched=true`（v2 重新预载，`10_kbus_t3_cancelled.png`）。
   - seek 70000 后自然结束自动推进 v2（index=1）：`T3_AUTO_NEXT_ADVANCED=True`；历史 `lp-mydxg2hh-1` v1 result `completed`/原因「已播完，队列自动推进至下一项」（`11_kbus_t3_auto_next_v2.png`、`12_d803_t3_auto_next_v2.png`）；随后 stop final，接收端回首页（`13_d803_final_home.png`）。

## 六、设备升级与最终核对

| 设备 | 主 App 3.5.169/460 安装 | 最终核对 | 备注 |
| --- | --- | --- | --- |
| KBUSQGGE998HH6R4 | 12:30:35 | **PASS**：main SHA `555931b2…9b92e56`、权限 14 项（+系统隐式 `ACCESS_MEDIA_LOCATION`）、接收端 1.0.35/36 SHA `d90db958…4de128`/权限 12 项、Muted+0、desc 200/1786 B、首页前台 | E2E 发送端；电量 100% |
| 2020ba9a | 12:35:29 | **PASS**：main/recv SHA 一致、权限 14/12 项（`READ_EXTERNAL_STORAGE: restricted=true` 解析为存在，+系统隐式 `ACCESS_MEDIA_LOCATION`）、Muted+0、desc 200/1778 B、首页前台 | 接收端 1.0.35 12:35:49；收尾清理见下；电量 96% |
| V2055A（固定无线 `.141`） | 12:43:55 | **PASS**：main/recv SHA 一致、权限 14/12 项（Android 14 隐式 `READ_MEDIA_*`/`ACCESS_MEDIA_LOCATION`）、Muted+0、desc 200/1778 B、首页前台 | 电量 86% |
| 平板 HEY2-W09（固定无线 `.142`） | 12:48:02 | **PASS**：main/recv SHA 一致、权限 14/12 项（Android 15 隐式 `READ_MEDIA_*`/`ACCESS_MEDIA_LOCATION`/`GET_INSTALLED_APPS`）、Muted+0、desc 200/1790 B、首页前台 | 荣耀风险确认→继续安装→密码 250601；电量 100% |
| d803a8e7 | 日志 `install_d803_main.log` 确认 `versionName=3.5.169 / versionCode=460`（12:42:27） | **未完全核对**：安装后 USB 从主机 PnP/adb 消失（无线 5555 未开启），最终脚本无法采集 SHA/权限/截图；`http://192.168.0.3:49152/desc.xml` HTTP 200（1777 B） | 如实记录，待恢复 USB/无线 ADB 后补采；不计为最终 PASS |

- **2020ba9a 收尾清理**：`cast_manual_devices.xml items=[]`；`cast_prefs.xml` 仅正常 `AgentOS-HEY2/192.168.0.142`；`cast_device_meta.xml` 仅 4 台真实设备（KBUS/V2055A/d803/PAD）；无注入的手动测试地址 `10.255.255.1:49152`/`192.168.0.254:49152` 与失败 prefs 文件；已 `am force-stop com.agentos.vmprobe`；随后直接升级主 App 3.5.169/460 与接收端 1.0.35/36；最终接收端首页前台截图 `final5_2020_recv_1.0.35.png`。
- 最终核对脚本 `artifacts/3.5.169-main/_final_verify_35169.ps1`，输出 `final5-verify-20270102.txt`；截图 `final5_{KBUS,2020,V2055A,PAD}_main_3.5.169.png`、`final5_{KBUS,2020,V2055A,PAD}_recv_1.0.35.png`。2020 的 `READ_EXTERNAL_STORAGE: restricted=true` 为 dumpsys 同一行的受限标记，已修正解析器按权限名解析为存在；系统隐式额外列出的 `ACCESS_MEDIA_LOCATION`/`READ_MEDIA_*`/`GET_INSTALLED_APPS` 非 APK 新增。
- **清理**：删除过期 `build-35168/` 与 `artifacts/apk-parts-3.5.168/`，保留当前 `build-35169/` 与 `artifacts/apk-parts-3.5.169/`；释放空间见清理记录。
