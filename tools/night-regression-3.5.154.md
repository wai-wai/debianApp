# 夜间真机回归 3.5.154（主 App 445）+ 接收端 1.0.25（vc 26）+ 3.5.153 遗留



时间：2026-12-31 16:08 起（含 3.5.153 及更早遗留）；当前 **adb devices 全部离线**，按约定只做纯软件推进与主机验证，以下真机项留待设备上线逐项销账。测试期间若设备上线，继续按媒体音量 0/静音执行。

## 3.5.154 主机验证结果（本轮）

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 连续后台自动连播多集链（`CastNextResolver` 再下一集 `NextClue` 产出、`CastNextChainPolicy` 链状态/去重/50 集上限/10s 超时/失败终止/取消、EP2→EP5 连续切换、每集 completed 历史与标题/进度更新、旧 token stop-before-create、UI 文案、AutoNext 请求头与源码接线） | PASS **116/116**（`BackgroundNextChainHarness`，0 FAIL） | `artifacts/3.5.154-integration/hostmatch/background-next-chain.log` |
| 既有后台下一集回归：`BackgroundNextHarness` 52 PASS、`SenderRecoveryHarness` 117/117、`SessionRecoveryHarness` 107/107、`CastQueueHarness` 95/95、`AudioResumeHarness` 75/0、`CastVolumeHarness` 114/0、`CastSeekHarness` 106/0、`RestoreBoundaryHarness` 62/62 | PASS（全绿） | `artifacts/3.5.154-integration/hostmatch/{background-next-regression,sender-recovery,session-recovery-regression,cast-queue-regression,AudioResumeHarness,CastVolumeHarness,CastSeekHarness,restore-boundary}.log` |
| LanPortal 生成 JS 语法（`recent.js` / `castui.js`） | PASS（`node --check` 均 exit 0） | `artifacts/3.5.154-integration/hostmatch/js-check.log` |
| 主 App clean 离线构建 | PASS 445/3.5.154；192,261,741 B；SHA-256 `309db395d252dbe88cd3267d0642ad39cf17b510814c220112e0a7f5f015ed8a`；MD5 `B95D086122B01AE3A0884BD25868601A`；aapt 445/3.5.154，minSdk 26/targetSdk 28/compileSdk 35，native-code arm64-v8a；12 分卷重组一致 | `artifacts/3.5.154-main/{clean-build.log,badging.txt,hashes.txt,split.log}` |
| 接收端 1.0.25 单测/构建 | PASS：`:domain:test --offline` **195 tests / 0 failures / 0 errors**（新增 `AutoNextPolicy`/`CastSessionAutoNextTest` 13 例，旧 182 无回归）；`:app:clean :app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` 26 / 1.0.25，权限 10 项与 1.0.24 完全一致无新增危险权限、无 `.so`；APK 7,088,437 B / SHA-256 `3122a2df5ec5a792a1ef661472502c536f32c714945c9b94708de3a221142b59` / MD5 `7e658ac34da3c1ebd9bb7933adbb133b` | `artifacts/castreceiver-1.0.25/{domain-test.log,app-assemble-debug.log,badging.txt,SHA256SUMS.txt}` |
| 主 Release 13 附件逐卷匿名校验 / 清 v3.5.153 旧附件 | PASS：主 Release `v3.5.154` 13 附件（manifest `4482735` + parts `4482738/4482743/4482746/4482750/4482759/4482766/4482773/4482777/4482781/4482785/4482788/4482797`）匿名逐卷 SHA-256 全一致 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192261741 manifest_sha256=309db395…ed8a`；旧 `v3.5.153` 13 附件已清理 `left 0` | `artifacts/3.5.154-main/release-verify.log`、`cleanup-35153.log` |
| 接收端 1.0.25 Release 匿名校验 | PASS：接收端 Release `castreceiver-v1.0.25` 附件 `4482772`（APK）/`4482774`（SHA256SUMS）匿名下载 APK `7,088,437 B` SHA-256 `3122a2df…42b59` 一致 | `artifacts/castreceiver-1.0.25/release-verify.log` |

## 3.5.153 主机验证结果（历史）

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 边界 A：`LanCastBridge` 未及时附着的 Next 预载恢复（`CastRestorePrefetchQueue` 待执行队列、会话键/UDN/代次/120s 有效期校验、bridge 附着后自动重放、无有效 Next 不误发 `clearNext`、新投屏/Stop/队列编辑/恢复失败取消并作废旧代次、迷你条与 LanPortal 面板显示「正在恢复预载」） | PASS **62/62**（`RestoreBoundaryHarness`，0 FAIL） | `artifacts/3.5.153-integration/hostmatch/restore-boundary.log` |
| 边界 B：LanPortal 直连恢复（`LanPortalRecoveryPolicy` 按持久化启用/低电保护/令牌/2.5s 超时决策；`restoreDirectSession` 重建 active/token/队列/Next/字幕；单次 `LanPortalKeepAliveService.start` 拉起；未启用/低电/令牌失败/超时自动降级 `CastMediaProxy` 本地 `file:` 新 URL 保留进度/预载/字幕/音量并由 3.5.152 状态机重下；显式 Stop 保留 LanPortal 启用状态；无端口泄漏/重复实例） | PASS（含在 62/62 中，纯策略+源码接线断言） | `restore-boundary.log` |
| 恢复边界与回归 harness：`RestoreBoundaryHarness` 62/0、`SenderRecoveryHarness` 117/117、`SessionRecoveryHarness` 107/107、`CastQueueHarness` 95/95、`AudioResumeHarness` 75/0、`CastVolumeHarness` 114/0、`CastSeekHarness` 106/0 | PASS（全绿） | `artifacts/3.5.153-integration/hostmatch/{restore-boundary,sender-recovery,session-recovery-regression,cast-queue-regression,AudioResumeHarness,CastVolumeHarness,CastSeekHarness}.log` |
| LanPortal 生成 JS 语法（`recent.js` / `castui.js`） | PASS（`node --check` 均 exit 0） | `artifacts/3.5.153-integration/hostmatch/js-check.log` |
| 主 App clean 离线构建 | PASS 444/3.5.153；192,245,353 B；SHA-256 `8b8e4022f840ae97003615e1531f8f9bc252899a9b464cb832a22ef7930b8fee`；MD5 `2A6DDA427390E8152FF40EAC1B6BCC42`；aapt 444/3.5.153，minSdk 26/targetSdk 28/compileSdk 35，native-code arm64-v8a；12 分卷重组一致 | `artifacts/3.5.153-main/{clean-build.log,badging.txt,hashes.txt,split.log}` |
| 接收端 1.0.24 单测/构建 | PASS：`:domain:test --offline` **182 tests / 0 failures / 0 errors**（新增 `RestoreHandoffPolicy`/`CastSessionHandoffTest` 11 例，旧 171 无回归）；`:app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` 25 / 1.0.24，权限 10 项与 1.0.23 完全一致无新增危险权限、无 `.so`；APK 7,086,037 B / SHA-256 `872a816b0142833ede91ad9ee75bce85150c3b745fe39cd4276d270f5bac1963` / MD5 `0d3f658e4ec33a7931cfbc8b2c61b8e9` | `artifacts/castreceiver-1.0.24/{domain-test.log,app-assemble-debug.log,badging.txt,SHA256SUMS.txt}` |
| 主 Release 13 附件逐卷匿名校验 / 清 v3.5.152 旧附件 | PASS：主 Release `v3.5.153` 13 附件（manifest `4481688` + parts `4481689/4481692/4481706/4481717/4481719/4481722/4481731/4481735/4481739/4481743/4481750/4481756`）匿名逐卷 SHA-256 全一致 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192245353 manifest_sha256=8b8e4022…b8fee`；旧 `v3.5.152` 13 附件已清理 `left 0` | `artifacts/3.5.153-main/release-verify.log`、`cleanup-35152.log` |
| 接收端 1.0.24 Release 匿名校验 | PASS：接收端 Release `castreceiver-v1.0.24` 附件 `4481893`/`4481897` 匿名下载 APK SHA-256 `872a816b…ac1963` 一致 | `artifacts/castreceiver-1.0.24/release-verify.log` |

