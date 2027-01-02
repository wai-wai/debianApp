# 3.5.168 / 459 发布说明：投屏睡眠定时（定时停止）

日期：2027-01-02。主 App `3.5.168 / 459`；接收端保持 `1.0.33 / 34`（不改不重发，无协议/权限改动）。

## 一、包信息

- 主 App `com.agentos.vmprobe`，versionName `3.5.168` / versionCode `459`，minSdk 26 / targetSdk 28。
- `AgentOS-3.5.168-debug.apk`：**192,386,514 B**，SHA-256 `2c361e5c15684786e812ac7f0ceb6819853204bbaeceb3ec3054428e79709cd2`，MD5 `885988b46d2a693d0657947a89d38903`。
- 12 分卷（16 MiB/卷）+ `apk-manifest.json`，本地重组 SHA-256 与整包一致；分卷目录 `artifacts/apk-parts-3.5.168/`，附件清单 `artifacts/3.5.168-main/upload-files.json`。
- clean 离线构建（最终版）：`gradlew.bat --offline --init-script artifacts/_build35168.gradle clean :app:assembleDebug --no-daemon`，**BUILD SUCCESSFUL in 1m 9s**（`artifacts/3.5.168-main/build.log`）。
- 权限与 3.5.167 完全一致：aapt 14 项 uses-permission（`badging.txt`），无新增危险权限、无 `.so`。
- 接收端保持 `1.0.33 / 34` 不变。

## 二、改动

1. **入口与交互**：
   - 主 App 投屏迷你条新增「定时停止」按钮 + 定时状态 label + 「取消定时」按钮；投屏中断卡增加「定时停止」；通知栏新增「定时停止」动作（冷启动进 App 时 `EXTRA_SHOW_SLEEP_DIALOG` 消费一次后弹窗）；LanPortal「正在投屏」面板新增 `#castSleepRow` 下拉（关闭定时/15/30/60/90/自定义…）、自定义分钟输入、设定、取消定时与倒计时信息。
   - 预设 15/30/60/90 分钟 + 自定义 1–180 分钟（`CastSleepTimerPolicy.parseMinutes` 校验，非法 0/负/非数字/小数/超长/越界给出中文 Toast 且不关闭弹窗）+ 关闭定时；弹窗标题短文案避免截断。
   - 已设置时显示「将在 HH:mm 停止 · 剩余 mm:ss」，迷你条/通知正文/LanPortal 面板/`/api/cast/status` 随每秒 tick 或轮询刷新并可取消。
2. **语义**：
   - 仅对当前活动投屏生效，按墙钟截止时间戳计时（暂停/缓冲/重连/Seek 不暂停也不延长）。
   - 到期自动优雅停止：发送 Stop、`endSession("sleep_timer", "睡眠定时已到，已自动停止投屏")`，历史 result `stopped`、记录结束位置与原因「睡眠定时」、保留队列数据；取消队列/后台自动连播后续链，不自动切下一集、不触发换设备续播，不写入 3.5.164 的中断 JSON 上下文。
   - 手动停止、新投屏、换设备/中断续播、低电保护、无活动会话、过期恢复时清理定时；进程被杀/START_STICKY 重建或强停后重新打开 App（`CastService.resumePendingSleepTimerOnLaunch`）按持久化截止时间恢复：同会话未过期继续计时；已过期立即停止并写 stopped 历史；无会话/会话标识不匹配/损坏旧数据静默清理，不误停后续新投屏。
3. **接口/策略**：
   - 新增纯 JVM `CastSleepTimerPolicy`（分钟校验/解析、剩余时间 `mm:ss`、`HH:mm` 停止时刻、状态/设置/取消中文文案、`createTimer`、墙钟截止时间不随播放状态改变、生命周期 action、AutoNext 链阻断、`reconcile` 恢复决策、v1 持久化编解码与旧版本/损坏/畸形编码安全回退）与 `CastSleepStore`（独立 prefs `cast_sleep_timer`，`commit()` 同步落盘）。
   - `CastActiveSessionStore` 快照新增 `sleepSessionKey`（兼容旧快照无此字段）；`CastHistoryStore` 将 `sleep_timer`/`sleep`/`sleep_stop` 归一为 `stopped`；`CastService` 负责计时调度/恢复/清理/通知与启动恢复；`LanCastBridge` 新增 `sleepAction`、`SleepResult` 与状态字段 `sleepTimerActive/sleepMinutes/sleepDeadlineMs/sleepRemainMs/sleepStopAt/sleepRemaining/sleepStatusText`；`LanPortal` 新增 `GET/POST /api/cast/sleep`（set/status/cancel，中文 400/409/500）及 Host.castSleep（MainActivity 与 LanPortalKeepAliveService 均实现）。

## 三、主机测试（纯 JVM）

