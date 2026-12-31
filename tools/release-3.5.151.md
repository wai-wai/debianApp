# 3.5.151（vc 442）发布说明

> 构建：clean 离线 debug APK；配套接收端 **1.0.22（vc 23）**，独立仓 `smalleryuan/debian-app-cast-receiver`。
> 主包 SHA-256：`94802e6f9939465338f3c6b7ef2532374f3d61f507684c3f107e9cc3bbad8c73`，大小 `192,212,585` 字节；分卷 13 附件（`apk-manifest.json` + `apk.part0..11`）。
> 说明：本轮 14:00 `adb devices` 仍全部离线，按约定只做纯软件推进、主机 harness/单测与 clean 构建；真机项全部保留夜间清单，不虚报真机通过。

## 一、接收端进程重启会话恢复（接收端 1.0.22 / vc 23）

1. **持久化 `CastSessionSnapshot`（domain 纯层）**：新增 `CastSessionSnapshot` + `SnapshotPolicy` + `SnapshotCodec`。快照保存当前 URI/元数据/标题/发送方、音视频/图片类型、当前进度、播放状态、音量/静音、已预载 Next 项（NextURI/NextMeta）、有界历史栈（≤10）与落盘时间戳；字幕/音轨偏好沿用既有 `TrackPreference` 持久化，快照层不重复保存。扁平字符串 map 编解码，损坏/版本不符/缺源/状态非法时解码返回 `null`，不抛异常、不崩溃。
2. **异步有界 / 原子落盘（app 层 `SessionSnapshotStore`）**：单线程守护执行器 + `SharedPreferences.apply()` 异步原子提交；播放中每 5 秒刷新进度，状态/队列/历史/音量/静音变化经 300ms 节流合并写盘；主线程不做 IO、不 fsync。
3. **清空/覆盖时机**：显式 Stop、空队列自然结束、致命错误进入 STOPPED 时清空快照；新 `SetAVTransportURI` 进入 `NO_MEDIA_PRESENT` 时先清旧快照，随后按新源覆盖；正常暂停/播放/切歌经节流落盘。
4. **进程被杀 / `START_STICKY` 重建恢复**：`ReceiverService` 重建且非 Stop 时读取快照，仅恢复 ≤24h 的新鲜快照；过期丢弃并写中文诊断。恢复时重建当前源、READY 后经既有 `PendingSeek` 落点恢复进度（不从 0 开始）、还原 Next 预载与历史栈、还原音量/静音并施加到新播放器；原为 `PLAYING` 自动继续，原为 `PAUSED_PLAYBACK` 保持暂停；异常源/损坏快照停在可重试状态并给中文 OSD/诊断，不崩溃、不影响重新投屏。恢复日志记录源、目标进度、状态、预载/历史长度、结果与耗时。
5. **单测**：新增 `CastSessionSnapshotTest` 10 例（编解码字段完整往返、24h 新鲜/过期/零时间戳、空闲/Stop 无快照、PLAYING 续播与 PendingSeek 落点、PAUSED 保持暂停、非法源丢弃、STOPPED/NO_MEDIA 丢弃、损坏/版本不符降级、历史≤10 保留最新、新源覆盖）；`:domain:test --offline` **162 tests / 0 failures / 0 errors**（基线 152，旧例无回归）。

## 二、发送端断线重连“接收端会话丢失”兜底（主 App 3.5.151 / vc 442）

1. **纯 JVM `CastSessionRecoveryPolicy`**：新增 `app/src/main/java/com/agentos/vmprobe/CastSessionRecoveryPolicy.java`（无 Android 依赖），统一判定与恢复策略：
   - 会话身份：识别 `/c/<sessionId>/<token>` 与 `/castmedia/<token>` 路径；同 UDN 接收端换 IP/端口后路径身份一致仍识别为同一代理会话。
   - `classify`：`NO_MEDIA_PRESENT/NO_MEDIA` → `reload_no_media`；期望代理 URL 存在但 CurrentURI 为空 → `reload_uri_empty`；CurrentURI 与代理会话不一致 → `reload_uri_mismatch`；进度明显回退 → `reload_position_lost`；同 URI 且位置接近/未明显丢失 → `intact`。
   - 位置判定：缓存进度 ≥10s 才判“明显丢失”，容忍阈值 `max(8s, min(30s, cached/5))`，接近片尾不误判；接收端位置无效不误判；仅同步场景采用接收端上报位置 `syncPosition`。
   - 同步动作：`needSendPlay/needSendPause/needSeekForSync` 只在接收端状态/位置偏离目标时补发必要命令；`reloadSteps()` 固定顺序 `SetAVTransportURI → SetNextAVTransportURI → Seek → SetVolume → SetMute → PlayOrPause`。
   - 中文原因：`chineseReason()` 对四种丢失与 intact 均给出可读中文提示。
2. **`DlnaSender` 探测与重下能力**：
   - `TransportStatus` 新增 `mediaUri/mediaOk`；新增 `probeSession(Device)` 显式调用 `GetTransportInfo + GetPositionInfo + GetMediaInfo`（`currentUri` 优先 TrackURI，否则 mediaUri）；`seekWithRetry` 改为包内可见供重下链路复用。
   - 新增 `setCurrentAVTransportURI(Device, MediaInfo)`：使用完整 DIDL/字幕元数据重新下发当前代理 URL。
