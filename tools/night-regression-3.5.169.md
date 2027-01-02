# 3.5.169 夜间真机回归：睡眠定时「本集播完停止」

日期：2027-01-02。主 App 3.5.169/460；接收端保持 1.0.35/36（不改不重发）。全程测试音量按静音/0 管理。

## 1. 主机测试与构建

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 新增/扩展 `CastSleepTimerHarness` | **225 PASS / 0 FAIL** | `artifacts/3.5.169-main/cast-sleep-timer-harness.log` |
| 回归 `CastDeviceSwitchHarness` | 63 PASS / 0 FAIL | `cast-switch-harness.log` |
| 回归 `CastInterruptedSwitchHarness` | 116 PASS / 0 FAIL | `cast-interrupted-switch-harness.log` |
| 回归 `CastHistorySwitchHarness` | 107 PASS / 0 FAIL | `cast-history-switch-harness.log` |
| 回归 `CastFailureHintPolicyHarness` | 168 PASS / 0 FAIL | `cast-failure-hint-harness.log` |
| 回归 `CastSenderIdentityHarness` | 25 PASS / 0 FAIL | `cast-sender-identity-harness.log` |
| clean 离线构建 | BUILD SUCCESSFUL in 1m 33s | `build.log` |
| APK 产物 | 192,402,898 B / SHA-256 `555931b2fffeed81dca6ad3a5d3603a44e360b2ae16a4bc72bf26d9a09b92e56` / MD5 `412f9d66c622a561ad5b59d93cadb076`；versionCode 460 / versionName 3.5.169；manifest 权限 14 项不变 | `badging.txt` |
| 12 分卷本地重组 | 一致（`recombine 192402898 True`） | `artifacts/apk-parts-3.5.169/`、`upload-files.json`、`split.log` |
| Gitee Release `v3.5.169` 13 附件匿名逐卷校验 | `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192402898 manifest_sha256=555931b2…9b92e56` | `release-verify.log`、`upload.log`、`finish.log`、`cleanup-35168.log` |

## 2. 真机 E2E（KBUS 3.5.169/460 → d803 接收端 1.0.35/36，音量 0/静音）

| 场景 | 项目 | 结果 | 证据 |
| --- | --- | --- | --- |
| API 校验 | 无活动投屏 `set+mode=end_of_item` 任何分钟（0/999）或 `mode=garbage` → HTTP 409 中文「当前没有进行中的投屏，无法设置定时停止」；status 返回 `mode:duration, endOfItem:false, active:false` | PASS | `eoi-device-e2e.log` |
| T1 EOI 设置 | HTTP200 `mode=end_of_item, endOfItem=true, statusText=本集播完将自动停止`；`nextPrefetched=false`、v2 `prefetched:false`、queue 3 项保留 | PASS | `01_kbus_eoi_minibar.png`、`eoi-device-e2e.log` |
| T1 弹窗入口 | KBUS 点迷你条「定时停止」弹窗含首项「本集播完停止（不自动连播下一集）」及 15/30/60/90/自定义/关闭定时 | PASS | `02_kbus_eoi_dialog.png`、`eoi_ui_kbus_dialog.xml` |
| T1 自然结束停止 | v1 自然播到 80000ms：`active=false`、`lastEnd.reason=stopped`、`detail=睡眠定时：本集播完`、`interrupted=false`；等待无 v2 起播 | PASS | `03_kbus_after_eoi_stop.png`、`04_d803_after_eoi_stop.png` |
| T1 历史/队列 | 历史 `lp-mydxcuzg-1` result `stopped`、reason「睡眠定时：本集播完」、positionMs 80000、mediaDurationMs 80000、queue 三项保留、switchable/replayable true | PASS | `eoi-device-e2e.log` |
| T2 force-stop 恢复 | `action=set_end_of_item` HTTP200；`am force-stop com.agentos.vmprobe`（pid 空）后 monkey 重开：active=true/PLAYING/pos 68000/80000、restoreMessage 恢复成功、`sleepMode=end_of_item, sleepEndOfItem=true, nextPrefetched=false` | PASS | `05_kbus_t2_eoi_set.png`、`06_kbus_t2_reopened_eoi.png`、`eoi-device-e2e.log` |
| T2 恢复后到期 | 自然结束 active=false、lastEnd.detail「睡眠定时：本集播完」；历史 `lp-mydxdzlc-2` stopped/positionMs 80000/queue 三项保留；无 v2 自动连播 | PASS | `07_kbus_t2_after_eoi_stop.png`、`08_d803_t2_after_eoi_stop.png`、`eoi-device-e2e.log` |
| T3 取消恢复连播 | EOI 设置后 `nextPrefetched=false`；cancel HTTP200 `message=已取消本集播完停止，自动连播保持原有设置`；1s 后 `sleepEndOfItem=false, nextPrefetched=true`（v2 预载） | PASS | `09_kbus_t3_eoi_set.png`、`10_kbus_t3_cancelled.png` |
| T3 自动连播 | v1 自然结束自动推进 v2（index=1，`T3_AUTO_NEXT_ADVANCED=True`）；历史 `lp-mydxg2hh-1` v1 result completed/原因「已播完，队列自动推进至下一项」；最终停止后接收端回首页 | PASS | `11_kbus_t3_auto_next_v2.png`、`12_d803_t3_auto_next_v2.png`、`13_d803_final_home.png` |