- 新增 `CastSleepTimerHarness`：**135 PASS / 0 FAIL**（`artifacts/3.5.168-main/cast-sleep-timer-harness.log`）——分钟边界 1/180、非法 0/负/非数字/小数/超长/越界、剩余时间与格式化（向上取整、180:00）、HH:mm 文案、到期触发、取消消息、暂停/缓冲不调整截止时间、生命周期保留/清理、AutoNext 链阻断、进程重启未过期/已过期/无会话/错会话恢复、v1 往返、旧版本/损坏/畸形编码安全回退，以及服务/桥接/API/UI/历史接线静态校验。
- 回归：`CastDeviceSwitchHarness` **63 PASS / 0 FAIL**；`CastInterruptedSwitchHarness` **116 PASS / 0 FAIL**；`CastHistorySwitchHarness` **107 PASS / 0 FAIL**；`CastFailureHintPolicyHarness` **168 PASS / 0 FAIL**；`CastSenderIdentityHarness` **25 PASS / 0 FAIL**（日志 `artifacts/3.5.168-main/cast-*-harness.log`）。

## 四、Gitee Release 与附件

- 主 App：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.168`，标题 `v3.5.168 投屏睡眠定时（定时停止）发版`。
- 13 个附件：`apk-manifest.json`（attach `4511642`）+ `apk.part0`..`apk.part11`（attach `4511646,4511647,4511648,4511649,4511650,4511651,4511652,4511655,4511658,4511660,4511661,4511664`）；匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192386514 manifest_sha256=2c361e5c15684786e812ac7f0ceb6819853204bbaeceb3ec3054428e79709cd2`（`artifacts/3.5.168-main/release-verify.log`、`upload.log`、`finish.log`）。
- 配额处理：清理 v3.5.167 旧 13 个 APK 附件（`cleanup-35167.log` left 0），再上传并绑定 v3.5.168；Release 页面保留，本地 `artifacts/3.5.167-main/AgentOS-3.5.167-debug.apk` 保留。接收端无新 Release。

## 五、真机验证（2027-01-02，全程接收端音量 0/静音）

说明：原计划 2020ba9a 发送端在测试期间从 USB 列表消失（`adb connect 192.168.0.7:5555` 超时/被拒），改用同为 3.5.168/459 的 KBUS 作为发送端完成睡眠定时真机验证；接收端为 d803（vivo X21A，接收端 1.0.33/34）。

1. **入口/交互**：
   - KBUS 主 App 首页迷你条显示「正在投屏 · vivo X21A…」、「定时停止 | 将在 09:18 停止 · 剩余 00:59 | 取消定时」（`01_kbus_minibar_sleep1.png`）。
   - 点击迷你条「定时停止」弹窗：标题两行完整显示「投屏睡眠定时 / 到点自动停止当前投屏」，列表含 15/30/60/90 分钟、自定义 1–180 分钟…、关闭定时（`05b_kbus_sleep_dialog.png` 旧长标题、`05f_kbus_sleep_dialog_new.png` 最终短标题）。
   - 自定义 181 分钟：Toast「定时分钟数不能超过 180 分钟」，弹窗保留（`05d_kbus_sleep_custom_invalid.png`）；自定义 1 分钟成功（`05e_kbus_custom_set1.png`）；迷你条「取消定时」点击后 `sleepTimerActive=false` 且各 sleep 字段清零（`05a_kbus_sleep_cancel_ui.png`）。
   - LanPortal `/api/cast/sleep`：`0`/`-1`/`181`/`abc`/`1.5`/`9999999999`/空均返回中文 400；`GET ?action=status` 未设定时返回 `active:false,minutes:0,...`。
2. **到期自动停止 + 历史/队列语义**：
   - 1 分钟定时设置：09:17:19 HTTP200，`stopAt=09:18`、`remaining=01:00`、`statusText=将在 09:18 停止 · 剩余 01:00`；1.2s 后状态 `sleepTimerActive=true/sleepRemaining=00:59`。
   - 轮询显示倒计时逐秒递减；v1 约 09:18:09 播完自动连播到 v2；约 09:18:16 定时到期：09:18:20 状态 `active=false`、sleep 字段清零、`lastEnd={reason:"stopped",title:"v2.mp4",path:"casttest/v2.mp4",detail:"睡眠定时已到，已自动停止投屏"}`；等待 4s 仍 inactive、queue 清空、无 v3 起播。
   - 历史最新 `lp-mydqg2yz-2`：v2.mp4、device vivo X21A/192.168.0.3/UDN d803、result `stopped`、resultLabel「已停止」、reason「睡眠定时已到，已自动停止投屏」、positionMs 6000、mediaDurationMs 80000、queue 三项保留、switchable/resumeable true、resumeMs 6000（`02_kbus_after_expire1.png`、`03_d803_after_expire1.png`、`sleep-device-e2e.log`）。
