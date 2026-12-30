# Release 说明 — 主 App 3.5.142（versionCode 433）

> 本轮按用户指示：只做软件/构建/主机侧验证，**未操作任何真机/adb/模拟器**；软件与主机验证完成后由主控发布 Gitee Release（13 附件匿名逐卷校验、清理旧版附件），真机项见 `tools/night-regression-3.5.142.md` 与 `artifacts/3.5.142-receiver-night-items.md`。

## 1. 本版目标

LanPortal 视频投屏断点续播：`/api/cast/start` 支持可选 `startMs`，校验/夹取/非法忽略；Play 后等媒体就绪再可靠 Seek（短退避有限重试），失败降级从头；历史有有效进度时「接着看 / 从头播放」；停止/结束/失败回退本地时续接远端进度并同步 play/pause。

## 2. 实现改动（主仓 `smalleryuan/debian-app`）

- `app/build.gradle.kts`：`versionCode 433` / `versionName 3.5.142`。
- `CastResumePolicy.java`（新增，纯 JVM、无 Android 依赖）：续播阈值与归一化集中于此，主机 harness 与 App 共用。
  - 常量：`MIN_RESUME_MS=5000`、`MIN_DURATION_MS=60000`、`MAX_RATIO=0.9`、`MAX_START_MS=24h`、`SEEK_READY_TIMEOUT_MS=2500`、`SEEK_MAX_RETRIES=3`。
  - `isResumeable(kind, posMs, durMs)`：非图片、≥5s、时长 >60s、未到 90% 末尾、未播完；`normalizeStartMs(raw, kind)` → `StartSpec{startMs, ignored, note}`；`clampToDuration(startMs, durMs)`；`formatHms(ms)`。
- `LanCastBridge.java`：
  - `StartResult` 新增 `startMsIgnored/startMsNote/startMsApplied/resumedFromMs`；`startCast` 经 `CastResumePolicy.normalizeStartMs` 校验夹取并回显提示；成功启动后从 `CastService` 快照回填续播起始进度与落地状态。
  - 状态 JSON 新增 `resumedFromMs/startMsApplied/startMsIgnored/startMsNote`。
- `CastService.java`：会话新增 `startPosMs/resumedFromMs/startMsApplied/startMsIgnored/startMsNote`；`onCastStarted` 按 `out.seekOk`（≤1.5s 视为已应用）回填落地状态；Snapshot 暴露上述字段。
- `CastHistoryStore.java`：`json()` 按策略计算并回显 `resumeable/resumeMs`（旧历史缺字段兜底为不可续播）。
- `DlnaSender.java`：`cast` 新增 `waitTransportReady(d)`（2.5s 轮询 PLAYING/PAUSED_PLAYBACK）与 `seekWithRetry(d, ms)`（300/700/1200ms 退避、最多 3 次）；Seek 失败仅记 `seekOk=false`，不阻断起播。
- `LanPortal.java`：
  - `/api/cast/start` 解析 `startMs` 改为透传原始值（夹取/提示交给桥接层）；响应回显 `startMsIgnored/startMsNote/resumedFromMs/startMsApplied`。
  - 历史再投卡片：有效进度显示「上次看到 mm:ss」+「接着看 / 从头播放」；`replay(it, fromStart)` 接着看带 `startMs=resumeMs`，从头播放传 0。
  - 面板 `screenState`：`resumedFromMs>0 && startMsApplied` 时显示「已从 mm:ss 续播」，并回显 `startMsNote`。
  - `restoreLocal()`：回退本地时按远端 `positionMs` seek 本地 video（ms→s），按原 `localWasPlaying` 恢复播放或保持暂停。
- 未改动：3.5.141 后台续投、3.5.140 断线重连/迷你条、3.5.139 导航保活/page_gone、3.5.138 预载队列与自动推进、字幕链路、图片轮播、音频队列。

### 接收端 1.0.14（versionCode 15，独立仓库 `cast-receiver`）
- 起播/重试阶段 Seek 排队：`PendingSeekPolicy` 在 `TRANSITIONING` 期间缓存 seek 目标，播放器 READY 后自动应用，避免 `SetAVTransportURI+Play` 后立即 Seek/startMs 被初始 0 覆盖或丢失；PLAYING/PAUSED 立即应用；新源/Stop/队列推进清空待处理目标；目标按时长夹取（未知时长仅夹下界）。
- 重试恢复保留 seek 目标与当前位置；`GetPositionInfo`/`GetTransportInfo`/GENA LastChange 继续由会话状态驱动；1.0.10~1.0.13 队列预载/字幕/轨道偏好/网络恢复/重试策略保持。
- Domain 新增 `PendingSeekPolicy` + `PendingSeekPolicyTest`/`CastSessionPendingSeekTest`；`:domain:test` **83 tests / 0 failures / 0 errors**（既有 73 + 新增 10）；clean release APK **5,609,396 B**，SHA-256 `0978af73…14ef8`，vc15/1.0.14；commit `5752d69`，tag `castreceiver-v1.0.14`。

