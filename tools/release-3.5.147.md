# 3.5.147（vc 438）发布说明

> 构建：clean 离线 debug APK；配套接收端 **1.0.18（vc 19）**，独立仓 `smalleryuan/debian-app-cast-receiver`。
> 主包 SHA-256：`273a9fb91af8a17d828ec8e0b38013a4dfd69cf7e0166a285fb48e9e7188bce8`，大小 `192,179,821` 字节；分卷 13 附件（`apk-manifest.json` + `apk.part0..11`）。
> 说明：本轮 `adb devices` 全部离线，仅做纯软件改动、主机 harness/单测与 clean 构建；真机项全部保留夜间清单，不虚报真机通过。

## 一、音频投屏断点续播闭环（历史遗留项）

1. **音频列表 / 播放队列投递 `startMs`**：LanPortal 音频列表与播放队列投屏支持传递 `startMs`，沿用视频规则：负数忽略、超长夹取到时长、非法值中文提示「起始进度格式无效，已忽略，从头播放」、图片强制 0；**音频不再被强制归零**，服务端 `CastResumePolicy.normalizeStartMs` 按 `kind` 保留音频起始进度，`parseStartText` 统一解析字符串参数。`startCastDirect` / ACTION_START 透传 kind、播放模式、队列与下标。
2. **新增纯 JVM `AudioResumePolicy`**：进度落盘节流（首次 / 每 5 秒且位移 ≥2 秒）、`isAudio`、`resumeActionLabel`（音频「接着听」/ 其它「接着看」）、`nextQueueIndex`（seq/list/one/shuffle 与旧口径一致）、回本地 seek 规则（≤0 归 0、末尾 300ms 归 0）、续播 toast 后缀与历史卡片「上次听到 mm:ss · 接着听 / 从头播放」文案。
3. **进度持久化**：`CastHistoryStore.Entry` 新增 `kind`、`playMode`、`queue`、`playlistIndex` 并完整持久化/复制；JSON 新增 `kind`、`isAudio`、`resumeLabel`、`resumeText`，`playing` 归并为「投屏中」，`resumeable` 按音频/视频统一判定；同 id 记录覆盖置顶，不重复堆积。
4. **周期保存与队列推进**：`CastService` 按节流周期把当前音频项 / 模式 / 队列 / 进度写入 `CastHistoryStore`；`LanCastBridge` 切换队列项 / 预载推进时先写旧项 `completed`（结束进度取时长）并通知 `CastService` 轮换新项（新 histId、下标、队列、模式，重置进度并立即刷新通知）；`recordItemHistory` / `recordLanFail` 补齐 kind / 队列 / 下标字段。
5. **历史卡片与回显一致**：`recentCastWidgetHtml` 历史卡片显示「上次听到 mm:ss · 接着听 / 从头播放」与「接着听 / 从头播放」按钮；音频续播会带队列、模式、下一项；toast 以 `resumedFromMs>0 && !startMsIgnored` 判断，ignored 时追加 `startMsNote`；`resumedFromMs` / `startMsApplied` / `startMsIgnored` / `startMsNote` 在首页、播放页、历史卡片回显使用同一字段。
6. **回本地恢复**：停止 / 自然播完 / 失败回本地时记录远端位置与路径，本地 audio 元素 seek 到远端位置（末尾 300ms 归 0）并按原 `localWasPlaying` 状态恢复播放；显式「从头播放」/ 无历史时从 0 开始，停止后清理待恢复状态。
7. **修复 LanPortal 生成 JS 的换行转义**：`recentCastWidgetHtml` / `castUiHtml` 的 4 处 `join('\n')` 改为 Java 源码 `join('\\n')`，生成脚本不再嵌入真实换行；导出两段脚本经 `node --check` 语法通过。
8. **主机 harness**：`artifacts/3.5.147-integration/hostmatch/AudioResumeHarness.java` **75/75 PASS**（`audio-resume.log`）：音频 startMs 正数保留 / 负数忽略 / 超上限夹取 / 非法中文提示 / 图片强制 0 / 视频保留；历史读写、队列推进（seq/list/one/shuffle/边界）、周期节流、回本地 seek、toast 与历史文案、预载推进 completed + 新项下标、停止终态覆盖并阻止迟到进度、清理；以及 `CastService` / `CastHistoryStore` / `LanCastBridge` / `LanPortal` 接线断言。

## 二、接收端 1.0.18（vc 19）

