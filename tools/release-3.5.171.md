# 3.5.171 / 462 发布说明：睡眠定时快捷操作（通知栏「加时 15 分钟 / 取消定时」+ 迷你条快捷加时）

日期：2027-01-02。主 App `3.5.171 / 462`；接收端保持 `1.0.36 / 37` 不改。

## 一、包信息

- 主 App `com.agentos.vmprobe`，versionName `3.5.171` / versionCode `462`，minSdk 26 / targetSdk 28。
- `AgentOS-3.5.171-debug.apk`：**192,419,282 B**，SHA-256 `2dce96d8328f76bde740476ac6a511f2f8a2b9da27cfbce31c801c7a14ab96ef`，MD5 `5b51d35c9dd7eca121b870f14f7f46dd`。
- 12 分卷（16 MiB/卷）+ `apk-manifest.json`，本地重组 `recombine 192419282 True`；`artifacts/apk-parts-3.5.171/`、`artifacts/3.5.171-main/upload-files.json`。
- clean 离线构建：`gradlew.bat --offline --no-daemon --init-script artifacts/_build35171.gradle clean :app:assembleDebug`，最终（正文反馈补丁后）**BUILD SUCCESSFUL in 1m 8s**（`artifacts/3.5.171-main/main-build.log`）。
- 权限与 3.5.170 一致：aapt manifest 14 项 uses-permission（无新增危险权限、无 `.so`）；不改协议/端口/UPnP 控制点；接收端无改动。

## 二、主 App 改动

1. **`CastSleepTimerPolicy` 加时语义**：新增 `EXTEND_MINUTES=15`、`EXTEND_OK/NO_TIMER/END_OF_ITEM/EXPIRED/INVALID` 及中文提示常量（`EXTEND_NO_TIMER_MESSAGE`、`EXTEND_END_OF_ITEM_MESSAGE`、`EXTEND_EXPIRED_MESSAGE`、`EXTEND_AT_LIMIT_MESSAGE`）；新增 `ExtendResult` 与 `extend(Timer, now)` / `extendBy(Timer, now, deltaMinutes)`。仅未过期 duration timer 可加时；EOI 拒绝（「本集播完停止不支持加时，请取消后再设置定时」）；无记录/非法记录/已过期拒绝且不产生新定时；保持原 `setAtMs` 与 `sessionKey`，`newMinutes=min(180, oldMinutes+delta)`、`deadlineMs=setAtMs+newMinutes*60000`；达到 180 时 `ok=true, extendedMinutes=0, capped=true` 并中文上限提示；170→180 只加 10。
2. **`CastService` 通知栏动作**：新增 `ACTION_SLEEP_EXTEND="com.agentos.vmprobe.action.CAST_SLEEP_EXTEND"`、`ACTION_SLEEP_CANCEL="...CAST_SLEEP_CANCEL"`；`onStartCommand` 在打开任何 Activity 前直接处理两动作；`!active` 时 `clearStaleSleepStoreIfInactive() + stopForegroundAndSelf()` 安全退出；活动时 `extendSleepTimerBy15()`（从当前会话持久化记录恢复，不匹配则用运行态，绝不用其它会话；经 policy 计算；成功 `CastSleepStore.save` commit、`armSleepTimer`、`notifyState`、刷新通知）或 `cancelSleepTimer()`，并 `Toast.makeText(getApplicationContext(), msg, LENGTH_SHORT)` 中文 Toast、强制刷新通知。通知动作条件构建：有 duration timer 时 `暂停 + [下一集] + 加时 15 分钟 + 取消定时 + 停止`（动作数≤5），EOI 时 `暂停 + [下一集] + 取消播完停止 + 停止`，无定时保持原 `暂停 + 下一集 + 定时停止 + 停止`；图标 `ic_ui_add`/`ic_ui_close`，`PendingIntent.getService` 请求码 5/6。新增约 5 秒通知正文短反馈 `sleepActionFeedback`（`已加时 15 分钟`/`已达 180 分钟上限`/`已取消定时停止`/`已取消本集播完停止`），因通知栏展开时系统 Toast 位于 SystemUI 面板下层；5 秒后自动清除并刷新通知，不改定时状态/持久化。
3. **`CastMiniBar`**：新增 `Callbacks.onSleepExtend()`、`btnSleepExtend` 文案「+15 分钟」；睡眠行改纵向外层 `sleepRow`（按钮行 `sleepBtns`：`定时停止 / +15 分钟 / 取消定时`，状态 `sleepLabel` 单独一行），仅 duration timer 时 `btnSleepExtend` VISIBLE，EOI/无定时 GONE，取消按钮保留；按钮完整不挤压。
4. **`MainActivity`**：`onSleepExtend()`→`extendSleepTimerFromUi()`，调用 `CastService.peek().extendSleepTimerBy15()`，中文 Toast（成功 message，失败 error，兜底「已加时 15 分钟」/「加时失败，请稍后重试」），刷新 miniBar。
5. **`app/build.gradle.kts`**：`versionCode=462`、`versionName="3.5.171"`。未改权限/协议/接收端；`/api/cast/sleep` 未新增 extend action，动作状态通过 `/api/cast/sleep?action=status` 与 `/api/cast/status` 反映。

