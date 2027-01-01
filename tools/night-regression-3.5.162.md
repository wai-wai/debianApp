# 夜间回归清单 3.5.162 / 453（2027-01-01 收口）

## 范围
主 App 3.5.162/453（通知重连文案修复）全设备升级与冒烟；接收端 1.0.29/30 全设备升级（已发版不重发）；KBUS→d803 真机通知重连文案确认；保留 1.0.28/1.0.29 已验证的息屏/OEM 冻结结论。

## 逐项结果
| 项 | 设备/路径 | 结果 | 证据 |
| --- | --- | --- | --- |
| 通知重连文案静态/主机 harness | `CastService.notificationBody()` + `ReconnectMiniBarHarness` | **PASS 65/65** | `artifacts/3.5.162-main-harness.log` |
| clean 离线构建 3.5.162/453 | Gradle `--offline` + `_build35162.gradle` | **PASS** 1m34s，APK 192,304,594 B | `artifacts/3.5.162-main/build.log`、`hashes.txt`、`badging.txt` |
| Gitee v3.5.162 13 附件匿名逐卷校验 | 清理 v3.5.161 13 附件后上传 manifest+12卷 | **PASS** ALL_ATTACHMENTS_MATCH=True | `artifacts/3.5.162-main/release-verify.log`、`cleanup-35161.log` |
| 主 App 3.5.162/453 升级 | 2020/KBUS/d803/V2055A/平板 UI 模拟安装 | **PASS** 五机 versionName/Code 与 base.apk SHA-256 一致 | `install-*.log`、`smoke-final.log` |
| 接收端 1.0.29/30 升级 | 2020/KBUS/V2055A/平板（d803 已有） | **PASS** 五机 versionName/Code 与 base.apk SHA-256 一致 | `install-recv-*.log`、`smoke-final.log` |
| 升级后冒烟 | 五机 `desc.xml` HTTP 200 + FGS + WakeLock + 主 App 首页 | **PASS**（见下方备注） | `smoke-final.log`、`ui/*_main_3.5.162_home.png` |
| 3.5.140 通知文案真机确认 | KBUS 3.5.162 发送 → d803 1.0.29 接收，recover 轮 | **PASS** 重连中「连接中断，正在重连…（约 21s）」；恢复后「已重新连接 · 00:09 / 01:20」；历史 failed/interrupted delta 0；音量 0 | `artifacts/3.5.162-main/reconnect_recover_console.log`、`3.5.140-recheck/notif_*.txt`、`KBUS_140_recover_*.png` |
| d803 1.0.29 跨源 A/B/C | 上一轮已真机 PASS（关闭字幕保持视频、B 源继承 off 且可重选、C 源继承 on） | **PASS（不重复回归）** | `artifacts/1.0.28-receiver/d803-panel/stable-*`、`artifacts/castreceiver-1.0.29/` |
| 1.0.28/1.0.29 长时息屏定性 | 2020 120s Asleep PASS；KBUS/平板/V2055A OEM freezer 冻结 | **2020 PASS；OEM 冻结 FAIL（系统限制，如实保留）** | `artifacts/1.0.28-receiver/*_128_long_screenoff_120s.log`、`*_128_playback_screenoff.log` |
| 3.5.139 切 Tab 保活 / 3.5.140 迷你条 / 3.5.142 回本地续接 | 已有 2020/KBUS 真机证据，引用不重复 | **PASS（引用）** | `tools/night-regression-3.5.159.md`、`artifacts/3.5.155-real/ui/V2020_159_pure_chain_ep3/ep4_minibar.png`、`artifacts/3.5.161-main/kbus-local-resume-browser.log` |

