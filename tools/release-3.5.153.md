# 3.5.153（vc 444）发布说明

> 构建：clean 离线 debug APK；配套接收端 **1.0.24（vc 25）**，独立仓 `smalleryuan/debian-app-cast-receiver`。
> 主包 SHA-256：`8b8e4022f840ae97003615e1531f8f9bc252899a9b464cb832a22ef7930b8fee`，大小 `192,245,353` 字节；分卷 13 附件（`apk-manifest.json` + `apk.part0..11`）。
> 接收端 1.0.24：`AgentOS-CastReceiver-1.0.24.apk`，`7,086,037` 字节，SHA-256 `872a816b0142833ede91ad9ee75bce85150c3b745fe39cd4276d270f5bac1963`。
> 说明：本轮 15:26 设备仍全部离线，按约定纯软件推进、主机 harness/单测与 clean 构建；真机项全部保留夜间清单，不虚报真机通过。

## 一、收口边界 A：LanCastBridge 未及时附着的 Next 预载恢复（主 App 3.5.153 / 444）

1. **待重放队列 `CastRestorePrefetchQueue`（纯 JVM）**：恢复重下完成后，如果直连会话的 Next 预载还没由 `LanCastBridge` 监听同步下发，就把当前会话键（接收端 UDN + 直连/代理模式 + 当前 URL + 播放列表下标 + 队列内容哈希）与 Next 预载请求（rel/title/url/kind）放进待执行队列，不依赖 bridge 立即附着。
2. **bridge 附着后自动重放**：`LanCastBridge.statusJson` 与 `ensureEndListener` 作为桥/面板附着入口，注册监听后调用 `CastService.replayPendingRestorePrefetch()`；监听器按当前活跃 `active` 下发 `SetNextAVTransportURI`。
3. **代次/会话校验与防误清空**：重放前校验请求 id、恢复代次 `gen`、会话键、设备 UDN 与有效期（120s），任一不匹配立即作废旧任务；无下一项/rel 已变化时不发 `clearNextAVTransportURI`，避免未附着期间误清空已有 Next；发送回调用 `prefetchGen` 守卫，旧回调不能覆盖新状态。
4. **取消路径**：恢复期间新投屏（`handleStart`）、显式 Stop/任何 `endSession`、恢复失败、队列再次编辑（`onQueueEdited`）都立即 `cancelAll` 并推进代次，旧待重放不能覆盖新投屏/编辑后的队列。
5. **可观测**：`Snapshot.restoringPrefetch/restorePrefetchMessage`、`LanCastBridge.statusJson` 的 `restoringPrefetch/restorePrefetchPending`、诊断「恢复预载：正在恢复预载（待 Bridge 附着后重放 …）」；迷你条/通知与 LanPortal 面板显示「正在恢复预载」。
6. **直连 active 重建**：`LanCastBridge.restoreDirectSession` 按快照重建当前 token/播放列表/Next 第二路 token/同目录字幕，但重建本身不视为 bridge 已附着，保留“延迟附着再重放”的完整链路。

## 二、收口边界 B：LanPortal 直连模式恢复（主 App 3.5.153 / 444）

1. **纯策略 `LanPortalRecoveryPolicy`**：文件存在且 `enabled=true`、非低电、LanPortal 已就绪且媒体令牌恢复成功 → 直连恢复；未启用 → 中文提示「内网服务台未启用，已切换媒体代理恢复」；低电保护 → 不拉起 LanPortal，中文提示「低电保护中未启动内网服务台，已切换媒体代理恢复」；令牌恢复失败 → 中文提示切换代理；未就绪先等待，2.5s 超时 → 中文提示「内网服务台未在超时内就绪，已切换媒体代理恢复」；共享文件不存在 → 失败并中文说明。
2. **自动拉起不重复/不泄漏**：复用 3.5.146 `LanPortalPolicy`/`LanPortalKeepAliveService` 语义与持久化端口配置，`CastService` 仅在 `enabled && !lowBattery && !ready && fileExists` 且本次恢复未请求过时单次调用 `LanPortalKeepAliveService.start(ctx)`；不改写启用状态，不重复起服务实例，端口由既有 `LanPortal.start` 端口池管理。
3. **直连重建**：就绪后调用 `LanCastBridge.restoreDirectSession` 复用旧 token/端口；URL 变化时 `restoreProxyUrlChanged=true`，由 3.5.152 重下状态机按新 URL 执行 `SetAVTransportURI → Next → Seek → 音量/静音 → Play/Pause`；直连重下使用更新后的 `currentInfo.url`，不再对失效旧 URL 空转。
4. **代理降级新 URL**：`CastMediaProxy` 新增本地 `file:` 回源（当前共享文件与同目录自动字幕、Range/206/416、`Accept-Ranges: bytes`、流关闭），降级时用新代理 URL 重建会话并保留进度/预载/字幕/音量；诊断/上次恢复消息追加中文降级原因。
5. **恢复后面板与 Stop**：恢复完成 `active/direct/PAGE_URL` 与 token 有效，LanPortal 面板可继续操作；显式 Stop 清理活跃会话与待重放预载，但**保留 LanPortal 持久化启用状态**、不停止 LanPortal 服务。
6. **验证**：新增 `RestoreBoundaryHarness` **62/62 PASS**（队列延迟附着/代次/会话/Stop/新投屏/编辑队列、策略矩阵、本地文件 Range、面板/迷你条/诊断及源码接线）；旧 harness 回归：`SenderRecoveryHarness` **117/117**、`SessionRecoveryHarness` **107/107**、`CastQueueHarness` **95/95**、`AudioResumeHarness` **75/0**、`CastVolumeHarness` **114/0**、`CastSeekHarness` **106/0**；LanPortal 导出 `recent.js`/`castui.js` Node 语法检查均 exit 0。

