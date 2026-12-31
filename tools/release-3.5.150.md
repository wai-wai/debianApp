# 3.5.150（vc 441）发布说明

> 构建：clean 离线 debug APK；配套接收端 **1.0.21（vc 22）**，独立仓 `smalleryuan/debian-app-cast-receiver`。
> 主包 SHA-256：`1c4dd304efde391adcba1b9725a51b38561859db060be3262296eb7ade69fab8`，大小 `192,212,585` 字节；分卷 13 附件（`apk-manifest.json` + `apk.part0..11`）。
> 说明：本轮 `adb devices` 仍全部离线，按约定只做纯软件推进、主机 harness/单测与 clean 构建；真机项全部保留夜间清单，不虚报真机通过。

## 一、投屏播放队列可视化管理与预载同步（3.5.150 / 441）

1. **纯 JVM `CastQueuePolicy` 队列状态机**：新增 `app/src/main/java/com/agentos/vmprobe/CastQueuePolicy.java`（无 Android 依赖），统一实现：
   - `moveUp/moveDown` 重排并跟随当前项下标；`remove` 移除任意项（当前项前移时下标自动修正；移除当前项自动切到后继，末尾当前项回退前一项；队列移空 `needsStop=true` 并给出中文停止提示）；`playNow` 立即切项；`playNext` 将目标项移动到当前项之后并设置一次性 `manualNextRel` 覆盖（`one` 单曲循环下手动下一项立即生效，推进消费后恢复单曲循环）；`setMode` 切换 `seq/list/one/shuffle` 并清除手动覆盖。
   - 下一项语义明确：`seq` 顺序到末尾停止；`list` 列表循环回绕；`one` 当前项循环；`shuffle` 确定性轮转（n>1 下一项轮转，单项循环当前项）；非法下标、空队列、边界上移/下移、当前项设为下一项、单项设下一项、无操作切换模式均返回中文错误且不修改原状态。
   - 返回 `nextChanged/needsRestart/needsStop/index/state`，并提供 `queueRels()` 用于历史快照写回；重排/移除保留已完成项与队列项时长。
2. **`CastService` 队列历史同步**：新增 `onQueueEdited/notifyQueueEdited`，编辑后更新当前会话历史的 `histPlayMode/histPlaylistIndex/histQueue` 并异步写回同一条历史记录（旧历史条目与已完成项保留）；停止/新投屏/结束仍复用既有清理逻辑。
3. **`LanCastBridge` 队列编辑与预载同步**：
   - `statusJson` 新增 `queueRevision/queueMode/queue` 数组：每项含 `index/rel/title/mime/kind/durationMs/current/next/prefetched`，当前项时长随轮询回填，队列快照不暴露 token/URL。
   - 新增 `editQueue(ctx, action, index, revision, mode)` 与 `QueueEditResult`：支持 `move_up/move_down/remove/play_next/play/play_now/mode`；队列版本号 `revision` 不一致返回 409 中文「队列已被其他操作更新…」；当前无队列返回 409 中文；非法 action/下标/空操作均有中文提示。
   - 任何改变下一项的编辑都会重写会话队列快照、作废旧预载 token（`nextMedia=null`、清空 next 字段与字幕 URL）、重新登记下一项代理 token（`randomHex(16)` 新 token，不重复登记当前 token）、并 **best-effort** 下发 `SetNextAVTransportURI` 覆盖旧预载；没有下一项或队列移空时调用 `clearNextAVTransportURI` 清空旧预载。
   - 预载下发改为单线程串行 `PREFETCH_EXEC` + `prefetchGen` 代数校验，旧任务过期直接跳过，避免旧 `SetNext` 晚于新覆盖到达接收端；旧接收端 `isFault` 时静默降级置 `nextSupported=false`，不打断播放/手动切项/本地队列推进。
   - 立即播放/移除当前项返回 `needsRestart`、`startRel/startIndex/playlist/mode`；队列移空返回 `needsStop`。
4. **LanPortal 投屏队列面板与 `/api/cast/queue`**：
   - 新增 `GET/POST /api/cast/queue`：GET 返回当前状态（含队列）；POST 支持 `action/index/revision/mode`，非法参数 400 中文，队列版本冲突/非法下标/空操作 409 中文；重启类返回计划，队列空返回 `needsStop`。
   - 投屏控制面板新增播放队列区：显示完整队列（序号、标题、时长/类型、当前项高亮、下一项、已预载），模式下拉（顺序/列表循环/单曲循环/随机），每项提供「立即播放」「下一项」「上移」「下移」「移除」按钮；编辑中禁用按钮防并发，出错中文提示且不破坏当前播放。
   - 「立即播放」与「移除当前项」由页面调用既有 `/api/cast/stop` + `/api/cast/start` 流程切换到后继项（复用新会话/代理 token/字幕/续播/音量/进度清理逻辑）；队列移空自动停止并中文提示；队列面板支持浅/深色主题与手机/平板换行布局。