## 3.5.152 主机验证结果（历史）

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| `SenderRecoveryHarness`：快照全字段序列化往返（接收端/源/UA/Referer/Cookie/字幕/队列/进度/音量静音/历史关联/Next hint）、敏感头不入摘要、24h TTL/过期与损坏清理/版本缺失降级/校验中文、节流 5s+300ms+force+reset、队列上限 | PASS **117/117** | `artifacts/3.5.152-integration/hostmatch/sender-recovery.log` |
| 端口/token 复用 vs 新 URL 强制重下：同端口同 token 保持原 URL 会话 intact；端口变化/手机 LAN IP 变化即使身份相同也 `forRestore` 强制 `RELOAD_URI_MISMATCH`；新 token 不一致重下；`CastMediaProxy` 优先 preferred 端口、复用合法 sessionId/token 并避冲突、Cookie 覆盖 | PASS（117/117 纯策略模拟+源码接线断言） | `sender-recovery.log` |
| 接收端匹配/不匹配/换 IP：同 URI 位置接近只同步不重下；NO_MEDIA/空 URI/会话不一致/位置明显丢失重下；同 UDN 换 IP 身份保持；重下顺序 `SetAV→Next→Seek→SetVolume→SetMute→Play/Pause`、预载/音量/静音/播放态恢复由 3.5.151 策略回归覆盖 | PASS（Sender 117/117；SessionRecovery 107/107） | `sender-recovery.log`、`session-recovery-regression.log` |
| 失败退避/超窗：恢复窗口 30s，退避 1/2/4/6s 封顶，窗口内可恢复，持续失败于 ≥30s 以 interrupted 中文收尾并保留历史「接着看」；`CastActiveSessionStore` 纯 JVM | PASS（117/117） | `sender-recovery.log` |
| 显式停止/自然结束/新投屏不恢复：`endSession`/`handleStart`/`ACTION_STOP` 立即清空活跃快照并取消恢复；超窗/损坏/缺字段丢弃并中文记录；避免重复恢复 | PASS（117/117 源码接线断言） | `sender-recovery.log` |
| 可观测：恢复中通知/迷你条中文「正在恢复上次投屏…」；快照/诊断/`LanCastBridge.statusJson`/LanPortal 面板显示 restoring 与 restoreMessage；成功含源/进度/耗时，失败中文原因 | PASS（117/117） | `sender-recovery.log` |
| 既有 harness 回归 | PASS：`SessionRecoveryHarness` 107/107（版本断言适配当前 443/3.5.152）；`CastQueueHarness` 95/95；`AudioResumeHarness` 75/0；`CastVolumeHarness` 114/0；`CastSeekHarness` 106/0 | `artifacts/3.5.152-integration/hostmatch/` 各 log |
| LanPortal 生成 JS 语法（`recent.js` / `castui.js`） | PASS（`node --check` 均 exit 0） | `artifacts/3.5.152-integration/hostmatch/js-check.log` |
| 主 App clean 离线构建 | PASS 443/3.5.152；192,228,969 B；SHA-256 `bae9c09b6322657740d7eeac78381d503a73990f834372ce75f8aa6737137bed`；MD5 `57FD46F5F707B7C125D33488E341FF1C`；aapt 443/3.5.152；12 分卷重组一致 | `artifacts/3.5.152-main/clean-build.log`、`split.log` |
| 接收端 1.0.23 单测/构建 | PASS：`:domain:test --offline` **171 tests / 0 failures / 0 errors**（新增 `SnapshotPolicyTest` 9 例，旧 162 无回归）；`:app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` 24 / 1.0.23，权限与 1.0.22 完全一致无新增危险权限、无 `.so`；APK 7,082,046 B / SHA-256 `88433dab91f5dd4b647e64210695ef080e3ffd67a2b78d9a952c7e689a028e97` / MD5 `e3535610a179ac46b8cfca2bca893a6c` | `artifacts/castreceiver-1.0.23/domain-test.log`、`app-assemble-debug.log`、`SHA256SUMS.txt` |
| 主 Release 13 附件逐卷匿名校验 / 清 v3.5.151 旧附件 | PASS：主 Release `v3.5.152` 13 附件（manifest `4480624` + parts `4480641/4480667/4480682/4480694/4480709/4480739/4480759/4480773/4480782/4480784/4480787/4480789`）匿名逐卷 SHA-256 全一致 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192228969`；旧 `v3.5.151` 13 附件已清理 `left 0` | `artifacts/3.5.152-main/release-verify.log`、`cleanup-35151.log` |
| 接收端 1.0.23 Release 匿名校验 | PASS：接收端 Release `castreceiver-v1.0.23` 附件 `4480846`/`4480851` 匿名下载 APK SHA-256 `88433dab…28e97` 一致 | `artifacts/castreceiver-1.0.23/release-verify.log` |

## 3.5.151 主机验证结果（历史）

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 会话丢失判定：空 CurrentURI / 不一致 / 换 IP 同会话 / NO_MEDIA_PRESENT / 位置明显丢失 / 短进度 / 片尾不误判 / posOk=false | PASS（`SessionRecoveryHarness` 107/107） | `artifacts/3.5.151-integration/hostmatch/session-recovery.log` |
| 同步计划与防重复起播：同 URI 位置接近零命令；仅缺 Play/Pause 时补发；`syncPosition` 采用接收端位置 | PASS（107/107） | `session-recovery.log` |
| 重下顺序：`SetAVTransportURI→SetNextAVTransportURI→Seek→SetVolume→SetMute→Play/Pause`，播放/暂停状态、进度、音量、静音、预载/清空恢复 | PASS（107/107 模拟序列+源码接线断言） | `session-recovery.log` |
| 失败退避与中文 interrupted：SetAV/预载/Seek/Play 失败中止重试、窗口内成功恢复、超窗中文中断、普通网络失败不误判 | PASS（107/107） | `session-recovery.log` |
| `CastService` 接线：重连 probe、轮询重连走 attemptReconnect、intact 不重下、`onCastSessionReloaded` 预载、诊断“会话恢复”行、版本 442/3.5.151 | PASS（107/107 源码接线断言） | `session-recovery.log` |
| LanPortal 生成 JS 语法（`recent.js` / `castui.js`） | PASS（`node --check` exit 0） | `artifacts/3.5.151-integration/hostmatch/recent.js`、`castui.js` |
| 主 App clean 离线构建 | PASS 442/3.5.151；192,212,585 B；SHA-256 `94802e6f…bad8c73`；MD5 `E7CE673DD9C881EFBB7C77D7806E9B7B`；aapt 442/3.5.151；12 分卷重组一致 | `artifacts/3.5.151-main/clean-build.log`、`split.log` |
| 接收端 1.0.22 单测/构建 | PASS：`:domain:test --offline` **162 tests / 0 failures / 0 errors**（新增 `CastSessionSnapshotTest` 10 例，旧 152 例无回归）；`:app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` 23 / 1.0.22，权限与 1.0.21 一致无新增危险权限、无 `.so`；APK 7,078,061 B / SHA-256 `17bb12bc…54b5c5` / MD5 `dcd2464721242b7290a679346e9669ff` | `artifacts/castreceiver-1.0.22/domain-test.log`、`app-assemble-debug.log`、`SHA256SUMS.txt` |
| 主 Release 13 附件逐卷匿名校验 / 清 v3.5.150 旧附件 | PASS：主 Release `v3.5.151` 13 附件（manifest `4479606` + parts `4479609/4479610/4479614/4479617/4479620/4479621/4479626/4479629/4479630/4479631/4479632/4479635`）匿名逐卷下载 SHA-256 全一致 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192212585 manifest_sha256=94802e6f…bad8c73`；旧 `v3.5.150` 13 附件已删 `left 0` | `artifacts/3.5.151-main/release-verify.log`、`cleanup-35150.log` |
| 接收端 1.0.22 Release 匿名校验 | PASS：接收端 Release `castreceiver-v1.0.22` 附件 `4479742`/`4479743` 匿名下载 APK SHA-256 `17bb12bc…54b5c5` 一致 | `artifacts/castreceiver-1.0.22/release-verify.log` |

