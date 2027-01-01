# 3.5.163 / 454 发布说明与收口记录（2027-01-01）

## 事项
主 App 新增「投屏中断后切换接收端续播」：保留中断会话上下文（标题/媒体 URL/页面线索/位置/时长/暂停态/音量静音/播放队列/自动连播与历史线索），在主 App 首页中断提醒卡与 LanPortal 中断面板列出当前在线且非原故障的 DLNA 接收端，用户选择后一键切换续播；不自动切设备、原设备恢复不自动切回、失败保留上下文可重试；旧接收端 Seek/SetNext 降级不崩溃。接收端保持 1.0.32/33，不改协议、不重发；主 App 无新增危险权限、无 `.so`。

## 实现要点
- **纯 JVM 策略**：新增 `CastDeviceSwitchPolicy.java`：
  - `Candidate`/`Plan`、`isSameDevice`（UDN 或 IP 任一相同视为原故障设备）、`eligible/filterCandidates/rankCandidates`（仅 online、排除原故障/空设备、按 UDN 去重，排序 lastUsedAt 降序→lastUsed→延迟→名称）；
  - `targetPaused/targetState/clampPosition/clampVolume/planFromSnapshot`（保留位置/时长/暂停态/音量/静音/队列/模式/index/history 线索）；
  - 中文文案 `successMessage/noCandidatesMessage/failureMessage`；`shouldKeepContextOnFailure=true`、`shouldSwitchBackOnOldRecover=false`、`shouldAutoSelectWithoutUser=false`、`contextFresh`、`shouldAutoPlay`。
- **中断上下文存储**：`CastActiveSessionStore.Snapshot` 增加可选字段 `rememberedState/interruptedAtMs/interruptReason`（旧快照兼容）；中断上下文写独立文件 `cast_interrupted_session.properties`，不污染活动会话、不触发自动恢复；`CastService.endSession("interrupted")` 保存标题/路径/位置/音量/静音/队列/历史线索；切换成功或普通新投屏/停止清理，切换失败保留。
- **切换执行**：`CastService` 新增 `ACTION_SWITCH_RESUME`、`startSwitchResume`、`performSwitchCastSequence`、`handleSwitchResume`、`onSwitchResumeOutcome`、`abortSwitchResume`：SetAVTransportURI → 预载下一项 → Seek 原位置（旧端不支持降级从头并标记）→ 同步音量/静音 → 按原播放/暂停态 Play/Pause；核心 SetURI 或 Play/Pause 失败回退保留原中断快照并中文提示重试；旧端独立线程 best-effort stop。
- **LanCastBridge**：新增 `InterruptedState`（保留旧 Active/token/位置/暂停/音量），`lookupToken/lookupSubtitleToken` 在中断窗口内回退旧 token 服务；`switchCandidates/switchInterrupted/statusJson` 扩展 `interrupted*` 字段（不返回 token/URL）；直连共享文件失败后仍可用 `restoreDirectSession` 兜底。
- **LanPortal**：新增 `GET /api/cast/switch/candidates`、`POST /api/cast/switch`（form `udn`）；投屏页新增橙色中断面板与候选下拉/刷新/切换按钮，中文提示与无候选提示。
- **MainActivity**：首页 miniBar 下方新增「投屏已中断」卡片（标题/原接收端/停留位置/暂停态 + 「不会自动切回原设备」说明 + 一键「切换设备续播」弹窗，显示名称/IP/手动/延迟；无候选中文提示可重试）；监听器 Toast 中文结果并刷新卡片。
- 版本：`versionCode=454` / `versionName=3.5.163`（`app/build.gradle.kts`）。

## 构建与发版
- clean 离线构建：`gradlew.bat --offline --init-script artifacts/_build35163.gradle clean :app:assembleDebug --no-daemon` → BUILD SUCCESSFUL in 1m8s（日志 `artifacts/3.5.163-main/build.log`）。
- APK：`artifacts/3.5.163-main/AgentOS-3.5.163-debug.apk`，192,337,362 B；SHA-256 `b060526672b226c14e57b727566f17d64ed7d310818f6f11379cac604021089d`；MD5 `a76319d19ec6bcc2df3d0e162abb8c18`；aapt versionCode 454 / versionName 3.5.163，minSdk 26 / targetSdk 28；权限清单与 3.5.162 完全一致（14 项 uses-permission，无新增权限）。
- 分卷：`artifacts/apk-parts-3.5.163/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，16MiB/卷），本地重组校验一致。
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.163`（标题：`v3.5.163 投屏中断切换接收端续播 + 全设备升级发版`）。
  - 因 Gitee 附件配额限制（仓库旧 rootfs/tpl/lib 资产占额），上传前清理旧 `v3.5.162` 的 13 个 APK 附件（`cleanup-35162.log` 剩 0；v3.5.162 Release 页面保留）；随后上传 v3.5.163 13 个附件：manifest `4502912` + part0..11 `4503034,4503040,4503052,4503060,4503062,4503063,4503065,4503068,4503072,4503074,4503076,4503078`（`release-submit.log`、`upload.log`、`finish.log`）。
  - 匿名逐卷校验：`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192337362 manifest_sha256=b060526672b226c14e57b727566f17d64ed7d310818f6f11379cac604021089d`（`artifacts/3.5.163-main/release-verify.log`）。
