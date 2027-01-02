# 3.5.168 夜间真机回归：投屏睡眠定时（定时停止）

日期：2027-01-02。主 App 3.5.168/459；接收端保持 1.0.33/34（不改不重发）。全程测试音量按静音/0 管理。

## 1. 主机测试与构建

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 新增 `CastSleepTimerHarness` | **135 PASS / 0 FAIL** | `artifacts/3.5.168-main/cast-sleep-timer-harness.log` |
| 回归 `CastDeviceSwitchHarness` | 63 PASS / 0 FAIL | `cast-switch-harness.log` |
| 回归 `CastInterruptedSwitchHarness` | 116 PASS / 0 FAIL | `cast-interrupted-switch-harness.log` |
| 回归 `CastHistorySwitchHarness` | 107 PASS / 0 FAIL | `cast-history-switch-harness.log` |
| 回归 `CastFailureHintPolicyHarness` | 168 PASS / 0 FAIL | `cast-failure-hint-harness.log` |
| 回归 `CastSenderIdentityHarness` | 25 PASS / 0 FAIL | `cast-sender-identity-harness.log` |
| clean 离线构建（最终版） | BUILD SUCCESSFUL in 1m 9s | `build.log` |
| APK 产物 | 192,386,514 B / SHA-256 `2c361e5c15684786e812ac7f0ceb6819853204bbaeceb3ec3054428e79709cd2` / MD5 `885988b46d2a693d0657947a89d38903`；versionCode 459 / versionName 3.5.168；权限 14 项不变 | `badging.txt` |
| 12 分卷本地重组 | 一致（`recombine True`） | `artifacts/apk-parts-3.5.168/`、`upload-files.json` |
| Gitee Release `v3.5.168` 13 附件匿名逐卷校验 | `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192386514 manifest_sha256=2c361e5c…709cd2` | `release-verify.log`、`upload.log`、`finish.log`、`cleanup-35167.log` |

## 2. 真机验证（KBUS 3.5.168/459 → d803 接收端 1.0.33/34，音量 0/静音）

> 原计划 2020ba9a 发送端在测试期间掉线，改用同为 3.5.168/459 的 KBUS（vivo V1986A，192.168.0.4）作为发送端完成睡眠定时真机验证。

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 主 App 迷你条定时行/状态/取消按钮显示「将在 09:18 停止 · 剩余 00:59」 | PASS | `01_kbus_minibar_sleep1.png` |
| 点迷你条「定时停止」弹窗：标题两行不截断、预设 15/30/60/90 + 自定义 + 关闭定时 | PASS | `05b_kbus_sleep_dialog.png`、`05f_kbus_sleep_dialog_new.png` |
| 自定义 181 分钟中文提示「定时分钟数不能超过 180 分钟」且弹窗保留 | PASS | `05d_kbus_sleep_custom_invalid.png` |
| 自定义 1 分钟成功设置（deadline/remaining/statusText 正确） | PASS | `05e_kbus_custom_set1.png`、`sleep-device-e2e.log` |
| 迷你条「取消定时」点击生效：`sleepTimerActive=false`、sleep 字段清零 | PASS | `05a_kbus_sleep_cancel_ui.png`、`sleep-device-e2e.log` |
| LanPortal `/api/cast/sleep` 非法分钟 0/-1/181/abc/1.5/9999999999/空 → 中文 400；GET status 未设定返回 active:false | PASS | `sleep-device-e2e.log` |
| 1 分钟定时到期自动停止（到期时正播 v2，约 6000ms）：active=false、lastEnd stopped、原因「睡眠定时已到，已自动停止投屏」 | PASS | `02_kbus_after_expire1.png`、`sleep-device-e2e.log` |
| 到期后历史 `lp-mydqg2yz-2`：result stopped、resultLabel 已停止、positionMs 6000、queue 三项保留、switchable/resumeable true | PASS | `sleep-device-e2e.log` |
| 到期后不自动切下一集/队列取消：等待 4s 仍 inactive、queue 清空、无 v3 起播 | PASS | `sleep-device-e2e.log` |
| 最终构建：设 1 分钟定时（deadline 1798853660079 / 09:34:20）后 `am force-stop com.agentos.vmprobe`，pid 为空 | PASS | `04_kbus_before_forcestop.png`、`sleep-device-e2e.log` |
| 强停后 monkey 重开主 App 自动恢复：active=true/PLAYING/posMs 24000/同一 deadline/sleepRemaining 00:41 | PASS | `05_kbus_reopened_restored.png`、`sleep-device-e2e.log` |
| 恢复后到期自动停止：active=false、lastEnd stopped、detail「睡眠定时已到，已自动停止投屏」；3s 后无自动连播 | PASS | `06_kbus_after_expire2.png`、`sleep-device-e2e.log` |
| 恢复后历史 `lp-mydqzexx-1`：v1.mp4、result stopped、reason「睡眠定时已到，已自动停止投屏」、positionMs 62000、queue 三项保留、switchable/resumeable true | PASS | `sleep-device-e2e.log` |
| 升级后首次启动时旧构建已过期定时静默清理（cast_sleep_timer.xml 空、cast_active_session.json 删除、status inactive） | PASS | `sleep-device-e2e.log`、run-as 检查 |
| 到期后接收端截图（d803 返回首页/无播放） | PASS | `03_d803_after_expire1.png`、`07_d803_after_expire2.png` |