## 3.5.150 主机验证结果（历史）

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 队列重排/移除/当前项删除后继与末尾回退/空队列停止/历史已完成项保留 | PASS（`CastQueueHarness` 95/95） | `artifacts/3.5.150-integration/hostmatch/cast-queue.log` |
| seq/list/one/shuffle 下一项语义、`one` 手动下一项一次性覆盖与推进消费、手动立即播放 immediate | PASS（95/95） | `cast-queue.log` |
| 非法下标/空队列/首尾越界/当前项设下一项/单项设下一项/未变化模式中文错误且不破坏原状态 | PASS（95/95） | `cast-queue.log` |
| `CastPolicy` 纯 JVM 无 Android 依赖；标题/时长/类型保留 | PASS（95/95） | `cast-queue.log` |
| `LanCastBridge.editQueue` revision 冲突 409/非法中文/清旧 next token/重新登记新 token/`SetNextAVTransportURI` 覆盖与清空/串行 `PREFETCH_EXEC`+`prefetchGen`/旧接收端静默降级/历史写回/重启计划 | PASS（95/95 源码接线断言） | `cast-queue.log` |
| LanPortal `/api/cast/queue`+队列面板 DOM/当前下一项已预载 badge/立即播放-下一项-上移-下移-移除/模式下拉/深色主题/stop+start 复用切项；CastService 历史队列与 playlistIndex 回写；MainActivity 宿主；版本 441/3.5.150 | PASS（95/95 源码接线断言） | `cast-queue.log` |
| LanPortal 生成 JS 语法（`recent.js` / `castui.js`） | PASS（`node --check` exit 0） | `artifacts/3.5.150-integration/hostmatch/recent.js`、`castui.js` |
| 主 App clean 离线构建 | PASS 441/3.5.150；192,212,585 B；SHA-256 `1c4dd304…69fab8`；aapt 441/3.5.150；12 分卷重组一致 | `artifacts/3.5.150-main/clean-build.log`、`split.log` |
| 接收端 1.0.21 单测/构建 | PASS：`:domain:test --offline` **152 tests / 0 failures / 0 errors**（新增 9 例，旧 143 例无回归）；`:app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` 22 / 1.0.21，权限与 1.0.20 一致无新增危险权限、无 `.so`；APK 7,065,221 B / SHA-256 `995e5bfe…bc7d0` | `artifacts/castreceiver-1.0.21/domain-test.log`、`app-assemble-debug.log`、`SHA256SUMS.txt` |
| 主 Release 13 附件逐卷匿名校验 / 清 v3.5.149 旧附件 | PASS：主 Release `v3.5.150` 13 附件（manifest `4477433` + parts `4477451/4477453/4477458/4477461/4477466/4477470/4477473/4477477/4477479/4477481/4477482/4477483`）匿名逐卷下载 SHA-256 全一致 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192212585 manifest_sha256=1c4dd304…69fab8`；旧 `v3.5.149` 13 附件已删 `left 0` | `artifacts/3.5.150-main/release-verify.log`、`cleanup-35149.log` |
| 接收端 1.0.21 Release 匿名校验 | PASS：接收端 Release `castreceiver-v1.0.21` 附件 `4477550`/`4477558` 匿名下载 APK SHA-256 `995e5bfe…bc7d0` 一致 | `artifacts/castreceiver-1.0.21/release-verify.log` |

## 3.5.149 主机验证结果（历史）

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 目标时间夹取 0~duration、未知时长防负、±10s/±30s 步进与 0/duration 边界 | PASS（`CastSeekHarness` 106/106） | `artifacts/3.5.149-integration/hostmatch/cast-seek.log` |
| 毫秒 ↔ HH:MM:SS/MM:SS 格式、`HH:MM:SS(.f)`/`MM:SS(.f)`/纯秒/非法/负数解析 | PASS（106/106） | `cast-seek.log` |
| GetPositionInfo/GetMediaInfo 命名空间 XML 位置与时长解析、缺失/回退 0 | PASS（106/106） | `cast-seek.log` |
| 拖动抑制轮询回写、±3000ms 落点确认、`pollStartedAt` 旧轮询抑制、6000ms 超时释放、成功目标/失败回滚 | PASS（106/106，含状态机模拟） | `cast-seek.log` |
| 图片/旧接收端/离线中文错误分类与 UI 状态文案（错误优先/拖动/等待确认/未知时长/正常） | PASS（106/106） | `cast-seek.log` |
| `DlnaSender Seek` SOAP `REL_TIME`/`H:MM:SS` 与 GetMediaInfo 源码接线；`CastService` pending/清理/无 `lastError` 写入 | PASS（106/106 源码接线断言） | `cast-seek.log` |
| LanPortal `/api/cast/seek` target/offset + 进度条/四档按钮 + 待确认/错误文案；CastMiniBar 紧凑进度 ±10s；MainActivity 回调 | PASS（106/106 源码接线断言） | `cast-seek.log` |
| LanPortal 生成 JS 语法（`recent.js` / `castui.js`） | PASS（`node --check` exit 0） | `artifacts/3.5.149-integration/hostmatch/recent.js`、`castui.js` |
| 主 App clean 离线构建 | PASS 440/3.5.149；192,196,205 B；SHA-256 `96016b1d…dfd141f`；aapt 440/3.5.149；12 分卷重组一致 | `artifacts/3.5.149-main/clean-build.log`、`split.log` |
| 接收端 1.0.20 单测/构建 | PASS：`:domain:test --offline` **143 tests / 0 failures / 0 errors**（新增 19 例，旧 124 例无回归）；`:app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` 21 / 1.0.20，权限与 1.0.19 一致无新增危险权限；APK 7,191,133 B / SHA-256 `ccdfada6…9c252` | `artifacts/castreceiver-1.0.20/domain-test.log`、`app-assemble-debug.log`、`SHA256SUMS.txt` |
| 主 Release 13 附件逐卷匿名校验 / 清 v3.5.148 旧附件 | PASS：主 Release `v3.5.149` 13 附件匿名逐卷下载 SHA-256 全一致 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192196205 manifest_sha256=96016b1d…dfd141f`；旧 `v3.5.148` 13 附件已删 `left 0` | `artifacts/3.5.149-main/release-verify.log`、`cleanup-35148.log` |
| 接收端 1.0.20 Release 匿名校验 | PASS：接收端 Release `castreceiver-v1.0.20` 附件匿名下载 APK SHA-256 `ccdfada6…9c252` 一致 | `artifacts/castreceiver-1.0.20/release-verify.log` |