3. **进程强停/重启恢复并到期自动停止（最终构建）**：
   - 新构建 KBUS 启动会话并设 1 分钟定时：09:33:23 HTTP200 deadline `1798853660079`（09:34:20）、剩余 01:00；09:33:24 `am force-stop com.agentos.vmprobe`，`pidof` 为空（`04_kbus_before_forcestop.png`）。
   - 09:33:42 经 monkey 重开主 App：`resumePendingSleepTimerOnLaunch` 拉起服务并恢复快照/定时——`active=true`、`owned=true`、`direct=true`、`state=PLAYING`、posMs 24000、`sleepTimerActive=true`、`sleepDeadlineMs` 仍为 `1798853660079`、`sleepRemaining=00:41`、`sleepStatusText=将在 09:34 停止 · 剩余 00:41`（`05_kbus_reopened_restored.png`）。
   - 09:34:20 到期自动停止：09:34:25 状态 `active=false`、`lastEnd={reason:"stopped",detail:"睡眠定时已到，已自动停止投屏"}`；09:34:29 再查仍 inactive、无自动连播；历史 `lp-mydqzexx-1`：v1.mp4、result `stopped`、reason「睡眠定时已到，已自动停止投屏」、positionMs 62000、mediaDurationMs 80000、queue 三项保留、switchable/resumeable true；截图 `06_kbus_after_expire2.png`、`07_d803_after_expire2.png`，日志 `sleep-device-e2e.log`。
   - 另：升级后首次启动时，旧构建遗留的已过期定时被 `restoreSleepTimerState` 判定过期，静默结束会话并清理 `cast_sleep_timer.xml` 与 `cast_active_session.json`，未崩溃。
4. **第二段 2 分钟定时复测说明**：先前用 2 分钟定时、但当前测试媒体仅 80 秒且恢复后未预载下一项，v1 自然播完先触发「接收端已停止播放」中断并清理了定时；记录在 `sleep-device-e2e.log`，随后改用 1 分钟定时完成上述强停恢复→到期停止验证（PASS）。

## 六、设备升级与最终核对（4/5 在线；2020ba9a 掉线如实记录）

| 设备 | 地址 | 主 App | `base.apk` SHA-256 | 声明权限 | 接收端 | `desc.xml` | 音量/静音 | 电量 | 最终截图 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| KBUSQGGE998HH6R4 | 192.168.0.4 | 3.5.168/459（09:30:26） | `2c361e5c…709cd2` 一致 | 14 项齐全（+系统隐式 `ACCESS_MEDIA_LOCATION`） | 1.0.33/34 | 200 / 1786 B | 0 / Muted true | 100% | `final5_KBUS_recv_1.0.33.png` |
| d803a8e7 | 192.168.0.3 | 3.5.168/459（09:35:48） | `2c361e5c…709cd2` 一致 | 14 项齐全，无额外 | 1.0.33/34 | 200 / 1777 B | 0 / Muted true | 82% | `final5_d803_recv_1.0.33.png` |
| V2055A（固定无线） | 192.168.0.141 | 3.5.168/459（09:36:12） | `2c361e5c…709cd2` 一致 | 14 项齐全（Android 14 隐式拆分 `READ_MEDIA_*`/`ACCESS_MEDIA_LOCATION`） | 1.0.33/34 | 200 / 1778 B | 0 / Muted true | 91% | `final5_V2055A_recv_1.0.33.png` |
| 平板 HEY2-W09（固定无线） | 192.168.0.142 | 3.5.168/459（09:37:00） | `2c361e5c…709cd2` 一致 | 14 项齐全（Android 15 隐式拆分 `READ_MEDIA_*`/`ACCESS_MEDIA_LOCATION`/`GET_INSTALLED_APPS`） | 1.0.33/34 | 200 / 1790 B | 0 / Muted true | 81% | `final5_PAD_recv_1.0.33.png` |
| 2020ba9a | 192.168.0.7（离线） | 未升级最终构建 | — | — | — | 离线 | — | — | 未核对 |

- 升级方式：KBUS/d803/V2055A 走 vivo 安全守护页「继续安装」；平板固定无线 `192.168.0.142:5555` 走荣耀风险确认页勾选→继续安装→锁屏密码 `250601`→安装成功点完成；接收端保持 1.0.33/34 未改动。
- 说明：4 台 `dumpsys package` 的 `requested permissions` 均完整包含 APK manifest 的 14 项声明，无缺失；较新 Android 版本额外列出的 `ACCESS_MEDIA_LOCATION`/`READ_MEDIA_*`/`GET_INSTALLED_APPS` 为系统对 targetSdk 28 legacy 存储权限的自动映射/隐式权限，非 App 新增危险权限。APK 清单仍为 14 项。
- **2020ba9a 待补**：测试期间离线（USB 列表消失、固定无线 `192.168.0.7:5555` 连接超时/被拒），未升级最终 3.5.168 构建、未做此前注入手动测试设备 `10.255.255.1:49152`/`192.168.0.254:49152` 与失败 prefs 清理、未 force-stop 主 App/切接收端回首页、未做最终核对与截图；待其恢复在线后补做。
- 证据：`artifacts/3.5.168-main/final5-verify-20270102.txt`、`sleep-device-e2e.log`、`final5_{KBUS,d803,V2055A,PAD}_recv_1.0.33.png`、`05*`/`06*`/`07*` 睡眠定时截图。
- **清理**：已删除过期 `build-35167/` 与 `artifacts/apk-parts-3.5.167/`，保留当前 `build-35168/` 与 `artifacts/apk-parts-3.5.168/`；清理后 D 盘剩余约 52.08 GB。