## 升级后冒烟备注
- 五机接收端重新前台启动并读取 `desc.xml` 全部 HTTP 200（2020 len=1782、KBUS 1786、d803 1778、V2055A 1782、平板 1790）。
- 五机 `ReceiverService isForeground=true foregroundId=1`；V2055A 与平板 `types=00000002`（mediaPlayback）；五机均持 `PARTIAL_WAKE_LOCK 'AgentOSCastReceiver:ScreenOffKeepAlive'`（ACQ）。
- 主 App 冷启动后 KBUS/V2055A/平板曾出现旧接收端进程进入系统冻结/不可达（D 状态或 `mIsFrozen`）；`am force-stop com.agentos.castreceiver` 后重新拉起即恢复 pid、HTTP 200、锁/FGS，已在 `smoke-final.log` 记录最终正常状态。此现象与既有 OEM 息屏冻结结论一致，不影响安装/版本/哈希。
- 平板安装需在荣耀系统安装页勾选风险确认并输入锁屏密码后点继续安装（已自动完成，文档不记录明文）。
- 全程媒体音量保持 0/静音；V2055A 未触发 PIN、无外放。

## 最终设备版本/电量/音量/哈希
| 设备 | 主 App | 主 SHA-256 | 接收端 | 接收端 SHA-256 | 电量 | 音量 | 状态 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 2020ba9a | 3.5.162/453 | 148f2324853b7d9964d261dd53e64dffac6b7a083fcf1e95d4e2832aeeed82b8 | 1.0.29/30 | 2bce2f5c47bf39fe6f1bef863471ad3c96acf582fbf3e878751a597b0f83c1af | 100% 充电 | 0 | Awake |
| KBUS | 3.5.162/453 | 同上 | 1.0.29/30 | 同上 | 100% 充电 | 0 | Awake |
| d803a8e7 | 3.5.162/453 | 同上 | 1.0.29/30 | 同上 | 88% 充电 | 0 | Awake |
| V2055A | 3.5.162/453 | 同上 | 1.0.29/30 | 同上 | 60% 充电 | 0 | Awake |
| 平板 HEY2-W09 | 3.5.162/453 | 同上 | 1.0.29/30 | 同上 | 98% 充电 | 0 | Awake |

## 真正剩余项
1. V2055A OriginOS 息屏冻结：权限均已放行仍 T+60s `/frozen`，属系统限制；给用户设置路径：设置→电池→后台高耗电（允许）/电池优化（不优化）、设置→应用与权限→权限管理→自启动/悬浮窗/后台弹出界面、最近任务卡片锁定。本轮不再尝试 PIN，音量 0。
2. 平板 MagicOS、KBUS ColorOS 60/120s 息屏 freezer 冻结（OEM 限制）；2020ba9a 120s 已 PASS；未引入静音外放/耗电 hack。
3. 主 App 3.5.162 已发布；接收端 1.0.29 不重发；旧 v3.5.161 附件已清理；无其他代码遗留。


## 2027-01-01 12:55 后续：OEM 息屏 freezer 保活实验（1.0.30 未发布）
- 详见 `tools/oem-freezer-keepalive-experiment.md`：V2055A 上 MediaSession（A）与零数据 PCM AudioTrack（B，音量 0、不抢焦点）均未阻止 OEM `/frozen`，MulticastLock 已持有也无改善；按约定不发 1.0.30，接收端保持 1.0.29/30，主 App 保持 3.5.162/453。V2055A 实验包已禁用实验开关并停服务，待解锁后恢复官方 1.0.29 包。


---

## 2027-01-01 14:35 V2055A 恢复官方 1.0.29（遗留已解除）
- V2055A 解锁后已卸载实验包并全新 UI 模拟安装官方接收端 1.0.29/30（SHA-256 `2bce2f5c…83c1af`，权限 12 项无新增危险，无 DebugExperiment 接收器/无 debuggable、无旧实验 prefs）；通知/电池优化/后台弹出恢复，音量 0；HTTP 200、WakeLock ACQ、WiFiLock 持有、FGS `types=00000002`。主 App 3.5.162/453 未受影响。证据 `artifacts/castreceiver-exp-1030/V2055A_restore_verify.log`。