- 说明：`eoi_e2e.py` 的 `set_eoi2` 在 force-stop 后立即查询 HTTP 因进程已停止连接被拒（URLError 10061 属预期），未执行后续 monkey 行，已单独执行 monkey 重开并恢复验证；T1/T2/T3 全部在日志中留痕。d803 屏幕“锁屏”为通知栏覆盖，解锁后 `mDreamingLockscreen=false`。

## 3. 设备升级与最终核对

| 设备 | 主 App 3.5.169/460 | `base.apk` SHA-256 / 权限 | 接收端 1.0.35/36 / `desc.xml` | 音量 | 最终截图 |
| --- | --- | --- | --- | --- | --- |
| KBUSQGGE998HH6R4（USB `.4`） | 12:30:35，**最终核对 PASS** | `555931b2…9b92e56` 一致；14 项齐全（+系统隐式 ACCESS_MEDIA_LOCATION） | SHA `d90db958…4de128` 一致；12 项；200 / 1786 B | Muted true / 0 | `final5_KBUS_main_3.5.169.png`、`final5_KBUS_recv_1.0.35.png` |
| 2020ba9a（USB `.7`） | 12:35:29，**最终核对 PASS** | `555931b2…9b92e56` 一致；14 项齐全（`READ_EXTERNAL_STORAGE: restricted=true` 存在，+系统隐式 ACCESS_MEDIA_LOCATION） | 12:35:49 升级；SHA `d90db958…4de128` 一致；12 项；200 / 1778 B | Muted true / 0 | `final5_2020_main_3.5.169.png`、`final5_2020_recv_1.0.35.png` |
| V2055A（固定无线 `192.168.0.141:5555`） | 12:43:55，**最终核对 PASS** | `555931b2…9b92e56` 一致；14 项齐全（Android 14 隐式 READ_MEDIA_*/ACCESS_MEDIA_LOCATION） | SHA `d90db958…4de128` 一致；12 项；200 / 1778 B | Muted true / 0 | `final5_V2055A_main_3.5.169.png`、`final5_V2055A_recv_1.0.35.png` |
| 平板 HEY2-W09（固定无线 `192.168.0.142:5555`） | 12:48:02，**最终核对 PASS** | `555931b2…9b92e56` 一致；14 项齐全（Android 15 隐式 READ_MEDIA_*/ACCESS_MEDIA_LOCATION/GET_INSTALLED_APPS） | SHA `d90db958…4de128` 一致；12 项（+系统注入 GET_INSTALLED_APPS）；200 / 1790 B | Muted true / 0 | `final5_PAD_main_3.5.169.png`、`final5_PAD_recv_1.0.35.png` |
| d803a8e7（原 USB `.3`） | 12:42:27 升级成功（`install_d803_main.log`：`RESULT OK versionName=3.5.169 / versionCode=460`） | **未完全核对**：安装后 USB 从主机 PnP/adb 消失，无线 5555 未开启，最终脚本无法采集 SHA/权限 | 接收端 1.0.35（E2E 使用）；`desc.xml` HTTP 200（1777 B，匿名主机可达） | E2E 期间 0/静音 | 无最终截图（如实记录，待恢复后补） |

- **2020ba9a 补做清理**：`cast_manual_devices.xml items=[]`；`cast_prefs.xml` 仅正常 `AgentOS-HEY2/192.168.0.142`；`cast_device_meta.xml` 仅 4 台真实设备（KBUS/V2055A/d803/PAD）；无 `10.255.255.1:49152`/`192.168.0.254:49152` 手动测试设备与失败 prefs；`am force-stop com.agentos.vmprobe`；升级 3.5.169 后重启验证通过；接收端 1.0.35/36 首页前台。
- **平板解锁/安装**：首次荣耀「发现风险应用」弹窗阻塞，点「暂不处理」后重跑 `_install_ui32.ps1`；勾选确认→继续安装→锁屏密码 250601→回车→完成，`install_PAD_main2.log` 成功。
- **证据**：`artifacts/3.5.169-main/final5-verify-20270102.txt`（每机版本/lastUpdateTime/路径/SHA/权限/STREAM_MUSIC/desc/焦点/截图字节）、`_final_verify_35169.ps1`（末尾修正权限解析与接收端启动后 desc 复检、2020 桌面图标回退）；4 台 `RESULT PASS`，d803 为 `CHECK_FAIL (offline)` 如实记录，不虚报五机全通过。

## 4. 遗留/待补

1. **d803a8e7**：待 USB 重新接入或开启无线 ADB（5555）后补跑最终核对脚本，采集主 App/接收端 SHA-256、权限、音量、`desc.xml` 与最终截图；当前仅升级日志与接收端 desc.xml 200 佐证。
2. 接收端保持 1.0.35/36 无改动、无新 Release；主 App 3.5.169 已发版并完成 4 台在线设备最终核对（2020 收尾清理已补齐）。
3. 过期构建目录 `build-35168/`、`artifacts/apk-parts-3.5.168/` 已删除，保留 `build-35169/` 与 `artifacts/apk-parts-3.5.169/`。
