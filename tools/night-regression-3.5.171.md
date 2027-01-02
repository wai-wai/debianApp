# 3.5.171 / 462 夜间真机回归：睡眠定时快捷操作（通知栏加时/取消 + 迷你条 +15）

日期：2027-01-02。主 App 3.5.171/462；接收端保持 1.0.36/37 不改。全程媒体音量 0/静音。

## 1. 主机测试与构建

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 新增/扩展 `CastSleepTimerHarness` | **275 PASS / 0 FAIL** | `artifacts/3.5.171-main/sleep-harness.log` |
| 回归 `CastReceiverPrefsHarness` | 183 PASS / 0 FAIL（反馈补丁后重跑 183/0） | `regression-harness.log`、`prefs-harness-rerun.log` |
| 回归 `CastDeviceSwitchHarness` | 63 PASS / 0 FAIL | `regression-harness.log` |
| 回归 `CastInterruptedSwitchHarness` | 116 PASS / 0 FAIL | 同上 |
| 回归 `CastHistorySwitchHarness` | 107 PASS / 0 FAIL | 同上 |
| 回归 `CastFailureHintPolicyHarness` | 168 PASS / 0 FAIL | 同上 |
| 回归 `CastSenderIdentityHarness` | 25 PASS / 0 FAIL | 同上 |
| 主 App clean 离线构建 | BUILD SUCCESSFUL in 1m 8s（最终补丁后；首轮 1m 25s） | `artifacts/3.5.171-main/main-build.log` |
| 主 App APK | 192,419,282 B / SHA-256 `2dce96d8…4ab96ef` / MD5 `5b51d35c…f7f46dd`；versionCode 462 / 3.5.171；权限 14 项不变 | `AgentOS-3.5.171-debug.apk`、`badging.txt` |
| 12 分卷本地重组 | 一致（`recombine 192419282 True`） | `artifacts/apk-parts-3.5.171/`、`_split_35171.py` |
| Gitee Release 校验 | 主 `v3.5.171` 13 附件逐卷 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192419282`；接收端保持 `castreceiver-v1.0.36` | `artifacts/3.5.171-main/release-verify.log` |

## 2. 真机 E2E（KBUS 3.5.171/462 → 平板 HEY2-W09 接收端 1.0.36/37，音量 0）

| 场景 | 结果 | 证据 |
| --- | --- | --- |
| 投屏准备 | `casttest/clip.mp4`（队列 clip/clip2/clip3、`subtitle=auto`），`active=true owned=true direct=true PLAYING`、volume 0、nextPrefetched=true、字幕 ready | `sleep-e2e.log` START_* |
| 自然到期基线 | 1 分钟定时两次自动停止（14:18:17、14:19:59），`lastEnd.reason=stopped detail=睡眠定时已到，已自动停止投屏`、`sleepTimerActive=false` | `sleep-e2e.log` |
| 通知栏加时 15 分钟 | 1 分钟→点击动作：minutes `1→16`、deadline `+900000`；通知正文刷新为「将在 HH:mm 停止 · 剩余 15:37」+「已加时 15 分钟」，动作 `暂停 / 加时 15 分钟 / 取消定时` 完整 | `23b_notif_extend_feedback.png`、`24b_notif_extend_updated.png`、`sleep-e2e.log` EXTEND_* |
| 重复点击夹紧 180 | 16→31→…→166（每次 +900000）；170→180 仅 +840000；到 180 后继续点击 dMinutes=0、dDeadline=0，通知仍完整；正文约「17:20 停止 · 剩余 178:01」 | `25_notif_limit_180.png`、`sleep-e2e.log` LIMIT_* |
| 通知栏取消定时 | 点击后 `active=false minutes=0 deadlineMs=0 hadTimer=false`，store 空；通知恢复 `暂停 / 定时停止 / 停止投屏` +「已取消定时停止」；播放继续、无幽灵定时 | `26_notif_after_cancel.png`、`CANCEL_*` |
| 通知栏 EOI 与取消 | 设置 EOI：通知「本集播完将自动停止」+ `暂停 / 取消播完停止 / 停止投屏`（无加时）；取消后 `active=false nextPrefetched=true`，通知 +「已取消本集播完停止」；随后 clip1 自然结束自动连播 clip2（next clip3 预载） | `27_notif_eoi_actions.png`、`28_notif_after_eoi_cancel.png`、`EOI_*`、`P_STATUS` |
| 迷你条布局/交互/Toast | duration 定时：三按钮 `定时停止 / +15 分钟 / 取消定时` + 状态行不挤压；点击 +15：`1→16`、deadline +900000，前台中文 Toast「已加时 15 分钟：将在 14:42 停止 · 剩余 15:27」；无定时仅「定时停止」；EOI 仅 `定时停止 / 取消定时` 无 +15 | `29_minibar_duration_controls.png`、`30_minibar_extend_toast.png`、`34_minibar_no_timer.png`、`35_minibar_eoi.png` |
| force-stop 重启恢复新 deadline | store `v2|session|duration|1798872427714|16|1798871467714` → force-stop（pid 空）→ monkey 重开：sleep `active=true minutes=16 deadlineMs=1798872427714`；cast `active=true PLAYING clip2 posMs=72000/80000 volume=0 nextPrefetched=true`；通知「将在 14:47 停止 · 剩余 13:45」+ `暂停 / 加时 15 分钟 / 取消定时` | `32b_after_restart_notif_timer.png`、`persist_e2e.log` P_RELAUNCH/AFTER_RELAUNCH |
| 取消态重启 | 取消后 store 空，force-stop 重开 `sleepTimerActive=false`、store 空（该次短会话未触发投屏恢复，仅核对定时状态） | `persist_e2e.log` AFTER_CANCEL/AFTER_RELAUNCH |
| 恢复后到期自动停止 | 设 1 分钟→force-stop→重开恢复 `active=true minutes=1 deadlineMs=1798871969660`、cast PLAYING；到期 `at=1798871969669`（deadline +9ms）自动停止：`lastEnd.reason=stopped detail=睡眠定时已到，已自动停止投屏 sleepTimerActive=false`，store 清空 | `persist_e2e.log` WAIT_*/EXPIRE_RESULT |

说明：
- 通知栏展开时系统 Toast 位于 SystemUI 面板下层（`dumpsys window` 可见 `com.agentos.vmprobe Toast` 窗口但被 `NotificationShade` 覆盖），因此追加通知正文 5 秒中文短反馈，通知栏内可直接看到；前台迷你条点击截图中 Toast 正常显示。该反馈不改定时状态/持久化、无新增权限。
- 观察项（既有恢复逻辑，非本轮快捷改动触碰）：强停重开后短会话偶发 `nextPrefetched=false`；首轮 2 分钟定时测试中 clip1 约 80 秒先自然结束导致会话结束（`interrupted` 接收端已停止播放），未等到定时；随后改用 1 分钟定时在片尾前到期验证通过。建议后续单列跟踪会话恢复后的下一项预载时序。

## 3. 设备升级与最终核对

| 设备 | 主 App 3.5.171/462 | 接收端 1.0.36/37 | 最终核对 |
| --- | --- | --- | --- |
| KBUSQGGE998HH6R4 | 14:25:42 | 保持 13:41:26 | **PASS**：SHA 一致、权限 14/12 项、Muted+0、desc 200、首页截图 |
| 2020ba9a | 14:49:09（上线后补升） | 保持 13:44:41 | **PASS**：SHA 一致、权限/音量/desc/首页截图；`cast_manual_devices.xml items=[]`、`cast_failure_hints.xml`/`cast_sleep_timer.xml` 无残留；安装已 force-stop；最终脚本启动后回首页 |
| V2055A（`.141:5555`） | 14:47:07 | 保持 13:32:33 | **PASS**：SHA 一致、权限 14/12 项、Muted+0、desc 200、首页截图 |
| 平板 HEY2-W09（`.142:5555`） | 14:42:35 | 保持 13:42:42 | **PASS**：SHA 一致、权限 14/12 项、Muted+0、desc 200、首页截图 |
| d803a8e7 | 离线（未采集） | 离线（未采集） | 未计入 PASS，如实记录待补 |

- 证据：`artifacts/3.5.171-main/final5-verify-20270102-171.txt`、`_final_verify_35171.ps1`；截图 `final5_{KBUS,2020,V2055A,PAD}_{main_3.5.171,recv_1.0.36}.png`。
- 清理：发布校验后删除过期 `build-35170/`、`artifacts/apk-parts-3.5.170/`；保留 `build-35171/`、`artifacts/apk-parts-3.5.171/`、`artifacts/castreceiver-1.0.36/`。

## 4. 遗留

1. d803a8e7 待 ADB 恢复后补升主 App 3.5.170→3.5.171、核对接收端 1.0.36 哈希/权限并补截图。
2. 强停重开后短会话偶发 `nextPrefetched=false`（既有恢复逻辑）建议后续单列排查。