## 三、接收端 1.0.24 恢复交接健壮性（vc 25）

1. **新增 `RestoreHandoffPolicy`（纯 JVM）**：阶段 `IDLE/LOADING/HELD_PAUSED/FAILED` × 命令（新源/预载/Play/Pause/Seek/音量/Stop）→ `TAKE_NEW_SOURCE / APPLY_CONTROL / STAGE_NEXT / IGNORE`；新源任何阶段立即接管；预载不扰动恢复；控制命令在加载/暂停态应用并保留音量静音与用户音轨/字幕偏好；Stop 不触发交接。
2. **会话竞态处理**：快照恢复加载旧源重试期间，新 `SetAVTransportURI/SetNextAVTransportURI/Play/Pause/Seek/SetVolume` 到达时取消旧恢复加载/重试/PendingSeek/旧 OSD；旧异步 READY/error 按 generation 丢弃，不覆盖新状态、不弹错误；BOOT→PAUSED 恢复态收到 Play/新控制命令正常接管；重复恢复请求幂等；恢复失败后新投屏立即恢复正常。
3. **观测**：`CastBus` 交接记录进首页状态行/自检/诊断导出（`handoff=<action> detail=<中文>`），不含敏感头；接管新源时清空已取消旧恢复的持久化快照。
4. **验证**：`:domain:test --offline` **182 tests / 0 failures / 0 errors**（22 个结果 XML，新增 `CastSessionHandoffTest` 11 例，旧 171 例无回归）；clean 构建成功；aapt 复核 `com.agentos.castreceiver` 25 / 1.0.24，权限 10 项与 1.0.23 完全一致（无新增危险权限）、APK 内 `.so` 0。

## 四、构建与产物

- 主 App clean 离线构建：`gradlew.bat -I artifacts/_build35153.gradle clean :app:assembleDebug --offline --console=plain --no-daemon`，日志 `artifacts/3.5.153-main/clean-build.log`（BUILD SUCCESSFUL，exit 0）。
  - APK：`artifacts/3.5.153-main/AgentOS-3.5.153-debug.apk`，**192,245,353 B**，SHA-256 `8b8e4022f840ae97003615e1531f8f9bc252899a9b464cb832a22ef7930b8fee`，MD5 `2A6DDA427390E8152FF40EAC1B6BCC42`，aapt 复核 `com.agentos.vmprobe` versionCode **444** / versionName **3.5.153**。
  - 分卷：`artifacts/apk-parts-3.5.153/`（manifest + `apk.part0..11`，12 卷 / 16MiB），重组 `192,245,353 B` 且 SHA-256 与整包一致，见 `split.log`。
- 接收端 1.0.24：APK `artifacts/castreceiver-1.0.24/AgentOS-CastReceiver-1.0.24.apk`，**7,086,037 B**，SHA-256 `872a816b0142833ede91ad9ee75bce85150c3b745fe39cd4276d270f5bac1963`，MD5 `0d3f658e4ec33a7931cfbc8b2c61b8e9`；aapt 复核 `com.agentos.castreceiver` 25 / 1.0.24，权限与 1.0.23 一致无新增危险权限、无 `.so`；`:domain:test` **182 tests / 0 failures / 0 errors**（新增 11 例，旧 171 无回归）。
- 发布校验：主仓 https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.153 13 附件（manifest `4481688` + parts `4481689/4481692/4481706/4481717/4481719/4481722/4481731/4481735/4481739/4481743/4481750/4481756`）匿名逐卷 SHA-256 全一致，`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192245353 manifest_sha256=8b8e4022…b8fee`（`artifacts/3.5.153-main/release-verify.log`）；接收端 https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.24 附件 `4481893`（APK）/`4481897`（SHA256SUMS）匿名下载 APK SHA-256 `872a816b…ac1963` 一致（`artifacts/castreceiver-1.0.24/release-verify.log`）；旧 `v3.5.152` 13 附件已清理 `left 0`（`artifacts/3.5.153-main/cleanup-35152.log`）。

## 五、未完成真机项（保留夜间清单，不谎报）

本轮设备仍全部离线，未执行任何 adb 安装、播放或协议回归。边界 A（桥延迟附着预载重放/未附着不误清空 Next/恢复中编辑队列与 Stop/「正在恢复预载」）、边界 B（直连进程重建自动拉起 LanPortal、低电保护中文降级代理、令牌失败/超时改代理新 URL、恢复后 LanPortal 面板继续操作、无端口泄漏/重复实例、Stop 保留启用状态）、接收端恢复交接竞态（新源/控制命令接管、旧回调不覆盖且不弹错误、BOOT 暂停态 Play 接管、重复恢复幂等）全部保留在 `tools/night-regression-3.5.153.md` 与既往遗留项。