## 三、主机测试

- `CastSleepTimerHarness`（`artifacts/3.5.171-main/CastSleepTimerHarness.java`）在 3.5.169 基础上扩展：**275 PASS / 0 FAIL**（extend +15/多次点击/180 夹紧/170→180/175→180/180 无操作/EOI 拒绝/过期/损坏/非法 delta/持久化/静态接线/通知正文反馈；`sleep-harness.log`）。
- 回归全绿（`regression-harness.log`）：`CastReceiverPrefsHarness` 183/0（反馈补丁后重跑 `prefs-harness-rerun.log` 183/0）、`CastDeviceSwitchHarness` 63/0、`CastInterruptedSwitchHarness` 116/0、`CastHistorySwitchHarness` 107/0、`CastFailureHintPolicyHarness` 168/0、`CastSenderIdentityHarness` 25/0。
- 接收端保持 1.0.36/37，无改动，无重编。

## 四、Gitee Release 与附件

- 主 App：`v3.5.171`（https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.171），附件 manifest + 12 分卷共 13 个；匿名逐卷校验 `artifacts/3.5.171-main/release-verify.log`（`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192419282`）；旧 `v3.5.170` 13 附件已清理（Release 页面保留）。
- 接收端保持 `castreceiver-v1.0.36` 不动。

## 五、真机验证（2027-01-02，KBUS 3.5.171/462 → 平板 HEY2-W09 接收端 1.0.36/37，音量 0）