## 3.5.148 主机验证结果（历史）

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 发送端 RenderingControl 请求构造 Get/SetVolume、Get/SetMute、0/100 边界、XML 转义 | PASS（`CastVolumeHarness` 114/114） | `artifacts/3.5.148-integration/hostmatch/cast-volume.log` |
| 响应解析（CurrentVolume/CurrentMute、命名空间、越界夹取、布尔文本、非法/缺失） | PASS（114/114） | `cast-volume.log` |
| 0~100 夹取/步进边界、静音独立保留、取消静音恢复原音量、调音量不清静音 | PASS（114/114） | `cast-volume.log` |
| 新投屏/断线重连读取、5 秒轮询节流、旧轮询响应不覆盖新命令、停止/新投屏清理 | PASS（114/114） | `cast-volume.log` |
| 旧接收端（401/500/501/701/Invalid Action）与离线/超时中文降级及恢复 | PASS（114/114） | `cast-volume.log` |
| 发送端接线：DlnaSender/CastService/LanPortal `/api/cast/volume`/滑条/CastMiniBar/MainActivity/LanCastBridge | PASS（114/114 源码接线断言） | `cast-volume.log` |
| LanPortal 生成 JS 语法（`recent.js` / `castui.js`） | PASS（`node --check` exit 0） | `artifacts/3.5.148-integration/hostmatch/recent.js`、`castui.js` |
| 旧 3.5.147 音频续播 harness 回归 | PASS（`AudioResumeHarness` 75/75） | `artifacts/3.5.148-integration/hostmatch/old/audio-resume-regression.log` |
| 主 App clean 离线构建 | PASS 439/3.5.148；192,196,205 B；SHA-256 `5fb663b3…5f8319a`；aapt 439/3.5.148；12 分卷重组一致 | `artifacts/3.5.148-main/clean-build.log`、`split.log` |
| 接收端 1.0.19 单测/构建 | PASS：`:domain:test --offline` **124 tests / 0 failures / 0 errors**（新增 18 例，旧 106 例无回归）；`:app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` 20 / 1.0.19，权限与 1.0.18 一致无新增危险权限；APK 7,063,932 B / SHA-256 `f7003ad7…a03c7e` | `artifacts/castreceiver-1.0.19/domain-test.log`、`app-assemble-debug.log`、`SHA256SUMS.txt` |
| 主 Release 13 附件逐卷匿名校验 / 清 v3.5.147 旧附件 | PASS：主 Release `v3.5.148` 13 附件（manifest `4475551` + parts `4475560/4475565/4475570/4475580/4475589/4475602/4475607/4475610/4475611/4475615/4475621/4475629`）匿名逐卷下载 SHA-256 全一致 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192196205 manifest_sha256=5fb663b3…5f8319a`；旧 `v3.5.147` 13 附件已删 `left 0` | `artifacts/3.5.148-main/release-verify.log`、`cleanup-35147.log` |
| 接收端 1.0.19 Release 匿名校验 | PASS：接收端 Release `castreceiver-v1.0.19` 附件 `4475426`/`4475429` 匿名下载 APK SHA-256 `f7003ad7…a03c7e` 一致 | `artifacts/castreceiver-1.0.19/release-verify.log` |

## 3.5.147 主机验证结果（历史）

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 音频投屏 `startMs` 规则（正数保留 / 负数忽略 / 超长夹取 / 非法中文提示 / 图片强制 0 / 音频不归零 / 视频保留） | PASS（`AudioResumeHarness` 75/75） | `artifacts/3.5.147-integration/hostmatch/audio-resume.log` |
| 音频进度周期落盘节流 + 历史 `kind/playMode/queue/playlistIndex` 持久化 + 同 id 覆盖置顶 | PASS（75/75；`audio-resume.log`） | `AudioResumeHarness.java`、`audio-resume.log` |
| 历史卡片「上次听到 mm:ss · 接着听 / 从头播放」、toast 字段 `resumedFromMs/startMsApplied/startMsIgnored/startMsNote` 一致 | PASS（75/75 + 两段生成 JS `node --check` 通过） | `recent.js`、`castui.js`、`audio-resume.log` |
| 回本地恢复：停止 / 自然播完 / 失败 audio seek 到远端位置（末尾 300ms→0）+ 原播放状态恢复；无历史 / 显式从头 / 停止清理 | PASS（75/75，含源码接线断言） | `AudioResumeHarness.java`、`audio-resume.log` |
| 队列推进 seq/list/one/shuffle 与预载切换：旧项写 `completed` 结束进度、新项下标/队列/模式/进度同步 | PASS（75/75） | `audio-resume.log` |
| LanPortal 生成 JS 换行转义修复（4 处 `join('\n')`→`join('\\n')`） + 导出脚本语法校验 | PASS（`recent.js` / `castui.js` 均 exit 0） | `artifacts/3.5.147-integration/hostmatch/recent.js`、`castui.js` |
| 主 App clean 离线构建 | PASS 438/3.5.147；192,179,821 B；SHA-256 `273a9fb9…88bce8`；aapt 438/3.5.147；12 分卷重组一致 | `artifacts/3.5.147-main/clean-build.log`、`split.log` |
| 接收端 1.0.18 单测/构建 | PASS：`:domain:test --offline` **106 tests / 0 failures / 0 errors**（新增 `CastSessionAudioPendingSeekTest` 9 例 + `CastSessionPreviousTest` 7 例）；`:app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` 19 / 1.0.18，无新增危险权限；APK 7,697,558 B / SHA-256 `374eb933…a68d2a` | `artifacts/castreceiver-1.0.18/domain-test.log`、`app-assemble-debug.log`、`SHA256SUMS.txt` |
| 主 Release 13 附件逐卷匿名校验 / 清 v3.5.146 旧附件 | PASS：主 Release `v3.5.147` 13 附件（manifest `4474790` + parts `4474791/4474797/4474801/4474805/4474806/4474807/4474808/4474809/4474810/4474814/4474818/4474820`）匿名逐卷下载 SHA-256 全一致 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192179821`；旧 `v3.5.146` 13 附件已删 `left 0` | `artifacts/3.5.147-main/release-verify.log`、`cleanup-35146.log` |
| 接收端 1.0.18 Release 匿名校验 | PASS：接收端 Release `castreceiver-v1.0.18` 附件 `4474748`/`4474752` 匿名下载 APK SHA-256 `374eb933…a68d2a` 一致 | `artifacts/castreceiver-1.0.18/release-verify.log` |