- **音频待处理 Seek 可靠性**：复核补强 `PendingSeekPolicy` / `PendingSeekTracker` / `CastSession` / `ExoPlayerPort`；纯音频源（`object.item.audioItem.musicTrack`、`audio/mpeg`、`audio/mp4`、`audio/flac` 等）在缓冲 / 加载完成进入 READY 后使待处理 Seek 生效；AVTransport `Seek`（`REL_TIME` / `ABS_TIME` 等）在加载中调用时保存待处理目标，READY 后只应用一次；重载 / 重试未落点时保留待处理目标并在下次 READY 重放；成功落点后清理、不从头播放；新源 / Stop / 队列推进清空。
- **上一项 / 下一项 / 停止控制与历史栈**：`CastSession` 在推进到下一项时把旧项（URI / metaData / 发送端 / 字幕 / 图片 / 音频标记）压入有界历史栈（上限 10，超出丢队首）；新增 `hasPrevious()` / `previousUri()` / `previousTitle()` / `goPrevious()`，回退恢复上一项且保留已预载的下一项；新 `SetAVTransportURI` / Stop 清空历史与队列；`SoapRouter` 将标准 AVTransport `Previous` 接入 `goPrevious()`（空历史回 701），SCPD 补登 `Previous` 动作。
- **音频投屏体验**：`PlayerActivity` 与前台通知按 `CastSession.isAudioOnly`（DIDL audio kind + 无选中视频轨）适配纯音频：居中音频卡片显示标题、封面（`albumArtURI` 尽力加载，失败回退音乐图标占位）、中文状态（正在播放 / 已暂停 / 缓冲中 / 已停止）与上一项、播放 / 暂停、下一项、停止；上一项仅 `hasPrevious()`、下一项仅 `hasNext()` 时显示，无队列 / 历史不显示无效按钮；音频页隐藏视频时间轴 / 方向键图例，不出现黑屏视频控件；通知栏 / MediaSession 按历史与队列上报 `ACTION_SKIP_TO_PREVIOUS` / `ACTION_SKIP_TO_NEXT`，系统跳过按键回调到会话历史 / 队列；通知标题与状态文案适配音频投屏；视频 UI、DLNA 动作名、SOAP 返回格式与 E2E 协议保持兼容，未新增危险权限。
- **诊断日志**：`DiagLog` / 诊断 header 新增有界中文条目：音频续播（按生成代际只记一次）、待处理 Seek 目标 / 应用结果（已应用 / 未落点保留待重试）、网络 / 加载重试结果（第 n/3 次原因与退避、重试结束恢复播放）；沿用 1.0.17 异步有界轮转 sink，不高频写盘；保留权限 / 电池 / 通知 / 错误历史 / 最近重试记录与 1.0.17 开机自启 / 复制分享诊断。
- **单测**：新增 `CastSessionAudioPendingSeekTest` 9 例与 `CastSessionPreviousTest` 7 例，`:domain:test --offline` **106 tests / 0 failures / 0 errors**；`:app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` versionCode **19** / versionName **1.0.18**，权限清单与 1.0.17 一致（无新增危险权限）。

## 三、主机验证与产物

- 主 App clean 离线构建：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35147.gradle --console=plain --no-daemon`，日志 `artifacts/3.5.147-main/clean-build.log`（BUILD SUCCESSFUL，exit 0）。
  - APK：`artifacts/3.5.147-main/AgentOS-3.5.147-debug.apk`，**192,179,821 B**，SHA-256 `273a9fb91af8a17d828ec8e0b38013a4dfd69cf7e0166a285fb48e9e7188bce8`，MD5 `E0432CF0829B3F74801361351827487E`，aapt 复核 `com.agentos.vmprobe` versionCode **438** / versionName **3.5.147**。
  - 分卷：`artifacts/apk-parts-3.5.147/`（manifest + `apk.part0..11`，12 卷 / 16MiB），重组 `192,179,821 B` 与整包 SHA 一致，见 `split.log`。
- JS 语法校验：`recentCastWidgetHtml` / `castUiHtml` 导出脚本经 `node --check` 通过（`recent.js` / `castui.js`，exit 0）。
- 接收端 1.0.18：`:domain:test --offline` 106/0，`:app:assembleDebug --offline` 全绿；APK `artifacts/castreceiver-1.0.18/AgentOS-CastReceiver-1.0.18.apk`，**7,697,558 B**，SHA-256 `374eb933b5d60aad13c477fac40e00fdc34876358cf7b9915919f3021ea68d2a`，MD5 `8A8BFC1FD7C77AFAD93E7A5C30FE31FB`，aapt 复核 `com.agentos.castreceiver` 19 / 1.0.18。
- 发布校验：主仓 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.147` 13 附件（manifest `4474790` + parts `4474791/4474797/4474801/4474805/4474806/4474807/4474808/4474809/4474810/4474814/4474818/4474820`）匿名逐卷下载 SHA-256 全一致，`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192179821`；旧 `v3.5.146` 13 附件已清理 `left 0`；接收端 `https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.18` 附件 `4474748`/`4474752` 匿名下载 APK SHA-256 `374eb933…a68d2a` 一致。

## 四、未完成真机项（保留夜间清单，不谎报）

全部设备 `adb devices` 为空，以下未执行：主 App 3.5.147 音频列表 / 队列投屏 `startMs`、周期进度历史「上次听到 mm:ss · 接着听 / 从头播放」、停止 / 自然播完 / 失败回本地 audio seek 与原播放状态恢复、非法 / 超长 / 图片 / 无历史 / 显式从头规则、队列预载切换 `completed` 与进度同步；接收端 1.0.18 音频待处理 Seek 落点 / 重试重放、音频卡片上一项/下一项/播放暂停/停止与通知控件文案、封面回退、诊断日志；以及 3.5.146 夜间全部遗留项。详见 `tools/night-regression-3.5.147.md`。