- 投屏准备：`casttest/clip.mp4`（队列 clip/clip2/clip3、`subtitle=auto`，外挂字幕 ready），`volume=0`、`PLAYING`。
- 自然到期基线：1 分钟定时两次分别于 14:18:17、14:19:59 自动停止成功，`lastEnd.reason=stopped/detail=睡眠定时已到，已自动停止投屏`、`sleepTimerActive=false`。
- 通知栏「加时 15 分钟」：设 1 分钟→点击动作 `minutes 1→16`、`deadline +900000`（D1 `1798870869774`→D2 `1798871769774`），通知正文更新为「将在 HH:mm 停止 · 剩余 15:37」并显示「已加时 15 分钟」，动作 `暂停 / 加时 15 分钟 / 取消定时` 完整不截断（`23b_notif_extend_feedback.png`、`24b_notif_extend_updated.png`）。
- 多次点击上限：16→31→46→61→76→91→106→121→136→151→166（每次 +15，deadline +900000），第 11 次到 180 仅 +14（+840000），第 12/13 次保持 180（dMinutes=0、dDeadline=0），通知仍显示 `暂停 / 加时 15 分钟 / 取消定时`、正文约「将在 17:20 停止 · 剩余 178:01」（`25_notif_limit_180.png`、`sleep-e2e.log` LIMIT_*）。
- 通知栏「取消定时」：点击后 `/api/cast/sleep?action=status` 返回 `active=false minutes=0 deadlineMs=0 hadTimer=false`，`CastSleepStore` 映射为空，通知恢复 `暂停 / 定时停止 / 停止投屏` 并短暂显示「已取消定时停止」，无幽灵定时；播放继续（`26_notif_after_cancel.png`、`CANCEL_*`）。
- 通知栏 EOI：设置 `end_of_item` 后通知「本集播完将自动停止」+ `暂停 / 取消播完停止 / 停止投屏`（无加时）；点击取消后 `active=false`、`nextPrefetched=true`，通知恢复「定时停止」+「已取消本集播完停止」（`27_notif_eoi_actions.png`、`28_notif_after_eoi_cancel.png`、`EOI_*`）；随后 clip1 自然结束自动连播到 clip2（index 1，next clip3 预载），AutoNext 正常。
- 迷你条与 Toast：有 duration 定时显示三按钮 `定时停止 / +15 分钟 / 取消定时` 与状态行「将在 14:27 停止 · 剩余 00:48」不挤压（`29_minibar_duration_controls.png`）；点击「+15 分钟」`1→16`、deadline +900000，前台截图可见中文 Toast「已加时 15 分钟：将在 14:42 停止 · 剩余 15:27」（`30_minibar_extend_toast.png`）；无定时仅「定时停止」（`34_minibar_no_timer.png`）；EOI 为「定时停止 / 取消定时」+「本集播完将自动停止」、无「+15 分钟」（`35_minibar_eoi.png`）。
- force-stop 重启恢复（新 deadline）：通知加时到 16 分钟后 `cast_sleep_timer.xml` 为 `v2|…|duration|1798872427714|16|1798871467714` → `am force-stop`（pid 空）→ monkey 重开：`/api/cast/sleep` 恢复 `active=true minutes=16 deadlineMs=1798872427714`，投屏恢复 `active=true PLAYING clip2 posMs=72000/80000 volume=0 nextPrefetched=true`，通知显示「正在播放 · 01:19 / 01:20 · 将在 14:47 停止 · 剩余 13:45」与动作 `暂停 / 加时 15 分钟 / 取消定时`（`32b_after_restart_notif_timer.png`、`persist_e2e` `P_RELAUNCH`/`AFTER_RELAUNCH`）。
- 取消态与到期恢复：取消后 store 空，force-stop 重开后 `sleepTimerActive=false`、store 空；重设 1 分钟定时后 force-stop→重开恢复 `active=true minutes=1 deadlineMs=1798871969660`，到期 `at=1798871969669` 自动停止：`lastEnd.reason=stopped detail=睡眠定时已到，已自动停止投屏 sleepTimerActive=false`，store 清空（`persist_e2e.log`）。
- 观察项（既有恢复逻辑，非本轮快捷改动触碰）：强停重开后短会话偶发 `nextPrefetched=false`；在首轮 2 分钟定时测试中 clip1 先自然结束导致会话结束未等到定时（如实记录），随后改用 1 分钟定时在片尾前到期验证通过；建议后续单列跟踪恢复时预载时序。

## 六、设备升级与最终核对

| 设备 | 主 App 3.5.171/462 | 接收端 1.0.36/37 | 最终核对 |
| --- | --- | --- | --- |
| KBUSQGGE998HH6R4 | 已升级（14:25:42） | 保持（13:41:26） | **PASS**：main/recv SHA 一致、权限 14/12 项缺项 0、Muted+0、desc 200、接收端首页截图 |
| 2020ba9a | 已升级（14:49:09，本轮上线后补升） | 保持（13:44:41） | **PASS**：SHA 一致、权限/音量/desc/首页截图；上线检查 `cast_manual_devices.xml items=[]`、`cast_failure_hints.xml`/`cast_sleep_timer.xml` 无残留；安装已 force-stop，最终脚本启动后接收端回首页 |
| V2055A（固定无线 `.141:5555`） | 已升级（14:47:07） | 保持（13:32:33） | **PASS**：SHA 一致、权限 14/12 项缺项 0、Muted+0、desc 200、接收端首页截图 |
| 平板 HEY2-W09（固定无线 `.142:5555`） | 已升级（14:42:35） | 保持（13:42:42） | **PASS**：SHA 一致、权限 14/12 项缺项 0、Muted+0、desc 200、接收端首页截图；荣耀确认+隐私勾选+密码 250601 |
| d803a8e7 | ADB 离线 | 保持（离线，未能采集） | 未计入 PASS；如实记录，待恢复 ADB 后补升主 App 3.5.170→3.5.171 与接收端最终核对 |

- 最终核对脚本 `artifacts/3.5.171-main/_final_verify_35171.ps1`，日志 `final5-verify-20270102-171.txt`；4 台 `RESULT PASS`，d803 `CHECK_FAIL (offline)`。截图 `final5_{KBUS,2020,V2055A,PAD}_{main_3.5.171,recv_1.0.36}.png`。
- 清理：发布校验后删除过期 `build-35170/` 与 `artifacts/apk-parts-3.5.170/`（保留 `build-35171/`、`artifacts/apk-parts-3.5.171/`、`artifacts/castreceiver-1.0.36/`）。

