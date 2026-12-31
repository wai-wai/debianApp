# 3.5.152（vc 443）发布说明

> 构建：clean 离线 debug APK；配套接收端 **1.0.23（vc 24）**，独立仓 `smalleryuan/debian-app-cast-receiver`。
> 主包 SHA-256：`bae9c09b6322657740d7eeac78381d503a73990f834372ce75f8aa6737137bed`，大小 `192,228,969` 字节；分卷 13 附件（`apk-manifest.json` + `apk.part0..11`）。
> 接收端 1.0.23：`AgentOS-CastReceiver-1.0.23.apk`，`7,082,046` 字节，SHA-256 `88433dab91f5dd4b647e64210695ef080e3ffd67a2b78d9a952c7e689a028e97`。
> 说明：本轮 14:45 设备仍全部离线，按约定纯软件推进、主机 harness/单测与 clean 构建；真机项全部保留夜间清单，不虚报真机通过。

## 一、发送端 CastService 进程被杀后的会话恢复（主 App 3.5.152 / vc 443）

1. **持久化 `CastActiveSessionStore`（纯 JVM，私有目录 `getFilesDir()/cast_active_session.json`）**：保存活跃投屏的接收端 UDN/名称/控制地址、源类型（视频/音频/图片，LanPortal 相对路径或 maccms/远程 URL + 必要 Referer/UA/Cookie）、标题、字幕轨道、播放队列/当前下标/模式/下一项、当前进度/时长/播放状态、远端音量/静音、历史关联；临时文件 + fsync + 原子替换落盘；24h TTL，`redactedSummary()` 不含 Cookie/Referer/UA/token 等敏感请求头，不写日志。
2. **节流与清理**：播放中进度每 5 秒落盘，状态/队列/历史/音量变化 300ms 最小间隔；显式 Stop、自然结束（空队列/播完）、新投屏覆盖（`new_cast`）立即清空并 reset 节流；超窗/损坏快照自动丢弃并写中文诊断。
3. **`CastService` START_STICKY / 空 intent / 进程重建自动恢复**：
   - 仅读取 ≤24h 新鲜快照；过期、损坏、缺字段或非法状态丢弃并中文提示，不崩溃。
   - 重建 `CastMediaProxy` 会话：优先复用原端口 `proxy.start(snap.proxyPort)`（占用则回退端口池）、复用合法 sessionId/token（冲突/非法则重新生成），保留 Cookie/Referer/UA；若新 URL 与原 URL 不同（端口或手机 LAN IP 变化）记录 `restoreProxyUrlChanged`。
   - 接收端重连：同 UDN 经缓存地址/SSDP `discoverDeviceByUdn` 发现（支持换 IP）并探测；沿用 3.5.151 `CastSessionRecoveryPolicy.forRestore` 判定：接收端同 URI/位置接近且代理 URL 未变则只同步进度/音量/状态、不重复起播；`NO_MEDIA_PRESENT`/空 URI/会话不一致/位置明显丢失/代理 URL 变化则按 `SetAVTransportURI → SetNextAVTransportURI 预载 → Seek → SetVolume → SetMute → Play/Pause` 重新下发并回补原播放状态；恢复后重订 GENA、启动轮询、刷新音量、写恢复诊断与历史进度。
   - 恢复期间通知与迷你条中文显示「正在恢复上次投屏…」，不显示旧进度；失败按 1s/2s/4s/6s 退避重试，30s 窗口超时以 `interrupted` 中文提示收尾并保留历史「接着看」；显式 Stop 或已自然结束不恢复；避免重复会话/重复 token/端口泄漏。
4. **可观测**：`CastService` 快照/诊断与 `LanCastBridge.statusJson` 暴露 `restoring/restoreResult/restoreMessage/restoreSource/restoreElapsedMs`；诊断末尾回显「上次恢复：…」；LanPortal 投屏面板恢复中显示「正在恢复上次投屏…」并附上次恢复结果；投屏面板/迷你条/通知同步恢复状态。
5. **主机 harness**：`SenderRecoveryHarness` **117/117 PASS**（快照全字段往返/敏感头不入摘要/24h TTL/损坏与版本降级/节流/端口与 token 复用/新端口强制重下/接收端匹配与不匹配/换 IP/重下顺序与 Seek·音量·静音·预载/失败退避超窗/显式停止不恢复/通知·迷你条·面板·诊断接线/版本 443）。回归：`SessionRecoveryHarness` **107/107 PASS**、`CastQueueHarness` **95/95**、`AudioResumeHarness` **75/0**、`CastVolumeHarness` **114/0**、`CastSeekHarness` **106/0**。LanPortal 导出 `recent.js`/`castui.js` `node --check` 均 exit 0。

