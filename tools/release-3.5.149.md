# 3.5.149（vc 440）发布说明

> 构建：clean 离线 debug APK；配套接收端 **1.0.20（vc 21）**，独立仓 `smalleryuan/debian-app-cast-receiver`。
> 主包 SHA-256：`96016b1dcc7ca936490ba66b69a9258720b4efecacba4cb2705566170dfd141f`，大小 `192,196,205` 字节；分卷 13 附件（`apk-manifest.json` + `apk.part0..11`）。
> 说明：本轮 `adb devices` 仍全部离线，按约定只做纯软件推进、主机 harness/单测与 clean 构建；真机项全部保留夜间清单，不虚报真机通过。

## 一、发送端远程进度/快进快退闭环（3.5.149 / 440）

1. **`DlnaSender` AVTransport 进度核对/补强**：核对 `Seek(Unit=REL_TIME)`（`InstanceID=0`、`Target=H:MM:SS`）；新增 `getMediaInfo()`（`AVTransport:1 GetMediaInfo`），`status()` 的 `GetPositionInfo` 缺省时长时回退 `GetMediaInfo` 的 `CurrentMediaDuration`，位置解析改用 `CastSeekPolicy` 统一解析 `RelTime/AbsTime/TrackPosition`。
2. **新增纯 JVM `CastSeekPolicy`**：
   - `clampTarget(target, duration)` 目标夹取 0~duration（未知时长仅防负）；`stepTarget` ±10s/±30s 步进与 0/duration 边界夹取；`formatHms` 毫秒→`H:MM:SS`、`formatShort`→`MM:SS`/`H:MM:SS`；`parseTimeMs` 支持 `HH:MM:SS(.f)`/`MM:SS(.f)`/纯秒，负数/非法返回 `INVALID`。
   - `parsePositionMs/parsePositionDurationMs/parseMediaDurationMs` 支持命名空间前缀与缺失回退；`canSeek` 图片/未知时长/非活动禁用；`shouldHoldPositionForDrag` 拖动中抑制轮询回写。
   - pending 状态机：`isLandingConfirmed`（±3000ms 落点容差）、`shouldSuppressPoll`（旧轮询/Pending 期间旧位置不覆盖，落点不抑制，超时释放）、`isPendingExpired`（6000ms）、`displayedPosition`（成功显示目标/失败回滚旧位置）。
   - 错误分类 `classifyError`：图片中文提示、旧接收端（401/500/501/701/Invalid Action 等）中文「旧版接收端…升级 1.0.20+」、离线/超时中文「接收端离线或无法连接…重试」、其他保留原因；`statusText` 生成拖动中/等待确认/未知时长/错误中文状态。
3. **`CastService` Seek 闭环**：
   - 新投屏/停止/结束/切换设备调用 `resetSeekState()` 清理 pending、目标、错误、请求代数与旧位置。
   - `seekTo` 与 LanPortal 控制共用 `beginSeekState(target)`：发送前标记 pending、乐观显示目标、捕获旧位置与请求代数；旧响应按请求代数丢弃。
   - 发送成功保持 pending 并中文状态「已跳转到 mm:ss，等待接收端确认…」；发送失败 `failSeekState` 回滚旧位置，中文提示「…已回到原位置」，**不调用 `fail`、不写 `lastError`、不打断播放**。
   - 轮询在发起前捕获 `pollStartedAt`，`onPollResult`/`onTransportEvent` 走统一 `applyRemotePosition`：pending 期间旧轮询/旧位置抑制回写，落点容差内确认并清除 pending，超时释放 pending 按实际位置显示并提示「未确认到达目标进度…」。
   - 快照新增 `seekPending/seekPendingTargetMs/seekError`，`canSeek` 需非图片且时长已知；`LanCastBridge.statusJson` 输出对应字段。
4. **LanPortal 投屏控制面板与 `/api/cast/seek`**：
   - 新增 `GET/POST /api/cast/seek`：支持 `targetMs`（或 `posMs`）与 `offsetMs`（±毫秒）；缺失/非整数 400 中文；未投屏/重连中/图片/未知时长 409 中文；离线/旧接收端 502 中文；成功夹取 0~duration 并返回 `mode/targetMs/durationMs/message/status`。
   - 进度条拖动/松手改走 `/api/cast/seek targetMs`（保留防抖/串行），拖动期间抑制轮询回写；新增 `−30秒 / −10秒 / +10秒 / +30秒` 快退快进按钮，按 `offsetMs` 调用；显示当前/总时长、缓冲/未知时长禁用态、拖动中/等待确认/错误中文状态；图片投屏隐藏进度行。
   - 原有 `/api/cast/control` 的 `seek` 保持兼容，图片中文拒绝。
5. **`CastMiniBar` 紧凑进度**：原有暂停/音量−/静音/音量+/下一集/打开/停止按钮行保持不变，新增第二行紧凑进度（当前/总时长 + `−10s`/`+10s`），图片或未知时长隐藏/禁用；pending/错误中文状态复用；`MainActivity` 回调按 `CastSeekPolicy.stepTarget` 步进并调用 `CastService.seekTo`，保持浅/深色主题与手机/平板布局。
6. **主机 harness**：新增 `artifacts/3.5.149-integration/hostmatch/CastSeekHarness.java`，**106/106 PASS**（`cast-seek.log`）：夹取/步进边界、HH:MM:SS 与多格式解析、XML 位置/时长解析、拖动/落点容差/pending 旧轮询抑制与超时、失败回滚、图片/旧接收端/离线中文分类、状态机、`DlnaSender Seek` SOAP，以及 `DlnaSender/CastService/LanCastBridge/LanPortal/CastMiniBar/MainActivity/build.gradle.kts` 接线断言。LanPortal 导出的 `recent.js`/`castui.js` `node --check` 均 exit 0。