## 3. 主机侧验证（JVM harness，无真机）

- `artifacts/3.5.142-integration/hostmatch/ResumeHarness.java`：**47 项检查全 PASS**（`hostmatch.log`，末行 `ALL RESUME HARNESS PASS`）。覆盖：
  - 归一化：合法正数/0 保留、负数忽略为 0+中文提示、超 24h 夹取+提示、图片强制 0。
  - 有效续播阈值：30s/300s 可续；<5s、<60s、播完、>90%、图片、时长未知均不可续；恰 90% 可续。
  - 时长夹取：近末尾夹到 `dur-1000`、未知时长保留、负数归 0。
  - 会话：Seek 成功落地 `resumedFromMs`；Seek 失败降级从头（未应用）；≤1.5s 视为已应用。
  - 再投：接着看带 `resumeMs`、从头播放传 0、不可续播传 0、零进度传 0。
  - 回退本地：seek 到远端进度；原在播恢复播放、原暂停保持暂停。
  - 静态接线断言：历史/桥接/服务/发送端/门户源码字段与方法齐备。
- 回归（exit 0）：3.5.141 `BackgroundNextHarness` 52 项、3.5.140 `ReconnectMiniBarHarness` 56 项、3.5.139 `NavSurvivalHarness` 41 项、3.5.138 `NextPrefetchLoopHarness` 58 项、3.5.137 `NextPrefetchHarness` 31 项。

## 4. 构建与产物（clean 离线）

- 命令：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35142.gradle --console=plain --no-daemon`
- 日志：`artifacts/3.5.142-main/clean-build.log`，`BUILD SUCCESSFUL`（39 actionable）。
- APK：`D:\work\virtual\build-35142\app\outputs\apk\debug\app-debug.apk`
  - 大小：**192,161,084 B**
  - SHA-256：`eab600e7b69d1214dacf3be21c962084952aaa33fe02392dc4e4dad61c2629d0`
  - MD5：`8797ef466e2725048629693d3da12ba0`
  - aapt 复核：versionCode **433** / versionName **3.5.142**，包名 `com.agentos.vmprobe`。
- 分卷：`artifacts/apk-parts-3.5.142/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷，16MiB/卷），本地重组 `recombine 192161084 True`（`artifacts/3.5.142-main/split.log`）。

## 5. 覆盖与未覆盖

- 覆盖：起始进度校验/夹取/忽略提示、有效续播判定、就绪等待与有限重试、失败降级从头、状态字段回显、历史接着看/从头播放、回退本地 seek 与 play/pause 同步、既有保活/预载/字幕/重连/后台续投回归、静态接线。
- 未覆盖（如实标注）：真机/AVD 安装运行；真实接收端断点续播与就绪时序；解析源/反爬页面真机续播；平板/浅色主题面板续播观感；音频按历史进度续播（可选，未实现）；随机预载后继口径差沿用 3.5.138 遗留。列入夜间清单。

## 6. 发版

- Gitee Release `v3.5.142`（id `1544550`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.142 ；13 附件（manifest `4452883` + parts `4452894/4452897/4452900/4452921/4452924/4452926/4452929/4452934/4452935/4452939/4452942/4452944`）匿名逐卷/整包重组校验 `total 192161084 full_sha_ok True all_ok True`（`artifacts/3.5.142-real/release-verify.log`）；旧 `v3.5.141` 的 13 个附件已清理（`artifacts/3.5.142-real/cleanup-35141.log`，left 0）。
- 接收端 Gitee Release `castreceiver-v1.0.14`（id `1544520`，commit `5752d69`，tag `castreceiver-v1.0.14`，attach `4452774` / `4452784`）：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.14 ；匿名无 cookie 下载 5,609,396 B / SHA-256 `0978af73…14ef8` 逐字节一致。
- 已回填 `dist/app-update.json`（3.5.142/433/apkUrl/notes）、README P258、roadmap 114、本 release 文档与 `tools/night-regression-3.5.142.md`。
- commit + annotated tag `v3.5.142` + push master 与 tag；harness/integration/build 产物 gitignored 不入库。