3. **`CastService` 重连恢复改造**：
   - 重连探测成功先 `classify` 判定；**会话丢失**时保留代理会话/预载/字幕/进度，按顺序重新下发 `SetAVTransportURI`（当前代理 URL/元数据）→ 监听器 `onCastSessionReloaded` 同步重新预载 `SetNextAVTransportURI`（无下一项则清空旧预载）→ 缓存进度 `seekWithRetry` → `SetVolume/SetMute`（仅音量已知且支持）→ 按断线前状态回补 `PLAYING/PAUSED_PLAYBACK`（暂停目标失败时先 Play 再尝试 Pause），随后重订 GENA 事件、启动轮询、刷新音量；重下成功写 `lastRecoveryInfo` 并在诊断“会话恢复”行回显，同时中文提示。
   - **会话仍在**（同 URI 且位置接近）：只同步位置与状态，不重下当前项、不重复起播；需要补发时才发 `Seek/Play/Pause`；保留既有 `onCastReconnected()` 预载重发路径。
   - **失败处理**：网络不可达（probe `ok=false`）走原有退避，不误判会话丢失；重下关键步骤失败/不可达继续原退避窗口，超窗后以 `interrupted` 收尾并中文提示（重下失败为「接收端会话丢失且重新下发失败，投屏已中断」，普通断网为「投屏连接中断，已停止」）。
   - 重连期间轮询探活成功也走 `attemptReconnect` 的 session probe，不再跳过会话丢失判定。
4. **`LanCastBridge.onCastSessionReloaded`**：新增监听器，`prefetchGen++` 作废旧预载任务后同步重下 `SetNextAVTransportURI`；无下一项或旧接收端不支持时静默降级，不抛错阻断主恢复链路。
5. **主机 harness**：新增 `artifacts/3.5.151-integration/hostmatch/SessionRecoveryHarness.java`，**107/107 PASS**（`session-recovery.log`）：覆盖判定（空/不一致/换 IP/正常位置/位置丢失/短进度/片尾/无效位置）、同步计划与防重复起播、重下顺序与 Seek/音量/静音/预载恢复、失败中断退避与超窗中文 interrupted、普通网络失败不误判，以及 `CastService/DlnaSender/LanCastBridge/版本` 源码接线断言。LanPortal 导出的 `recent.js`/`castui.js` `node --check` 均 exit 0（`artifacts/3.5.151-integration/hostmatch/`）。

## 三、主机验证与产物

- 主 App clean 离线构建：`gradlew.bat --init-script artifacts/_build35151.gradle clean :app:assembleDebug --offline --console=plain --no-daemon`，日志 `artifacts/3.5.151-main/clean-build.log`（BUILD SUCCESSFUL，exit 0）。
  - APK：`artifacts/3.5.151-main/AgentOS-3.5.151-debug.apk`，**192,212,585 B**，SHA-256 `94802e6f9939465338f3c6b7ef2532374f3d61f507684c3f107e9cc3bbad8c73`，MD5 `E7CE673DD9C881EFBB7C77D7806E9B7B`，aapt 复核 `com.agentos.vmprobe` versionCode **442** / versionName **3.5.151**。
  - 分卷：`artifacts/apk-parts-3.5.151/`（manifest + `apk.part0..11`，12 卷 / 16MiB），重组 `192,212,585 B` 且 SHA-256 与整包一致，见 `split.log`。
- 接收端 1.0.22：APK `artifacts/castreceiver-1.0.22/AgentOS-CastReceiver-1.0.22.apk`，**7,078,061 B**，SHA-256 `17bb12bc88eab63b9c2b3605469966b0b2a97ff73e701374f1d6c2327354b5c5`，MD5 `dcd2464721242b7290a679346e9669ff`；aapt 复核 `com.agentos.castreceiver` 23 / 1.0.22，权限与 1.0.21 一致无新增危险权限、无 `.so`；`:domain:test` **162 tests / 0 failures / 0 errors**（新增 10 例，旧 152 例无回归）。
- 发布校验：主仓 https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.151 13 附件匿名逐卷下载校验；接收端 https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.22 附件匿名校验；旧 `v3.5.150` 13 附件已清理 `left 0`；具体附件 ID 与校验结果见 `artifacts/3.5.151-main/release-verify.log` 与 `artifacts/castreceiver-1.0.22/release-verify.log`。

## 四、未完成真机项（保留夜间清单，不谎报）

本轮设备仍全部离线，未执行任何 adb 安装、播放或协议回归。接收端进程被杀/系统回收后自动续播、暂停态保持、进度落点、Next 预载/历史/音量静音还原、过期与损坏快照丢弃中文提示；发送端断开重连后接收端重启会话丢失重新下发当前项/预载/Seek/音量/恢复状态、发送端自行恢复同 URI 只同步不重复起播、重下失败退避与超窗中文 interrupted、普通断网不误判等全部保留在 `tools/night-regression-3.5.151.md` 与既往遗留项。
