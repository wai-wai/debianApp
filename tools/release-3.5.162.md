# 3.5.162 / 453 发布说明与收口记录（2027-01-01）

## 事项
修复 3.5.140 断线重连通知正文文案 P3（通知栏与迷你条/LanPortal 不一致），并完成全设备升级收口；接收端沿用已发布的 1.0.29/30，不重发。

## 根因与修复
- 3.5.140 真机复测（KBUS 发送 → d803 接收）发现：重连中迷你条与门户显示「连接中断，正在重连…（约 Ns）」，但系统通知正文仍是旧的「已连接 · 00:10 / 01:20」。
- 根因：`CastService.buildNotification()` 自行拼接 `stateLabel(state)` + 进度，未采用 `updateNotification()` 的重连/恢复 override 文案。
- 修复：`CastService.java` 新增 `notificationBody()` 作为唯一正文来源，`updateNotification()` 与 `buildNotification()` 共用：
  - `restoring` → 「正在恢复上次投屏…」；
  - `reconnecting` → 「连接中断，正在重连…（约 Ns）」；
  - 恢复后 6 秒内显示「已重新连接」（替代状态词），之后恢复正常状态文案；进度、代理端口、自动连播信息保留；
  - 标题（「正在投屏到 <设备>」/「正在恢复上次投屏…」）、`BigTextStyle`、暂停/下一集/停止动作按钮不变。
- 新增 `reconnectedAtMs`：`enterReconnect`/`clearReconnect` 归零，`recoverAfterSessionReload`、`recoverFromReconnect`（noCommands / async / catch）在刷新通知前记录恢复时刻。
- `ReconnectMiniBarHarness` 扩展静态断言（helper 存在、调用点 ≥3、含「已重新连接」、恢复 override、动作按钮保留、buildNotification 共享正文）；主机运行 **65 PASS**（日志 `artifacts/3.5.162-main-harness.log`）。
- 版本：`versionCode=453` / `versionName=3.5.162`（`app/build.gradle.kts`）。