## 保留真机清单（设备上线后补测）

### 0) 连续后台自动连播多集链（主 App 3.5.154）+ 接收端 1.0.25 AutoNext 历史/OSD

**主 App：离开播放页后 EP2→EP3/EP4… 多集链**
- [ ] 播放页播放 EP1 自然播完自动切 EP2 后关闭/销毁 WebView：确认新会话自动挂载 EP2 页面解析出的下一集 clue（页面 URL/Referer/UA/Cookie/标题/集数），EP2 自然播完无需重新打开 WebView 自动续投 EP3，再播完续 EP4/EP5；每集切换间隔合理、无黑屏卡死、无旧 OSD/旧错误弹出。
- [ ] 每集写 `completed` 历史、同步通知/迷你条/LanPortal 标题与集数、进度更新；确认集标题为「第 N 集」或页面标题组合，不出现旧集标题残留。
- [ ] 通知、迷你条、LanPortal 控制面板显示「后台自动连播中 · 下一集 第 N 集/标题」或「后台自动连播中 · 正在解析下一集…」；停止后显示「后台自动连播已停止：原因」（中文）。
- [ ] 防循环与边界：重复页面 URL / 重复直链立即停止（「下一集页面重复/直链重复，已停止自动连播（防循环）」）；连续自动集数达到 50 集停止；解析超时 10 秒按 completed 中文提示停止；解析页无直链 / 无下一集 / 连续失败均中文提示并停止，不无限重试。
- [ ] 取消路径：解析或切集期间显式 Stop、低电保护触发、发起新投屏、用户关闭自动连播，立即取消后台解析/待切任务；不残留旧定时器/旧回调/旧 token；旧代理会话 token 失效并由新会话重建（抓包或日志核对无旧 token 继续可用/无泄漏）。
- [ ] 切集期间沿用现有代理（含 LAN 地址与 Range）、字幕/音轨选择、音量/静音策略与进度策略；网络波动时按失败分类停止且保留当前已播记录。
- [ ] 最后一集自然播完以「已是最后一集，播放结束」completed 收尾；Activity 重新附着后链内会话仍走后台解析纯 HTTP 不依赖 WebView。

**接收端 1.0.25：AutoNext 切集配合**
- [ ] 发送端自动连播/后台解析切集下发 `SetAVTransportURI` 带 `X-AgentOS-AutoNext: 1`：接收端旧当前项压入有界历史栈，历史保留、不当作全新投屏清空；OSD/通知中文显示「自动连播：新标题」；标题/进度更新；新标题未知时兜底「未知标题」。
- [ ] 带标记切集保留音量/静音与用户音轨/字幕偏好；Previous 可回退旧项、Next/`SetNextAVTransportURI` 覆盖/清除行为保持兼容；错误码与 1.0.24 恢复交接不回归。
- [ ] 无该标记的新 `SetAVTransportURI` 仍按既有约定开启新投屏：清队列/清历史，不带 AutoNext OSD。
- [ ] 首页/自检显示「自动连播接管：<标题>，历史 N 项」，诊断导出 `autoNext=1 title=… history=N`（无敏感头）；恢复快照/事件快照保存正常。
- [ ] 开机暂停恢复态/恢复加载中收到带 AutoNext 标记的新源：按既有恢复交接策略接管并取消旧恢复，不弹错误、旧回调不覆盖新状态。

### 1) 恢复边界 A/B（主 App 3.5.153）+ 接收端 1.0.24 恢复交接竞态

**边界 A：bridge 延迟附着时的 Next 预载恢复**
- [ ] `CastService` 进程重建恢复时 bridge 尚未附着：诊断/快照保留待重放 Next 请求，迷你条与 LanPortal 面板显示「正在恢复预载」；未附着期间不得误发 `clearNextAVTransportURI` 清空 Next。
- [ ] bridge/UI 附着后自动重放 `SetNextAVTransportURI`：校验会话键、代次、UDN、有效期（120s），确认接收端 Next 生效且旧任务不能覆盖新状态。
- [ ] 附着前恢复已完成（恢复完成但 bridge 后附着）：预载仍按同一会话补发一次，不重复发送。
- [ ] 附着期间再次编辑队列：旧待重放任务作废并按新队列重建/取消；附着期间显式 Stop 或新投屏：待重放取消、代次作废，不出现旧 Next 串台。
- [ ] 真机观察：走完整“恢复中→bridge 附着→Next 生效→播放切下一集”链路，并验证新投屏/Stop 竞态下无旧任务残留。

**边界 B：LanPortal 直连模式恢复**
- [ ] 直连会话快照 + LanPortal 持久化启用：进程重建后单次拉起 LanPortal/恢复路由注册表与 token，恢复后 LanPortal 面板可继续投屏/队列/音量操作；核对不出现重复服务实例、端口不泄漏。
- [ ] 低电保护期间：不拉起 LanPortal，中文提示降级（如「低电保护中未启动内网服务台，已切换媒体代理恢复」），恢复走代理且可继续播放。
- [ ] token/端口无法恢复或 LanPortal 未在 2.5s 超时内就绪：自动降级 `CastMediaProxy` 新本地 URL，按 3.5.152 重下状态机重新下发当前源，保留进度/预载/字幕/音量；诊断/UI 显示中文降级原因，不再对失效旧 URL 空转。
- [ ] 显式 Stop：清理活跃会话与待重放，但不改变 LanPortal 原启用状态（重启/再次投屏仍按原启用状态）。
- [ ] 原有 LanPortal 直连正常播放、HTTPS/门户端口配置与 3.5.146 策略回归。

**接收端 1.0.24：恢复交接竞态**
- [ ] 快照恢复旧源处于加载/重试中：发送端下发新 `SetAVTransportURI` 后立即取消旧加载/重试/PendingSeek，清掉旧 OSD 提示；旧源的迟到 READY/error 回调不覆盖新源状态、不弹错误。
- [ ] 恢复加载中收到 `SetNextAVTransportURI`/`Play`/`Pause`/`Seek`/`SetVolume`：按 `RestoreHandoffPolicy` 接管或应用，保留音量静音与用户音轨/字幕偏好；旧源失败后新投屏立即恢复正常。
- [ ] 开机自启暂停恢复态（BOOT→PAUSED）：收到 Play 或其他控制命令正常接管播放，不自动出声。
- [ ] 重复恢复请求幂等（不重复 prepare/不重置已有进度），诊断记录交接动作与中文结果（首页/自检「上次接管：…」、诊断导出 `handoff=`）。
- [ ] 既有 86 项控制点 E2E、字幕 16 项、断网恢复、队列/预载、音量静音、进度等夜间回归项回归。

### 2) 发送端进程被杀会话恢复 + 接收端进程/开机恢复模式（3.5.152 / 接收端 1.0.23）