## 二、接收端 1.0.20（vc 21）标准 Seek / 进度回显完善

- **AVTransport Seek 标准解析**：支持 `REL_TIME` / `ABS_TIME`（及 `_MS`/`MS` 后缀），目标时间支持 `HH:MM:SS(.f)`、`MM:SS(.f)`、纯秒，按当前项时长 0~duration 夹取；缺参 402、不支持 Unit 710、非法目标 711、图片/直播/非活跃 701；SCPD、`SoapRouter` 路由与 UNSUPPORTED 列表一致，不崩溃。
- **缓冲/TRANSITIONING 待处理 Seek**：缓冲/加载中 Seek 保存目标，READY 后应用一次；未落点（重载/重试）保留目标并在下次 READY 重放，`onPlayerError` 不清空；新源、Stop、队列推进清空；沿用 1.0.18 音频续播/重试保留语义。
- **进度/时长回显**：`GetPositionInfo` 在待处理/在飞 Seek 未落点期间回显目标位置，落点后跟随播放器；`GetMediaInfo` 时长取当前项、不串已预载下一项；`GetCurrentTransportActions` 仅在可 Seek 的视频/音频进行中包含 `Seek`，图片/直播不广告。
- **图片等不可 Seek 场景**：图片项直接忽略 Seek，动作不含 `Seek`，SOAP 返回规范错误码且不崩溃；直播流同样不 Seek。
- **Seek 来源诊断 / OSD**：新增 `SeekSource`（REMOTE 远端 SOAP vs LOCAL 本机 UI/按键），诊断条目记录远端 Seek 来源、目标、结果（已应用/落点保留重试）与耗时；播放页 OSD 保留既有中文提示；沿用有界异步轮转文件 sink，保留音量/静音来源与既有诊断。
- **单测**：新增 `UpnpDialectSeekTest` 6 例、`CastSessionSeekEchoTest` 5 例，扩充 `SoapRouterTest` 8 例；`:domain:test --offline` 报告见 `artifacts/castreceiver-1.0.20/domain-test.log`，既有 124 例无回归；`:app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` versionCode **21** / versionName **1.0.20**，权限与 1.0.19 一致（无新增危险权限）。

## 三、主机验证与产物

- 主 App clean 离线构建：`gradlew.bat --init-script artifacts/_build35149.gradle clean :app:assembleDebug --offline --console=plain --no-daemon`，日志 `artifacts/3.5.149-main/clean-build.log`（BUILD SUCCESSFUL，exit 0）。
  - APK：`artifacts/3.5.149-main/AgentOS-3.5.149-debug.apk`，**192,196,205 B**，SHA-256 `96016b1dcc7ca936490ba66b69a9258720b4efecacba4cb2705566170dfd141f`，MD5 `DB4C3F51FB7A935115D1FAF3019E7953`，aapt 复核 `com.agentos.vmprobe` versionCode **440** / versionName **3.5.149**。
  - 分卷：`artifacts/apk-parts-3.5.149/`（manifest + `apk.part0..11`，12 卷 / 16MiB），重组 `192,196,205 B` 且 SHA-256 与整包一致，见 `split.log`。
- 接收端 1.0.20：APK `artifacts/castreceiver-1.0.20/AgentOS-CastReceiver-1.0.20.apk`，**7,191,133 B**，SHA-256 `ccdfada6b802be6c8fb30207f025f9219d3aa2ccf37867ce3e59c36354e9c252`，MD5 `b46cc607d6fbc128a8adec792a74c93c`；aapt 复核 `com.agentos.castreceiver` 21 / 1.0.20；`:domain:test` 143 tests / 0 failures / 0 errors（新增 19 例，旧 124 例无回归）。
- 发布校验：主仓 https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.149 13 附件（manifest `4476700` + parts `4476703/4476704/4476707/4476708/4476709/4476711/4476712/4476717/4476720/4476722/4476724/4476727`）匿名逐卷下载 SHA-256 全一致，`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192196205 manifest_sha256=96016b1d…dfd141f`；旧 `v3.5.148` 13 附件已清理 `left 0`；接收端 https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.20 附件 `4476793`（APK）/`4476794`（SHA256SUMS.txt）匿名下载 APK SHA-256 `ccdfada6…9c252` 一致。

## 四、未完成真机项（保留夜间清单，不谎报）

本轮设备仍全部离线，未执行任何 adb 安装、播放或协议回归。主 App 远程进度/快进快退真机项（LanPortal 进度条拖动/四个快退快进按钮/当前与总时长/缓冲与未知时长禁用/图片隐藏、`/api/cast/seek` target/offset/夹取/非法/离线/旧接收端中文、CastMiniBar 紧凑进度与 ±10s、Seek 后轮询落点确认/旧轮询不覆盖/失败回滚不中断播放/停止与新投屏清理）、接收端 1.0.20 标准 Seek/缓冲待处理/重试保留/GetPositionInfo 目标回显/GetMediaInfo 时长/不可 Seek 错误/诊断来源耗时与 OSD，以及 3.5.148 与更早遗留项全部保留在 `tools/night-regression-3.5.149.md`。