## 构建与发版
- clean 离线构建：`gradlew.bat --offline --init-script artifacts/_build35162.gradle clean :app:assembleDebug --no-daemon` → BUILD SUCCESSFUL in 1m34s（日志 `artifacts/3.5.162-main/build.log`）。
- APK：`artifacts/3.5.162-main/AgentOS-3.5.162-debug.apk`，192,304,594 B；SHA-256 `148f2324853b7d9964d261dd53e64dffac6b7a083fcf1e95d4e2832aeeed82b8`；MD5 `cf00ef8ab746af60c83d60721f296a83`；aapt versionCode 453 / versionName 3.5.162。
- 分卷：`artifacts/apk-parts-3.5.162/`（apk-manifest.json + apk.part0..11，16MiB/卷，recombine 校验一致）。
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.162`（标题：`v3.5.162 修复 3.5.140 通知重连中文文案 + 全设备收口升级`）。
  - 清理旧 v3.5.161 13 个 APK 附件（`cleanup-35161.log` 剩 0）；
  - 上传并绑定 13 个附件：manifest `4496884` + part0..11 `4496903,4496907,4496909,4496912,4496913,4496915,4496918,4496920,4496923,4496927,4496931,4496934`（日志 `release-submit.log`、`upload.log`、`finish.log`）；
  - 匿名逐卷校验：`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192304594 manifest_sha256=148f2324853b7d9964d261dd53e64dffac6b7a083fcf1e95d4e2832aeeed82b8`（`release-verify.log`）。
- `dist/app-update.json` 更新为 3.5.162/453（apkUrl 指向 v3.5.162）。
- 接收端 1.0.29/30 已发布不重发：`https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.29`，APK 5,684,376 B，SHA-256 `2bce2f5c47bf39fe6f1bef863471ad3c96acf582fbf3e878751a597b0f83c1af`；cast-receiver 仓 HEAD `aaa44ac` / tag `castreceiver-v1.0.29`。

## 真机升级与冒烟（2027-01-01 12:04–12:25）
- 全设备 UI 模拟安装主 App 3.5.162/453，安装后 `dumpsys package` 与设备内 `base.apk` SHA-256 全部 = `148f2324…ed82b8`：
  - 2020ba9a：lastUpdateTime `12:04:03`，UI 首页显示 `v3.5.162`，截图 `artifacts/3.5.162-main/ui/2020_main_3.5.162_home.png`；
  - KBUS（V1986A）：`12:04:27`，首页 `v3.5.162`，截图 `KBUS_main_3.5.162_home.png`；
  - d803a8e7（vivo X21A Android 9）：`12:05:05`，首页正常，截图 `d803_main_3.5.162_home.png`；
  - V2055A（无线 `192.168.0.141:5555`）：`12:05:30`，首页正常，截图 `V2055A_main_3.5.162_home.png`（全程未触发 PIN，音量保持 0）；
  - 平板 HEY2-W09：`12:10:34`，Magicos 安装页需勾选风险确认 + 输入锁屏密码（已自动输入，不记录明文），首页横屏显示 `v3.5.162`，截图 `PAD_main_3.5.162_home.png`。
- 接收端升级 1.0.29/30（d803 已有）：2020ba9a `12:11:13`、KBUS `12:11:29`、V2055A `12:11:48`、平板 `12:12:48`（同样经荣耀密码确认页）；设备内 `base.apk` SHA-256 全部 = `2bce2f5c…83c1af`（与发布包一致），权限同 1.0.29（无危险权限）。
- 冒烟（`artifacts/3.5.162-main/smoke-final.log`）：五机接收端重新前台启动后 `desc.xml` 全 **HTTP 200**；`ReceiverService isForeground=true foregroundId=1`（V2055A/平板 `types=00000002`=mediaPlayback）；`PARTIAL_WAKE_LOCK 'AgentOSCastReceiver:ScreenOffKeepAlive'` 全 **ACQ**；主 App 启动无 `FATAL EXCEPTION`，五机首页截图正常；媒体音量全部 **0**（2020/d803 `media volume --stream 3 --get`，KBUS/V2055A/平板 `cmd media_session volume --stream 3 --get`）。
- 注：主 App 冷启动后 KBUS/V2055A/平板曾出现接收端旧进程不可达（进程状态 D/OEM 冻结）；执行 `am force-stop com.agentos.castreceiver` 后重新拉起，三机均恢复 pid、HTTP 200、WakeLock/FGS 正常。属 OEM 后台冻结延后处理，不属升级失败。

## 通知文案真机确认（KBUS 3.5.162/453 发送 → d803 接收端 1.0.29/30，全程音量 0）
- 脚本 `artifacts/3.5.162-main/reconnect_ui_test_35162.py recover`，证据目录 `artifacts/3.5.162-main/3.5.140-recheck/`、控制台 `reconnect_recover_console.log`。
- 播放 long80.mp4（+ nextRel=v2.mp4）：播放中通知 `正在投屏到 AgentOS 投屏` / `正在播放 · 00:07 / 01:20`。
- force-stop d803 后 5.6s 进入重连：通知正文 **`连接中断，正在重连…（约 21s）`**（标题仍为 `正在投屏到 AgentOS 投屏`）；`active=true`、`lastEnd=None`、历史 failed/interrupted delta 0。
- 重新拉起 d803，25.9s 恢复 `active=true/!reconnecting/PLAYING`，`posMs=6000`、`nextPrefetched=True`、SOAP `PLAYING`；恢复后通知正文 **`已重新连接 · 00:09 / 01:20`**；历史 failed/interrupted/stopped delta 0；KBUS 与 d803 音量均 0。
- 结论：3.5.140 重连通知 P3 **真机修复 PASS**；d803 1.0.29 跨源 A/B/C 已在上一轮 PASS，本轮不重复回归。

## 最终设备状态（12:25 实测，见 `smoke-final.log`）
| 设备 | 主 App | 主 SHA-256 | 接收端 | 接收端 SHA-256 | 电量 | 音量 | 息屏状态 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 2020ba9a (.7) | 3.5.162/453 | 148f2324…ed82b8 | 1.0.29/30 | 2bce2f5c…83c1af | 100% 充电 | 0 | Awake |
| KBUS (.4) | 3.5.162/453 | 148f2324…ed82b8 | 1.0.29/30 | 2bce2f5c…83c1af | 100% 充电 | 0 | Awake |
| d803a8e7 (.3) | 3.5.162/453 | 148f2324…ed82b8 | 1.0.29/30 | 2bce2f5c…83c1af | 88% 充电 | 0 | Awake |
| V2055A (.141) | 3.5.162/453 | 148f2324…ed82b8 | 1.0.29/30 | 2bce2f5c…83c1af | 60% 充电 | 0 | Awake |
| 平板 HEY2-W09 (.142) | 3.5.162/453 | 148f2324…ed82b8 | 1.0.29/30 | 2bce2f5c…83c1af | 98% 充电 | 0 | Awake |

## 剩余项（真实）
1. V2055A OriginOS 息屏系统冻结（空闲/播放态 T+60s `/frozen`）属系统限制；需用户设置路径：设置→电池→后台高耗电/忽略电池优化、设置→应用与权限→权限管理→自启动/悬浮窗/后台弹出界面、最近任务卡片锁定；本轮权限已放行、绝未试 PIN，音量保持 0。
2. 平板 MagicOS、KBUS ColorOS 长时息屏（60/120s）系统 freezer 冻结；2020ba9a 已 120s Asleep PASS；1.0.29 未改锁/前台服务逻辑，不引入静音外放/耗电 hack。
3. d803 1.0.29 跨源 A/B/C 已 PASS；无重复回归项。
4. 接收端 1.0.29 已发布，不再重发；主 App 3.5.162 已发布，旧 v3.5.161 附件已清理。


## 2027-01-01 12:55 后续：OEM 息屏 freezer 保活实验（1.0.30 未发布）
- 详见 `tools/oem-freezer-keepalive-experiment.md`：V2055A 上 MediaSession（A）与零数据 PCM AudioTrack（B，音量 0、不抢焦点）均未阻止 OEM `/frozen`，MulticastLock 已持有也无改善；按约定不发 1.0.30，接收端保持 1.0.29/30，主 App 保持 3.5.162/453。V2055A 实验包已禁用实验开关并停服务，待解锁后恢复官方 1.0.29 包。


---

## 2027-01-01 14:35 V2055A 恢复官方 1.0.29（遗留已解除）
- V2055A 解锁后已卸载实验包并全新 UI 模拟安装官方接收端 1.0.29/30（SHA-256 `2bce2f5c…83c1af`，权限 12 项无新增危险，无 DebugExperiment 接收器/无 debuggable、无旧实验 prefs）；通知/电池优化/后台弹出恢复，音量 0；HTTP 200、WakeLock ACQ、WiFiLock 持有、FGS `types=00000002`。主 App 3.5.162/453 未受影响。证据 `artifacts/castreceiver-exp-1030/V2055A_restore_verify.log`。