- [ ] 设备安装主 App 3.5.152/443 与接收端 1.0.23/vc24，核对 APK SHA-256/MD5；X500 只装接收端（勿动 vmprobe）；确认设备在线时间与当前媒体音量/静音状态。
- [ ] 发送端进程被杀恢复（同端口/token 复用）：投屏播放至非零进度（视频/音频各一）→ `adb shell am kill com.agentos.vmprobe` 或系统回收后由 START_STICKY/空 intent 重建 → 核对通知与迷你条先显示中文「正在恢复上次投屏…」，随后自动恢复接收端、代理端口/token 尽量复用、进度同步不从头、音量/静音回补、GENA 事件订阅与轮询恢复、通知/迷你条/历史进度正常、无重复会话/重复 token/端口泄漏。
- [ ] 发送端进程被杀恢复（新端口重下）：占住原代理端口或改变网络使原端口不可用→重建后生成新代理 URL→核对 `SetAVTransportURI`+`SetNextAVTransportURI` 预载+`Seek`+音量/静音+`PLAYING/PAUSED` 按序重下，接收端起播到目标进度，未重复起播/未遗留旧 token。
- [ ] 发送端同 UDN 换 IP 重连：接收端换 IP 后杀发送端进程重建→经 SSDP/缓存按 UDN 找回同一接收端并恢复；若接收端会话仍匹配同 URI 且位置接近只同步不重下；空/不一致/位置明显丢失才重下。
- [ ] 恢复失败退避/超窗：恢复期间接收端不可达或拒绝重下→按 1/2/4/6s 退避重试，30s 窗口内可恢复；超窗以 interrupted 中文提示收尾、历史保留「接着看」可续播；显式通知栏 Stop 或自然播完结束后杀进程重启不恢复；配置损坏/过期快照丢弃并中文提示、可重新投屏。
- [ ] 发送端恢复可观测/诊断：投屏面板与诊断显示上次恢复结果（成功源/进度/耗时；失败中文原因）；`LanCastBridge.statusJson`/LanPortal 面板恢复中样式与上次恢复文案正常；敏感请求头不出现在日志/面板/诊断导出。
- [ ] 接收端进程被杀重建（AUTO）：接收端播放中/暂停中分别杀进程或系统回收重建→新鲜 PLAYING 自动续播、PAUSED 保持暂停，当前源/PendingSeek 落点/Next 预载/历史栈≤10/音量静音/字幕音轨偏好还原；首页/自检/诊断显示「上次恢复：自动续播…」及快照年龄/大小/模式/耗时。
- [ ] 接收端开机自启（BOOT_COMPLETED → PAUSED）：接收端原为 PLAYING 时重启设备→开机自启只恢复为暂停态，准备源/落点/Next/历史/音量静音但**不自动外放**，OSD/通知显示中文「已恢复上次播放，按播放键继续」；首页/自检/诊断显示「已暂停待继续」；按播放键后从落点继续且音量/静音正确。
- [ ] 接收端恢复策略边界：`restoreMode(auto/paused/none)` 对过期>24h/损坏/缺源/STOPPED/NO_MEDIA/明确 Stop 均 NONE 丢弃并中文诊断不崩溃；诊断导出含 `restore/mode/ageMs/sizeBytes/elapsedMs/reason` 且无敏感头；权限清单与 1.0.22 一致无新增危险权限、无 `.so`。
- [ ] 回归 1.0.22/3.5.151 遗留：接收端队列/历史/音量/Seek/字幕偏好与旧协议；发送端断线重连会话丢失重下/防重复起播/普通断网不误判；主 App 3.5.152 未破坏 86 项控制点 E2E、字幕 16 项、轨道面板、Big5 清晰帧、断网恢复等既有夜间项。

### 3) 接收端进程重启会话恢复 + 发送端断线重连会话丢失兜底（3.5.151 / 接收端 1.0.22）

- [ ] 设备安装主 App 3.5.151/442 与接收端 1.0.22/vc23，核对 APK SHA-256/MD5；X500 只装接收端（勿动 vmprobe）。
- [ ] 接收端进程被杀恢复（视频）：投屏视频播放至非零进度并暂停→`adb shell am kill com.agentos.castreceiver`（系统回收/START_STICKY 重建）→核对当前源重建、READY 后进度落点恢复不从头、状态与暂停一致、音量静音恢复、诊断中文记录“已恢复上次会话…”。
- [ ] 接收端进程被杀恢复（音频）：音频播放中杀进程重建→自动继续播放、进度落点、音量/静音还原；验证 Next 预载与有界历史栈≤10 还原，Previous/Next 衔接正确。
- [ ] 恢复策略边界：暂停态重启保持 `PAUSED_PLAYBACK`；播放态重启自动续播；损坏/缺源/状态非法快照丢弃并中文诊断，不崩溃、可重新投屏；超过 24h 过期快照丢弃并中文记录。
- [ ] 快照清空/覆盖：显式 Stop、空队列自然结束、明确失败/用户关闭后核对无快照残留；新 `SetAVTransportURI` 覆盖旧快照，重启不会恢复旧源；正常暂停/播放/队列/历史/音量变化 5 秒定时与 300ms 节流落盘。
- [ ] 发送端断线重连会话丢失（接收端重启）：播放中令接收端进程被杀/重建（或模拟 CurrentURI 为空/不一致）→发送端探测 GetTransportInfo/GetPositionInfo/GetMediaInfo 后按 `SetAVTransportURI→SetNextAVTransportURI→Seek→音量静音→回补 PLAYING/PAUSED` 重下；核对代理会话/预载/字幕/进度保留、无重复 token/代理泄漏、恢复后继续 GENA 事件与轮询。
- [ ] 防重复起播：接收端仅短暂断网/重启但已自行恢复同 URI 且位置接近→发送端只同步位置/状态、不重下 SetAVTransportURI、不重复 Play；仅缺 Play/Pause 时才补发。
- [ ] 同 UDN 换 IP：接收端换 IP（DHCP/热重启）后仍识别同一代理会话，不误判会话丢失；不同会话/旧 token 则正确判定不一致并重下。
- [ ] 失败退避与中断：重下失败/接收端不可达时按既有退避重试，窗口内恢复成功；超窗以 interrupted 收尾并中文提示「接收端会话丢失且重新下发失败，投屏已中断」/普通断网「投屏连接中断，已停止」；普通断网不误判会话丢失。
- [ ] 接收端 1.0.21 队列/上一项下一项回归（继承 3.5.150 清单）：SetNext 多次覆盖、空串清空 200、非法 URI 402 保留、Previous/Next 历史栈与旧预载清理、字幕/音轨偏好沿用、Seek/音量/OSD/诊断不回归。

### 4) 投屏播放队列管理与预载同步（3.5.150 / 接收端 1.0.21）