5. **主机 harness**：新增 `artifacts/3.5.150-integration/hostmatch/CastQueueHarness.java`，**95/95 PASS**（`cast-queue.log`）：覆盖重排/移除/当前项删除后继回退/空队列停止/模式/one 手动下一项消费/历史快照与已完成项保留/非法中文提示，以及 `CastQueuePolicy`、`LanCastBridge`、`LanPortal`、`CastService`、`MainActivity`、版本号接线断言。LanPortal 导出的 `recent.js`/`castui.js` `node --check` 均 exit 0。

## 二、接收端 1.0.21（vc 22）队列覆盖 / 清空 / 历史 Previous·Next

- **`SetNextAVTransportURI` 语义**：多次预载以最新项覆盖旧待播；空串/空白 `NextURI` 走新增 `clearNextUri()` 清空待播项并返回 200；非 http/https 非法 URI 返回规范 402 且保留已有待播项不被破坏；`GetMediaInfo`/`GetAgentOSNextStatus` 从实际待播队列读取 URI/标题/元数据，回显一致。
- **统一有界历史栈（≤10）**：视频与音频统一维护历史栈；标准 AVTransport `Next` 优先消费已预载项，无待播返回规范 701；`Previous` 按历史回退、清理旧预载并重新加载历史项，进度重置，字幕/音轨偏好沿用既有 `TrackPreference/SubtitleSpec` 语义。
- **清理与保留**：新 `SetAVTransportURI`/`Stop` 按既有约定清理队列与历史；待处理 Seek、音量/静音、OSD、异步有界诊断行为不变；不新增危险权限、无 `.so`。
- **单测**：新增 `CastSessionQueueTest` 6 例、扩充 `SoapRouterQueueTest` 至 10 例（+3），确保多次覆盖、空串清除、非法 URI 保留、Next 空队列 701、Previous 空历史 701、Previous 回退清旧预载；`:domain:test --offline` **152 tests / 0 failures / 0 errors**（基线 143，新增 9，旧用例无回归）。

## 三、主机验证与产物

- 主 App clean 离线构建：`gradlew.bat --init-script artifacts/_build35150.gradle clean :app:assembleDebug --offline --console=plain --no-daemon`，日志 `artifacts/3.5.150-main/clean-build.log`（BUILD SUCCESSFUL，exit 0）。
  - APK：`artifacts/3.5.150-main/AgentOS-3.5.150-debug.apk`，**192,212,585 B**，SHA-256 `1c4dd304efde391adcba1b9725a51b38561859db060be3262296eb7ade69fab8`，MD5 `C69EF4AA0B254889D8EE22BC162C15BC`，aapt 复核 `com.agentos.vmprobe` versionCode **441** / versionName **3.5.150**。
  - 分卷：`artifacts/apk-parts-3.5.150/`（manifest + `apk.part0..11`，12 卷 / 16MiB），重组 `192,212,585 B` 且 SHA-256 与整包一致，见 `split.log`。
- 接收端 1.0.21：APK `artifacts/castreceiver-1.0.21/AgentOS-CastReceiver-1.0.21.apk`，**7,065,221 B**，SHA-256 `995e5bfe8e0428b388337cb1fb1fea24cd5e43001aa9d0cf3bee51eb860bc7d0`，MD5 `40521c07ed3a052d4f5de0a7d9c7547c`；aapt 复核 `com.agentos.castreceiver` 22 / 1.0.21，权限与 1.0.20 一致无新增危险权限；`:domain:test` 152 tests / 0 failures / 0 errors（新增 9 例，旧 143 例无回归）。
- 发布校验：主仓 https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.150 13 附件（manifest `4477433` + parts `4477451/4477453/4477458/4477461/4477466/4477470/4477473/4477477/4477479/4477481/4477482/4477483`）匿名逐卷下载 SHA-256 全一致，`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192212585 manifest_sha256=1c4dd304…69fab8`；旧 `v3.5.149` 13 附件已清理 `left 0`；接收端 https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.21 附件 `4477550`（APK）/`4477558`（SHA256SUMS.txt）匿名下载 APK SHA-256 `995e5bfe…bc7d0` 一致。

## 四、未完成真机项（保留夜间清单，不谎报）

本轮设备仍全部离线，未执行任何 adb 安装、播放或协议回归。主 App 队列面板展示/当前高亮/下一项与已预载标记/序号标题时长、立即播放/置为下一项/上移下移/移除当前项后继切换/队列空停止、one 单曲循环手动切项与手动下一项、seq/list/one/shuffle 自动推进、编辑后 token 重新登记与 `SetNextAVTransportURI` 覆盖旧预载、旧接收端静默降级、并发编辑中文提示、历史队列与 playlistIndex 回填、接收端 1.0.21 多次预载覆盖/空串清空/非法 URI 保留/Previous·Next 历史栈≤10 等全部保留在 `tools/night-regression-3.5.150.md` 与既往遗留项。