## 二、接收端 1.0.23 恢复策略细化（vc 24）

1. **区分恢复来源**：恢复从 `onCreate` 延迟到 `onStartCommand`，先按启动 Intent action/extra 判来源；null/空 Intent（START_STICKY /系统回收重建）按 `PROCESS_REBUILD`；`BootReceiver` 改走 `ReceiverService.start(..., fromBoot=true)` 标记 `BOOT`（复用既有接收器，未新增权限）；每进程只恢复一次，重入不重复。
2. **`SnapshotPolicy.restoreMode(source, state, fresh)`**：进程重建 + 新鲜 + PLAYING/TRANSITIONING → `AUTO` 自动续播；开机自启即使 PLAYING → `PAUSED`（准备源/落点/PendingSeek/Next 预载/历史/音量静音但保持暂停，不自动外放，OSD/通知中文「已恢复上次播放，按播放键继续」）；PAUSED 双源保持暂停；STOPPED/NO_MEDIA/过期/损坏/缺源 → `NONE` 丢弃清理。
3. **可观测/诊断**：`CastBus` 记录最近一次恢复（模式/状态/快照年龄/大小/耗时/中文原因）；首页状态行与自检显示「上次恢复：自动续播 / 已暂停待继续 / 无 / 失败：原因」；诊断导出含 `restore/mode/ageMs/sizeBytes/elapsedMs/reason`，不含敏感头。
4. **回归与兼容**：保留 1.0.22 队列/历史≤10/音量静音/Seek/PendingSeek/字幕音轨偏好与旧协议行为；`:domain:test --offline` **171 tests / 0 failures / 0 errors**（新增 `SnapshotPolicyTest` 9 例，旧 162 无回归）；权限与 1.0.22 完全一致（10 项，无新增危险权限），无 `.so`/`native-code`。

## 三、主机验证与产物

- 主 App clean 离线构建：`gradlew.bat -I artifacts/_build35152.gradle clean :app:assembleDebug --offline --console=plain --no-daemon`，日志 `artifacts/3.5.152-main/clean-build.log`（BUILD SUCCESSFUL，exit 0）。
  - APK：`artifacts/3.5.152-main/AgentOS-3.5.152-debug.apk`，**192,228,969 B**，SHA-256 `bae9c09b6322657740d7eeac78381d503a73990f834372ce75f8aa6737137bed`，MD5 `57FD46F5F707B7C125D33488E341FF1C`，aapt 复核 `com.agentos.vmprobe` versionCode **443** / versionName **3.5.152**。
  - 分卷：`artifacts/apk-parts-3.5.152/`（manifest + `apk.part0..11`，12 卷 / 16MiB），重组 `192,228,969 B` 且 SHA-256 与整包一致，见 `split.log`。
- 接收端 1.0.23：APK `artifacts/castreceiver-1.0.23/AgentOS-CastReceiver-1.0.23.apk`，**7,082,046 B**，SHA-256 `88433dab91f5dd4b647e64210695ef080e3ffd67a2b78d9a952c7e689a028e97`，MD5 `e3535610a179ac46b8cfca2bca893a6c`；aapt 复核 `com.agentos.castreceiver` 24 / 1.0.23，权限与 1.0.22 一致无新增危险权限、无 `.so`；`:domain:test` **171 tests / 0 failures / 0 errors**（新增 9 例，旧 162 无回归）。
- 发布校验：主仓 https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.152 13 附件匿名逐卷下载校验；接收端 https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.23 附件匿名校验；旧 `v3.5.151` 13 附件已清理 `left 0`；具体附件 ID 与校验结果见 `artifacts/3.5.152-main/release-verify.log` 与 `artifacts/castreceiver-1.0.23/release-verify.log`。

## 四、未完成真机项（保留夜间清单，不谎报）

本轮设备仍全部离线，未执行任何 adb 安装、播放或协议回归。发送端进程被杀/系统回收后自动恢复（端口/token 复用与新端口重下、同 UDN 换 IP、接收端会话匹配只同步/不匹配重下、恢复中通知与迷你条中文、失败超窗 interrupted 与历史「接着看」、显式停止不恢复）；接收端杀进程自动续播与 `BOOT_COMPLETED` 开机恢复暂停不自动外放、首页/自检/诊断恢复字段等全部保留在 `tools/night-regression-3.5.152.md` 与既往遗留项。