- [ ] 设备安装主 App 3.5.150/441 与接收端 1.0.21/vc22，核对 `base.apk` SHA-256/MD5；X500 只装接收端（勿动 vmprobe）。
- [ ] LanPortal 投屏控制面板展示完整队列：序号、标题、时长/类型、当前项高亮、下一项与已预载标记；手机/平板换行布局与浅/深色主题正常，图片投屏隐藏队列。
- [ ] 模式下拉与 `seq/list/one/shuffle`：顺序到末尾停止、列表循环回绕、单曲循环当前项循环、随机轮转；`one` 模式下手动「立即播放」立即切项、手动「下一项」一次性生效并在播到该项后恢复单曲循环。
- [ ] 队列编辑：「立即播放」经 stop+start 复用新会话/代理 token/字幕/续播/音量/进度清理逻辑切到目标；「下一项」把目标移到当前项之后并覆盖预载；「上移/下移」不改当前播放；「移除」非当前项不打断播放、移除当前项自动切后继（末项回退前项）、移空停止并中文提示。
- [ ] 编辑后预载同步：任何改变下一项的编辑重新登记新代理 token 并 best-effort 下发 `SetNextAVTransportURI` 覆盖旧预载；无下一项或移空调用清空预载；旧 token 失效；`nextTitle/nextRel/nextPrefetched/nextSupported` 与队列快照回显一致。
- [ ] 旧接收端降级：不支持预载的旧版接收端编辑后静默降级无错误弹窗，手动切项/本地队列推进仍可用；断网/离线编辑中文提示且不破坏当前播放。
- [ ] 并发与非法：旧 `queueRevision` 提交返回中文「队列已被其他操作更新」；非法下标/空队列/首尾越界/当前项设下一项/无变化模式均中文提示，当前播放不中断、按钮不卡死。
- [ ] 历史回填：编辑后历史记录队列/playlistIndex/模式同步更新，已完成项与旧历史条目保留；停止/新投屏后新记录下标正确。
- [ ] 接收端 1.0.21：`SetNextAVTransportURI` 多次覆盖只保留最新项；空串/空白 NextURI 清空待播返回 200；非法 URI 返回规范 402 且不破坏已有待播；`GetMediaInfo`/`GetAgentOSNextStatus` 回显与实际待播一致。
- [ ] 接收端 1.0.21：视频与音频统一历史栈 ≤10；`Next` 优先消费预载、无待播规范 701；`Previous` 按历史回退、清理旧预载并重载、进度重置、字幕/音轨偏好合理；新 `SetAVTransportURI`/Stop 清空队列与历史；Seek/音量/OSD/诊断不回归。

### 5) 远程进度/快进快退（3.5.149 / 接收端 1.0.20）

- [ ] 四台设备安装主 App 3.5.149/440 与接收端 1.0.20/vc21，核对 `base.apk` SHA-256/MD5；X500 只装接收端（勿动 vmprobe）。
- [ ] LanPortal 投屏控制面板：进度条显示当前/总时长，拖动中不被 1.5s 轮询回写、松手跳转；`−30秒/−10秒/+10秒/+30秒` 按钮步进与 0/duration 边界夹取正确，中文状态显示拖动中/等待确认/错误/未知时长禁用；图片投屏隐藏进度行并中文拒绝。
- [ ] `/api/cast/seek` 直调验证：`targetMs` 正常与越界夹取、`offsetMs=-30000/+10000`、`targetMs=-1` 夹取 0、非整数/缺参数 400 中文、未投屏/重连中/图片/未知时长 409 中文、离线/旧接收端 502 中文；成功返回 `mode/targetMs/durationMs/message/status`。
- [ ] 远程 Seek 落点闭环：发送 Seek 后 `GetPositionInfo` 在 1~2 个轮询内返回目标附近位置并清除 pending；播放中目标前移 ±3000ms 内确认；旧轮询响应不覆盖目标；接收端暂停/缓冲/重连时 pending 保持到落点或 6000ms 超时提示「未确认到达目标进度，已按实际位置显示」。
- [ ] 失败回滚与降级：对旧版接收端（缺 Seek/501/500/701）或断网设备 Seek 返回中文「旧版接收端…升级 1.0.20+」/「接收端离线…」并回退旧位置，不打断播放、不写最近一次错误、不崩溃；恢复后再次 Seek 成功。
- [ ] 停止/结束/新投屏/切换设备清理 pending 与 `seekError`，面板与 CastMiniBar 不残留旧跳转状态；CastMiniBar 第二行紧凑进度与 ±10s 生效且不挤压原暂停/音量/下一集/停止按钮，浅/深色主题正常。
- [ ] 接收端 1.0.20：AVTransport `Seek` 的 `REL_TIME`/`ABS_TIME`/`_MS`/`MS` 与 `HH:MM:SS`/`MM:SS`/纯秒解析、0~duration 夹取；缺参 402、不支持 Unit 710、非法目标 711、图片/直播/非活跃 701 且不崩溃；SCPD 与 `GetCurrentTransportActions` 一致。
- [ ] 接收端 1.0.20：缓冲/`TRANSITIONING`/加载中 Seek 在 READY 后应用一次；重载/重试未落点保留并重放，`onPlayerError` 不清空；新源/Stop/队列推进清空；`GetPositionInfo` 落点前回显目标、落点后跟随播放器；`GetMediaInfo` 时长为当前项不串预载下一项。
- [ ] 接收端 1.0.20：图片项 Seek 被忽略、动作不含 `Seek`、SOAP 返回规范错误不崩溃；诊断导出含 Seek 来源（远端 SOAP/本机）、目标、结果（已应用/未落点保留重试）与耗时；OSD 保留既有中文提示；既有 86 项控制点 E2E、音量/静音与音频续播不回归。

### 6) 远程音量/静音（3.5.148 / 接收端 1.0.19）

- [ ] 四台设备安装主 App 3.5.148/439 与接收端 1.0.19/vc20，核对 `base.apk` SHA-256/MD5；X500 只装接收端（勿动 vmprobe）。
- [ ] LanPortal 投屏控制面板：滑条显示接收端当前真实音量（新投屏即读取）、拖动松手设置成功；+/- 每次 5 并夹取 0/100 边界中文提示；静音/取消静音按钮文案正确；`音量 N%` / `已静音 · 音量 N%` 显示与接收端一致。
- [ ] `/api/cast/volume` 直调验证：`get`、`set&volume=40`、`set&volume=150` 夹取 100、`set&volume=-3` 夹取 0、`set&volume=abc` 返回 400 中文、`mute&muted=1/0/true/false`、缺参数/非法参数中文、无会话/非直连/图片会话 409/502 中文。
- [ ] 轮询同步：在接收端本机遥控/按键改变音量与静音，1~2 个 1.5s 状态周期 + 5s 节流内面板与 CastMiniBar 自动更新为真实值；发送端本地媒体音量变化不影响面板接收端音量。
- [ ] 断线重连：投屏中断网/重启接收端使其进入重连并恢复后，自动重新读取真实音量/静音并清除旧错误；旧轮询响应不覆盖刚设置的值。
- [ ] 新投屏/切设备读取当前值；停止投屏/结束/新投屏后旧音量/静音/错误状态清除，迷你条与面板不残留；图片投屏隐藏音量控件且接口中文拒绝。
- [ ] 旧接收端/离线降级：对旧版接收端或断网设备操作音量/静音返回中文「旧版接收端…升级 1.0.18+」/「接收端离线…」提示，播放不中断、不崩溃；恢复后轮询可清除降级。
- [ ] CastMiniBar：静音切换、音量 +/- 快捷操作生效并同步接收端与面板；静音图标/文案在取消后恢复；无 rc 或旧设备中文提示且不崩。
- [ ] 接收端 1.0.19：远端 SetVolume 真正只改播放器软件音量（系统铃声/媒体音量不变）；静音时有效输出 0、存储音量保留，取消静音恢复原音量；0/100 边界正确。
- [ ] 接收端 1.0.19：GENA LastChange 音量/静音事件订阅初始值与 GetVolume/GetMute 一致；快速连续变化 300ms 合并推送最新值、相同状态去重；断线/退订不影响会话状态。
- [ ] 接收端 1.0.19：`GetCurrentTransportActions`、`ConnectionManager:GetProtocolInfo`、`SelectPreset`、`GetVolumeDBRange` 回显与 SCPD 一致；`SetVolumeDB/GetVolumeDB` 602；既有 86 项控制点 E2E 不回归。
- [ ] 接收端 1.0.19：播放页本机音量键 ±10 与 OSD 中文/数值、诊断导出含来源（远端/本机）与当前值/有效输出/静音状态；不改变系统媒体音量。