- `dist/app-update.json` 更新为 3.5.163/454（apkUrl 指向 v3.5.163 Release 页）。
- 接收端保持 `castreceiver-v1.0.32`（1.0.32/33），不重发。

## 主机测试
- `CastDeviceSwitchHarness` 编译运行 **63 PASS / 0 FAIL**（日志 `artifacts/3.5.163-main/cast-switch-harness.log`）；覆盖候选排除/排序/在线过滤、位置/音量/暂停/队列/历史计划、失败保留上下文、不自动切回、无候选文案、旧端不支持 Seek/SetNext 降级等。
- 旧 `ReconnectMiniBarHarness` 全通过（`artifacts/3.5.163-main/reconnect-minibar-harness.log`）。

## 真机验证（2027-01-01 18:37–18:42，全程媒体音量 0/静音）
### 1) 播放态中断续播（API 全链路）
- 2020ba9a（3.5.163/454）→ V2055A 接收端（1.0.32/33）播放 `matrix/v1.mp4`（队列 `v1.mp4`+`v2.mp4`，mode seq）；Seek 6000ms，音量 0/静音。
- 强制停止 V2055A 接收端模拟离线/故障：重连窗口约 25s 后进入 `interrupted`，保存上下文 `interruptedTitle=v1.mp4 / interruptedDevice=V2055A / interruptedPosMs=6000 / interruptedDurMs=80000 / interruptedQueueLength=2 / interruptedReason=投屏连接中断，已停止`。
- `GET /api/cast/switch/candidates` 返回 d803/KBUS/本机接收端 3 个在线候选，**排除 V2055A**；`POST /api/cast/switch` 选择 d803（vivo X21A）返回「正在切换到 vivo X21A 继续播放…」。
- 新端 d803 SOAP `PLAYING`、URI 为 `v1.mp4`、位置 6000ms、状态 `volume=0/muted=true` 且 SOAP `(0,1)`、队列 2 项保留且 `nextRel=v2.mp4`、`nextPrefetched=true`；旧端已停止不可达；停止后历史首条为 `vivo X21A / v1.mp4 / matrix/v1.mp4`。**17 PASS / 0 FAIL**（`artifacts/3.5.163-main/switch-e2e-run.log`、`switch-e2e-results.json`、`switch-e2e-logcat.txt`）。
### 2) 暂停态中断续播 + 主 App 首页/弹窗 UI
- 2020ba9a → V2055A 播放 `v1.mp4`，Seek 6000ms 后暂停（状态 `PAUSED_PLAYBACK`），强制停止 V2055A 接收端 → 中断上下文 `interruptedPaused=true / interruptedPosMs=6000`。
- 2020ba9a 首页显示中断卡：「投屏已中断：v1.mp4 · 原接收端 V2055A · 停在 00:06 / 01:20 · 暂停态；可选其他在线接收端继续播放（不会自动切回原设备）」+「切换设备续播」按钮；点击弹出候选列表：`vivo X21A（192.168.0.3）`、`AgentOS-V1986A（192.168.0.4）`、`V1921A（192.168.0.7）`，**无原故障 V2055A**。
- 点击 vivo X21A：新端保持 `PAUSED_PLAYBACK`（未自动播放）、位置 6000ms、音量 0/静音、队列/nextPrefetched 保留；原 V2055A 接收端重新上线后仍保持新端 paused，**不自动切回**；停止后历史首条为 vivo X21A 记录。**21 PASS / 0 FAIL**（`artifacts/3.5.163-main/switch-ui-paused-run.log`、`switch-ui-paused-results.json`）。
- 截图证据：`artifacts/3.5.163-main/2020_main_interrupted_card.png`、`2020_main_switch_dialog.png`、`2020_main_switched_paused.png`。

## 五机最终升级/一致性（`final-device-verify.log`、`final-device-verify.json`）
| 设备 | 主 App | 主 SHA-256 | 接收端 | 接收端 SHA-256 | 音量 |
| --- | --- | --- | --- | --- | --- |
| 2020ba9a (.7) | 3.5.163/454 | b0605266…421089d | 1.0.32/33 | 11096b57…3691cc | 0 |
| d803a8e7 (.3) | 3.5.163/454 | 同上 | 1.0.32/33 | 同上 | 0 |
| V2055A (.141) | 3.5.163/454 | 同上 | 1.0.32/33 | 同上 | 0 |
| KBUS (.4) | 3.5.163/454 | 同上 | 1.0.32/33 | 同上 | 0 |
| 平板 HEY2-W09 (.142) | 3.5.163/454 | 同上 | 1.0.32/33 | 同上 | 0 |

- 五机主 App APK 权限与 3.5.162 一致（无新增；Android 10/14 平台会把 READ_EXTERNAL_STORAGE 自动映射为 ACCESS_MEDIA_LOCATION/READ_MEDIA_* 显示在 dumpsys requested permissions，属系统行为，APK 原始 14 项未变）。
- 结束状态：五机接收端恢复默认首页「就绪」、`desc.xml` 全 HTTP 200、LanPortal 已停，五机音量全部 0（`artifacts/3.5.163-main/final-state.log`）。