## 3. 设备升级与最终核对

| 设备 | 结果 | `base.apk` SHA-256 | 权限 | 接收端 / `desc.xml` | 音量 | 截图 |
| --- | --- | --- | --- | --- | --- | --- |
| KBUSQGGE998HH6R4（USB，192.168.0.4） | 3.5.168/459，09:30:26 | `2c361e5c…709cd2` 一致 | 14 项齐全（+系统隐式 ACCESS_MEDIA_LOCATION） | 1.0.33/34，200 / 1786 B | Muted true / 0 | `final5_KBUS_recv_1.0.33.png` |
| d803a8e7（USB，192.168.0.3） | 3.5.168/459，09:35:48 | `2c361e5c…709cd2` 一致 | 14 项齐全，无额外 | 1.0.33/34，200 / 1777 B | Muted true / 0 | `final5_d803_recv_1.0.33.png` |
| V2055A（固定无线 192.168.0.141:5555） | 3.5.168/459，09:36:12 | `2c361e5c…709cd2` 一致 | 14 项齐全（Android 14 隐式 READ_MEDIA_*/ACCESS_MEDIA_LOCATION） | 1.0.33/34，200 / 1778 B | Muted true / 0 | `final5_V2055A_recv_1.0.33.png` |
| 平板 HEY2-W09（固定无线 192.168.0.142:5555） | 3.5.168/459，09:37:00（荣耀风险勾选→继续安装→密码 250601） | `2c361e5c…709cd2` 一致 | 14 项齐全（Android 15 隐式 READ_MEDIA_*/ACCESS_MEDIA_LOCATION/GET_INSTALLED_APPS） | 1.0.33/34，200 / 1790 B | Muted true / 0 | `final5_PAD_recv_1.0.33.png` |
| 2020ba9a（原 192.168.0.7） | **离线未完成**：USB 不在 `adb devices`，`adb connect 192.168.0.7:5555` 超时/被拒 | 未升级最终构建 | — | — | — | — |

- 证据汇总：`artifacts/3.5.168-main/final5-verify-20270102.txt`（SHA、版本、lastUpdateTime、权限、STREAM_MUSIC、电量、前台、`desc.xml`）、`sleep-device-e2e.log`（E2E 时间线）、`final5_*_recv_1.0.33.png`。
- 4 台 medias 均 `Muted: true`、`streamVolume:0`；电量 KBUS 100%、d803 82%、V2055A 91%、平板 81%；接收端 1.0.33/34 保持前台首页。

## 4. 遗留/待补

1. **2020ba9a**：待恢复在线后补升级最终 3.5.168/459、清理注入手动测试设备 `10.255.255.1:49152`/`192.168.0.254:49152` 与失败 prefs、`am force-stop com.agentos.vmprobe`、接收端回首页、`base.apk` SHA/权限/音量/desc.xml 核对与最终截图；当前如实记为未完成，不虚报五机全通过。
2. 2 分钟定时段因测试媒体仅 80 秒且恢复后未预载下一项，v1 自然播完先触发「接收端已停止播放」中断并清理了定时（记录在 `sleep-device-e2e.log`）；最终以 1 分钟定时完成强停恢复→到期停止验证，通过。
3. 接收端保持 1.0.33/34 无改动、无新 Release；主 App 3.5.168 已发版并完成 4 台在线设备升级核对。