### 7) 音频投屏断点续播（3.5.147 / 接收端 1.0.18）

- [ ] 四台设备安装主 App 3.5.147/438 与接收端 1.0.18/vc19，核对 `base.apk` SHA-256/MD5；X500 只装接收端（勿动 vmprobe）。
- [ ] LanPortal 音频列表投屏：本地音频播到中段点投屏，请求带 `startMs`；接收端从该位置续播，不从头播放。
- [ ] 音频播放队列投屏：seq/list/one/shuffle 四种模式，当前项 `startMs` 生效、下一项预载与切换写入 `completed`，队列/下标/模式同步到历史。
- [ ] 非法 / 超长 / 负数 / 图片规则：负数忽略；超长夹取到时长；非法字符串中文提示「起始进度格式无效，已忽略，从头播放」；图片强制 0；音频不被强制归零、视频保留 `startMs`。
- [ ] 音频投屏期间周期进度落盘：停留 ≥5 秒并前进 ≥2 秒后历史刷新为「投屏中」；历史卡片显示「上次听到 mm:ss · 接着听 / 从头播放」。
- [ ] 历史卡片「接着听」按队列/模式续播（toast 显示「已从 mm:ss 接着听」，ignored 显示原因）；「从头播放」明确从 0 开始。
- [ ] 停止投屏 / 自然播完 / 投屏失败回本地：本地 audio seek 到远端位置并按原播放状态恢复（原在播则继续，原暂停则保持暂停）；末尾 300ms 归 0；无历史从 0；停止后清理待恢复状态。
- [ ] 回显一致性：`resumedFromMs` / `startMsApplied` / `startMsIgnored` / `startMsNote` 在首页、播放页、历史卡片与 toast 字段一致。
- [ ] 接收端 1.0.18：纯音频投屏显示居中音频卡片（标题、封面或音乐图标占位、中文状态、上一项/播放暂停/下一项/停止）；上一项仅历史非空时可用并恢复上一项（保留已预载下一项、连续回退至耗尽）；下一项仅预载时可用并切歌；无队列/历史不显示无效按钮；通知栏标题/状态与 `ACTION_SKIP_TO_PREVIOUS/NEXT` 适配音频且播放/暂停/停止可用；标准 AVTransport `Previous` 回退（空历史 701），视频 UI、DLNA 动作/SOAP 返回与 E2E 协议不回归。
- [ ] 接收端 1.0.18 音频待处理 Seek：缓冲/加载中 AVTransport `Seek` 在 READY 后生效一次；断网/重试后目标不丢失且不从头播放；成功清理；新源/Stop/队列推进清空；诊断日志含音频续播、待处理 Seek 应用结果与重试结果（有界异步）。
- [ ] 接收端 1.0.18 回归：1.0.17 开机自启/复制分享诊断/重试 UI、E2E 86 项、字幕 16 项、队列/OSD/待处理 Seek 11 项。

### 8) maccms / 2020ba9a（离线）

- [ ] 安装主 App 3.5.147/438 + 接收端 1.0.18/vc19，核对 `base.apk` SHA-256/MD5。
- [ ] 服务详情「maccms 网站守卫 · 14 项体检」：确认 14 行（含 PHP ajax 日期修复、索引表健康）、中文状态、最近操作耗时。
- [ ] 点「一键修复」两次验证幂等、结果与耗时；点「重建搜索索引」验证后台 init+step 与日志；点「导出体检日志」验证下载 txt。
- [ ] 2020 真机 maccms 自动 heal 链路（`SITE-GUARD-AJAX-DATE-FIXED` / `SITE-GUARD-TABLE-REPAIR` / `REBUILD`）及 `/index.php/ajax/data?mid=1&limit=2` 200、`/`/搜索/后台 200；体检报告「索引表健康」「PHP ajax 日期修复」截图。
- [ ] 保留：3.5.141 后台自动下一集、3.5.139 切 Tab 保活、3.5.140 迷你条/断线重连、3.5.142 回本地续接。

### 9) LanPortal 8086 / 8446 恢复闭环

- [ ] 首次全新安装/清数据后默认关闭（不强制开启），概览/弹层显示 `未开启（默认关闭 · 点这里开启）`。
- [ ] 手动开启成功 → 显示 `运行中 · HTTP :8086 · HTTPS :8446 · 端口监听正常`；LanPortal 首页 hero 显示 `运行状态：运行中 · HTTP 端口 8086 · HTTPS 端口 8446`；电脑访问 8086/8446 正常。
- [ ] 关闭开关 → 监听停止、守护通知消失、重开 App 保持关闭。
- [ ] 开启后 `adb shell am force-stop com.agentos.vmprobe` / 划掉任务/系统回收 → 守护恢复 8086；重启设备 → 开机恢复 8086；重开 App → 8086 自动恢复且切回主 Host。
- [ ] 低电保护触发后不拉起 LanPortal；充电恢复后自动拉起（含滞回）。
- [ ] 平板/V2055A 拉起 8086 后重跑 `resume_recheck_3dev.py` 10 项全 PASS（解决 3.5.145 的 4 项失败）。
- [ ] 平板队列 4 模板最终逐个完成/失败明确状态、任务不丢、商店不闪；平板授权后后台投屏实拍。

### 10) 接收端 1.0.17 遗留真机

- [ ] 开机自启开关：默认开启、关闭后重启不自动起前台服务、开启后重启自动起接收服务；中文说明与权限不新增危险权限。
- [ ] 自检卡/诊断页：「复制诊断」写入剪贴板、「分享/导出诊断」调起分享；导出 header 含权限/电池/通知/错误历史/近期网络重试记录。
- [ ] 断网重试与待处理 Seek UI：显示 `重试 x/3`、`待处理 Seek` 中文提示与手动重试按钮；断网→恢复后重试计数重置。

### 11) 其它遗留

- [ ] d803 面板焦点/按键复测（确保接收端在前台）、网络重试、Big5 清晰帧、错误历史非空诊断。
- [ ] 主 App 3.5.139/140/142 真实 WebView UI 项；四机跨机互投矩阵（视频/音频/图片/字幕/连播/续播/离开页面保活/新投屏替换/停止）。
- [ ] 2020/平板/ d803/V2055A 上线后补装最终包并核对哈希；X500 只碰接收端（勿动 vmprobe）。
