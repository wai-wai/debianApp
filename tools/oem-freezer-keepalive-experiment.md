# OEM 息屏 freezer 冻结可行性实验（2027-01-01，接收端 1.0.30 实验结论）

## 结论（先给结果）
- 在 **V2055A（OriginOS）** 上按顺序实测：**方案 A（MediaSession active + STATE_PLAYING，无音频）失败；方案 B（全 0 PCM AudioTrack，音量 0，不 requestAudioFocus）失败；MulticastLock 全程持有**。
- 两种方案在息屏后仍被系统放入 `4:freezer:/frozen`（进程 `State: D`，WakeLock 被标 `DISABLED mIsFrozen`，HTTP `/desc.xml` 与 SOAP 全部超时），亮屏后自动解冻并恢复 HTTP 200/锁。
- 按任务约定：**实验无效，不引入该 hack，不发 1.0.30；接收端保持已发布 1.0.29/30**。cast-receiver 源码已还原到 `aaa44ac`（工作树干净，无实验代码）；实验代码/补丁/APK/日志归档在 `artifacts/castreceiver-exp-1030/`。
- 主 App 保持 **3.5.162/453**，无改动不重发。
- **遗留偏差（如实记录）**：V2055A 在实验安装期间装入了实验 debug APK（SHA-256 `24f17d2877bf1839dc7f279317e44451055dc1a13506bcc828d0c671e1f0fe1a`）；测试结束后屏幕进入安全锁屏，按约束未尝试 PIN，锁屏状态下安装官方包被系统以 `INSTALL_FAILED_ABORTED: User rejected permissions` 拒绝。已通过 debug `run-as` 将该机实验偏好改为 `experiment_keep_alive_mode=none` / `deep_keep_alive=false`（保留原 uuid `uuid:c5a4760b-11ff-3508-835b-0e56e9ca92b8`）并 `am force-stop com.agentos.castreceiver`，确保无实验逻辑运行；待用户解锁一次后重装官方 `artifacts/castreceiver-1.0.29/AgentOS-CastReceiver-1.0.29.apk`（SHA-256 `2bce2f5c…83c1af`）即可恢复与其它四机一致的 1.0.29/30。其余 2020ba9a/KBUS/d803/平板 未安装实验包，保持官方 1.0.29/30。

## 实验实现
- 归档源码：`artifacts/castreceiver-exp-1030/source/`（`DeepKeepAlivePolicy.kt`、`DeepKeepAliveController.kt`、`DeepKeepAlivePolicyTest.kt`、`DebugExperimentReceiver.kt`、`Debug-AndroidManifest.xml`、`experiment.patch`）。
- 临时 debug 开关：`com.agentos.castreceiver.DEBUG_SET_EXPERIMENT`（`mode=none|session|pcm`、`deep=true|false`），仅 `src/debug` 存在，release 不合并。
- 策略单测：`DeepKeepAlivePolicyTest` 8 项通过；`:domain:test` 全量 218 tests 通过（构建日志 `build.log`，debug APK `AgentOS-CastReceiver-1.0.30-exp.apk`，SHA-256 `24f17d2877bf1839dc7f279317e44451055dc1a13506bcc828d0c671e1f0fe1a`）。
- 方案 A：独立 `MediaSessionCompat`（tag `AgentOSCastReceiverDeepKeep`）置 active、`STATE_PLAYING`、元数据，不创建任何音频输出。
- 方案 B：`AudioTrack` 16 kHz 单声道 PCM16，`USAGE_MEDIA`/`CONTENT_TYPE_MUSIC`，`setVolume(0f)`，循环写入全 0 的 320 帧缓冲；**不调用 `requestAudioFocus()`**。
- 组播锁：复用 1.0.28/1.0.29 已有的 `WifiManager.MulticastLock("castreceiver-ssdp")`（`CHANGE_WIFI_MULTICAST_STATE` normal 权限），实验脚本记录 `Multicaster{castreceiver-ssdp}` 全程持有；未新增任何权限/so。
- 所有测试前先 `cmd media_session volume --stream 3 --set 0` + SOAP `SetMute=1` / `SetVolume=0`，结束时再次归零。

## 方案 A 实测（V2055A，日志 `V2055A_session_screenoff.log`）
- 设置：`experiment_keep_alive_mode=session`，`MediaSession实验=active`；设备 Awake 时 T0：`desc=200`, `GetTransportInfo=200`, `SetVolume0=200`, `GetVolume=0`, 系统音量 0；WakeLock ACQ，`mcast=Multicaster{castreceiver-ssdp}`。
- `input keyevent 26` 息屏后：
  - T+20s 检查：`mWakefulness=Asleep`，`cgroup=4:freezer:/frozen`，`State: D (disk sleep)`，`PARTIAL_WAKE_LOCK ... DISABLED ... mIsFrozen`；`desc=ERR timed out`、SOAP `GetTransportInfo/SetVolume0/GetVolume` 全超时。
  - 历史锁释放时间 `12:36:53.883`（T0 `12:36:40` 之后 13.9s，锁释放后进程即进入 freezer），证明冻结发生在 20s 内。
  - T+60s：仍 `/frozen` + D 状态 + HTTP/SOAP 超时。
- `input keyevent 224` 亮屏 +3s：`Awake`，cgroup 回到 `/`，`desc=200`、SOAP 200，锁重新 `ACQ`，`mcast` 保持。
- **结果：A 无效。**

## 方案 B 实测（V2055A，`V2055A_pcm_screenoff.log`）
- 设置：`experiment_keep_alive_mode=pcm`；日志 `PCM静音轨启动 sampleRate=16000 mono pcm16 volume=0 bufferBytes=5152 noAudioFocus`、`深度保活模式=PCM err=-`；`dumpsys audio` 存在本进程 `AudioTrack ... state:started ... usage=USAGE_MEDIA ... sampleRate=16000 ... mutedState:streamVolume clientVolume`（`V2055A_pcm_audio_dumpsys.txt`）；Audio Focus stack 为空，focus events 无 `com.agentos.castreceiver` 的 `requestAudioFocus()` 记录；系统音量和 SOAP 音量均 0。
- 干净轮（`svc power stayon true` 保证 T0 为 Awake）：
  - T0：`wake=Awake`, `desc=200`, `GetTransportInfo=200`, `SetVolume0=200`, `GetVolume=0`, 系统音量 0；WakeLock ACQ、`mcast=Multicaster{castreceiver-ssdp}`。
  - 息屏后 T+20s 读取：`Asleep`，`cgroup=4:freezer:/frozen`，`State: D (disk sleep)`，WakeLock `DISABLED ... mIsFrozen`，`desc`/`GetTransportInfo`/`SetVolume0`/`GetVolume` 全部超时。
  - 说明：该轮 `input keyevent 26` 发出后 adb shell 因进程/输入链路冻结阻塞约 15s，理论上 T+20s 的检查日志落在 `12:41:44`（T0 `12:41:02`）；但同一时刻 cgroup 已 `/frozen`、锁历史释放时间 `12:41:01.268`（与 T0 相邻，存在主机/设备时钟约 1s 偏差），可确认息屏后很快即被冻结，未达到 20s 可达。
  - T+60s：仍 `/frozen`，HTTP/SOAP 全超时。
  - 亮屏 +3s：`Awake`、cgroup `/`、`desc=200`、SOAP 200、锁重新 ACQ，`mcast` 保持。
- **结果：B 无效；加入 MulticastLock 也不改变冻结结论（1.0.28/1.0.29 已默认持有该锁）。**
- 安全观察：全程无音频外放（全 0 数据 + 轨音量 0 + 系统媒体音量 0）；`dumpsys audio` 焦点栈空且无 castreceiver 焦点请求事件；本轮未播放其他音频做打断实验，但因 B 无效、不进入正式版，无需引入该风险。

## 决策与后续
- 不发布 1.0.30，不改接收端版本/功能；OEM 息屏 freezer 属系统策略限制，现有 1.0.28/1.0.29 的 WakeLock + Wi-FiLock + 看门狗 + 亮屏重申请已是最稳妥且无侵入方案。
- 用户侧设置路径（同前）：设置→电池→后台高耗电（允许）/忽略电池优化；设置→应用与权限→权限管理→自启动/悬浮窗/后台弹出界面；最近任务卡片锁定。V2055A OriginOS 即使全部放行仍冻结，属系统策略。
- 未在 KBUS/平板复测：按任务“若仍 `/frozen` 或无效果，不引入该 hack，保持 1.0.29”，V2055A 两种方案均已失败，无继续扩散实验的必要；既有 KBUS/平板冻结记录保留为系统限制结论。
- 证据目录：`artifacts/castreceiver-exp-1030/`（`build.log`、`V2055A_session_screenoff.log`、`V2055A_pcm_screenoff.log`、`V2055A_pcm_audio_dumpsys.txt`、`exp_test.py`、`source/`、`AgentOS-CastReceiver-1.0.30-exp.apk`、`V2055A_receiver_prefs.xml`、`receiver-disabled.xml`）。


## 2027-01-01 14:33 V2055A 恢复记录（已解除遗留）
- 14:33 检测到 V2055A 已解锁（`mWakefulness=Awake`、`showing=false`、launcher 焦点），未尝试 PIN/未强行唤醒。
- 先 `adb uninstall com.agentos.castreceiver` 卸载实验包，再 UI 模拟安装官方 `artifacts/castreceiver-1.0.29/AgentOS-CastReceiver-1.0.29.apk`（点「继续安装」）；首次安装时间/更新时间均为 `2027-01-01 14:33:53`，数据全新。
- 核对：`versionName=1.0.29` / `versionCode=30`；设备内 `base.apk` SHA-256 `2bce2f5c47bf39fe6f1bef863471ad3c96acf582fbf3e878751a597b0f83c1af` 与发布包一致；请求权限 12 项（11 个 `android.permission` + 1 个 `com.agentos.castreceiver.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`）与 1.0.29 清单一致，无新增危险权限；`dumpsys package` 无 `DebugExperiment` 接收器，`run-as` 报 `package not debuggable`，确认无实验代码；因全新安装无 `receiver.xml` 旧实验偏好，`deep_keep_alive=false` / `experiment_keep_alive_mode=none` 残留已随卸载清除。
- 恢复原权限状态：通知权限对话框点「允许」（POST_NOTIFICATIONS granted=true）、`cmd deviceidle whitelist +com.agentos.castreceiver`、appops `SYSTEM_ALERT_WINDOW/RUN_IN_BACKGROUND/RUN_ANY_IN_BACKGROUND=allow`；媒体音量 0。
- 启动冒烟（`artifacts/castreceiver-exp-1030/V2055A_restore_verify.log`、`V2055A_official_1029_home.png`）：`desc.xml` HTTP 200 len=1782；`PARTIAL_WAKE_LOCK 'AgentOSCastReceiver:ScreenOffKeepAlive'` ACQ；`WifiLock{AgentOSCastReceiver:WifiHighPerf type=4}`；`ReceiverService isForeground=true foregroundId=1 types=00000002`（mediaPlayback）；主 App 3.5.162/453 未受影响；电量 80% 充电中。
- 至此五机最终一致：主 App 3.5.162/453（SHA `148f2324…ed82b8`），接收端 1.0.29/30（SHA `2bce2f5c…83c1af`），均官方包、无实验残留。
