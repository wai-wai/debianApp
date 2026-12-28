# Release 3.5.113 · 已装 maccms dplayer 自动同步、投屏上次设备记忆与 GENA 兼容增强

## 基本信息

- 版本：`versionName 3.5.113` / `versionCode 404`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.113`（Release ID `1527981`，发布名 `v3.5.113 已装 maccms dplayer 自动同步与投屏上次设备记忆`，创建于 `2026-12-28 09:30:22`；tag `v3.5.113` 指向代码提交 `bf21d4e`）
- 构建：clean 离线构建 `app-debug.apk`，`191,957,747 B`，SHA-256 `5a849429a625fe4be8eb99fe13921444e2c69a884d5a9340cd659377925eedd4`（arm64-v8a，包名 `com.agentos.vmprobe`）
- 构建命令：`JAVA_HOME=D:\android\jdk17`、`ANDROID_HOME=D:\android\sdk`，`.\gradlew.bat -I artifacts\_build35113.gradle clean assembleDebug --offline`（`BUILD SUCCESSFUL in 26s`，日志 `artifacts\_build35113_clean.log`）
- 分卷：`artifacts/apk-parts-3.5.113/`（16 MiB/卷，`apk.part0` ~ `apk.part11` + `apk-manifest.json`；末卷 `7,408,371 B`）
- 附件：本次上传 12 分卷 + `apk-manifest.json`，共 13 个 APK 附件（附件 id `4399692`、`4399693`、`4399696`、`4399700`、`4399702`、`4399703`、`4399706`、`4399710`、`4399714`、`4399715`、`4399720`、`4399723`、`4399724`）；匿名下载逐卷 SHA-256 及拼接全量 SHA-256 全部校验通过（`artifacts/_verify_35113.py`，日志 `artifacts/_verify_35113.log`，`all_ok True`）。上传前因仓库 1 GB 附件配额报错，先删除 v3.5.112 的 13 个旧 APK 分卷附件（id `4366365`、`4366370`、`4366374`、`4366380`、`4366382`、`4366385`、`4366387`、`4366390`、`4366391`、`4366393`、`4366395`、`4366397`、`4366400`），v3.5.112 Release 的标题、说明、tag 与源码归档保留；旧包本地完整备份在 `artifacts/apk-parts-3.5.112/`（已从 `build-35112/app/outputs/apk/debug/app-debug.apk` 重建校验，SHA-256 `18e6c1c6...eeec`）。v3.5.111 附件此前已清空（仅源码归档）；辅助仓 `debian-app-cast-receiver` 的 `castreceiver-v1.0.0`（Release ID `1515318`）未改动。
- 代码提交：`bf21d4e feat(3.5.113): 已装 maccms dplayer 自动同步与投屏体验/GENA 兼容增强`（8 文件，+909 / -52）；本文档与 README/roadmap/app-update/casting-research 回填随后提交。

## 变更内容

### 1）已装 maccms 站点自动同步新版 `dplayer.html`（`DplayerSync` + 服务详情卡片）

- 新增 `app/src/main/java/com/agentos/vmprobe/DplayerSync.java`（主工程）：
  - 从 APK `assets/tpl/mycj-10.7.6.zip` 读取 `site/noads/dplayer.html` 作为唯一权威源，目标 `filesDir/rootfs/opt/maccms10/static/player/dplayer.html`，备份 `dplayer.html.bak-agentos`，临时文件 `dplayer.html.agentos-new`；SHA-256 比对，并按 APK 内模板版本标记解析 `agentos-dplayer:<ver>`。
  - `inspect(Context)` 返回 `Status`：`installed/targetExists/upToDate/backupExists/templateHash/targetHash/templateVersion/targetVersion/state/detail`；状态分为未安装 / 可更新 / 已更新（同步后 10 分钟内）/ 已是最新；站点以 `rootfs/opt/maccms10` 目录或 `rootfs/etc/nginx/sites-enabled/maccms.conf` 存在判定。
  - `sync(Context, trigger)`：未安装跳过；相同哈希幂等；变更时先写备份并校验，再写临时文件校验 SHA-256 后 rename 替换并复核；任一步失败尝试从备份恢复并回报 `rolledBack`；目录只读等失败不破坏原文件。
  - 持久日志 `rootfs/var/log/agentos-dplayer-sync.log`（>128KB 轮转 `.1`），SharedPreferences `dplayer_sync` 记录 `lastResult/lastError/lastDetail/lastTime`；支持 `rollback(Context)` 把备份恢复为原文件并校验。
- `MainActivity.java`：`ensureMaccmsOnStart()` 末尾在 `ensureMaccmsFastList()` 后调用 `syncMaccmsDplayer("startup")`；maccms 模板安装完成分支 `if ("maccms".equals(t.key))` 内调用 `syncMaccmsDplayer("install")`；新增 `syncMaccmsDplayer(String)` 与 `maccmsDplayerAction(boolean rollback)`（Toast + `appendLog` + 刷新页面）。
- 服务详情页（端口 8091）新增 `maccmsCastScriptCard()`：显示「播放页投屏脚本：已是最新 / 已更新 / 可更新 / 未安装」、站点/模板大小/版本/hash 摘要、日志路径；操作「立即同步最新脚本 › / 重新检查 / 同步 ›」与有备份时的「回滚到同步前备份 ›」。
- `tools/noads/dplayer.html` 第 2 行加入版本标记 `<!-- agentos-dplayer:3.5.113 (exposes __agentosDp / __agentosHls / __agentosGetMedia; synced by AgentOS DplayerSync) -->`，文件 52,357 B，SHA-256 `36db20bf4b8c3ce98ff204d74cea98a2244ebb840734ca43760813042e147bf2`；已同步到 `dist/maccms10-linux/maccms10/static/player/dplayer.html` 与 `app/src/main/assets/tpl/mycj-10.7.6.zip` 内 `site/noads/dplayer.html`（107 条目保留）。老站点无需重装即可通过启动自动同步或详情页一键同步获得 `__agentos*` 捕获兜底。

### 2）投屏发送端体验增强（记住上次 DMR / 置顶 / 切换设备）

- `SiteView.java` 使用 SharedPreferences `cast_prefs` 记录上次成功投屏的 DMR（`lastUdn/lastIp/lastName/lastAt`）；`saveLastDevice()` 在 `startCasting` 的 `DlnaSender.cast` 成功回调与 `switchCastTo` 成功回调调用；`matchLastDevice()` 先按 UDN 再按 `ip+name`。
- 设备弹层：上次设备置顶并默认选中，行名 `★ 上次使用 · <name>`、第二行 `· 已置顶`，状态栏 `★ 上次使用的「X」已置顶并默认选中`；IP 变更提示 `设备地址已变更 旧IP → 新IP`；离线/未发现提示 `上次使用的「X（IP）」当前离线或未发现，已列出当前设备`，底栏按钮禁用显示「上次设备离线」；提供「重新搜索」「投上次设备 / 切到上次设备」「取消」。
- 投屏面板新增「换设备」按钮；`openDeviceDialogForSwitch()` 复用当前 `castSourceUrl`/标题/`castPosMs`/`castDurMs`；切换弹层标题「切换投屏设备」，`switchCastingTo(newDev)` 先清理旧会话并保留进度，再投新设备。`onDismissListener` 不清 `pendingMedia`，避免 dismiss 同步触发清空导致取不到媒体。

### 3）GENA 方言宽容与异常回落

- `DlnaSender.java`：新增 `elementsByLocalName(Element, String)` 忽略命名空间前缀与大小写，`parseDescription` 枚举 `device`/`service`，`childText` 先 `getElementsByTagName` 再按本地名兜底；`eventVal` 正则支持字段/`val` 命名空间前缀、单双引号、大小写不敏感；`normTransportState` 归一化 `PLAY→PLAYING`、`PAUSE/PAUSED→PAUSED_PLAYBACK`、`STOP→STOPPED`、`TRANSITION/BUFFERING→TRANSITIONING`、`NO_MEDIA→NO_MEDIA_PRESENT`；`parseLastChange` 兼容 `TransportState/CurrentTransportState`、`RelativeTimePosition/CurrentTrackPosition/RelativeTime`、`CurrentTrackDuration/CurrentMediaDuration/Duration`；`tag()` 加 `CASE_INSENSITIVE`。
- `EventListener` 新增 `default void onFallback(String reason) {}`；`subscribeEvents` 无 `avEventUrl` 时记录 `GENA skipped: no eventSubURL, polling fallback` 并返回 null；`subscribeLoop` 连续 3 次失败调用 `onFallback` 后退出。
- `SiteView`：`attachCastEvents` 在无 `eventSubURL`/订阅返回 null/异常时置 `castEventsHint="1.5s 轮询"`、记录日志并 Toast；成功时 `castEventsHint="实时事件"`；`onCastEventsFallback(reason)` 停止订阅、Toast 一次并记日志 `cast GENA fallback -> 1.5s polling (...)`；`onPollResult` 在 GENA 已订阅但 >15 秒无事件且轮询状态与当前 `castState` 不同时触发回落；面板状态追加 `· 实时事件` 或 `· 1.5s 轮询`。

### 4）FLV / MKV 直链与客户端提前关闭修复

- `CastMediaProxy.java`：`kindForUrl` 增加 `.flv→"flv"`、`.mkv→"mkv"`；新增 `extForKind`（hls `.m3u8` / mp4 `.mp4` / flv `.flv` / mkv `.mkv`）用于会话 URL；`mimeForKind` 返回 `video/x-flv` / `video/x-matroska`；`guessMime` 加 `.flv/.mkv`；不支持格式提示改为「仅支持 m3u8 / mp4 / flv / mkv」；主资源仍二进制透传 Range/Content-Type。
- 修复代理把接收端 Seek/探测时提前关闭 Range 连接误判为拉流失败的问题：二进制响应头/正文写入捕获客户端关闭，记录 `resource: client closed early ...` 后直接返回，不调用 `notifyFailure`，不停止整个会话；`SocketException`/`InterruptedIOException` 也不再当作源站失败。
- `SiteView.java`：`CAPTURE_AND_HOOKS_JS` 的 `isSupportedExt` 增加 `.flv/.mkv`；`handleCaptured` 对 FLV/MKV 弹兼容性提示（FLV：`AgentOS 投屏 接收端已验证可播放`；MKV：`AgentOS 投屏 接收端对 MKV 兼容性有限（部分 MKV 可能解析失败，建议优先改用 HLS/MP4/FLV）`；均提示通用电视/盒子可能不支持，可取消或继续选择设备）。

### 5）夜间真机回归清单/脚本

- 新增 `tools/night-regression-3.5.113.md` 与 `tools/night-regression-3.5.113.ps1`：五号机 `2020ba9a` 上线后执行脚本自动完成设备在线检查（离线返回码 2 不阻塞）、安装 3.5.113 APK、核对 versionName/versionCode、启动主 App、截图、UI dump、logcat 采集与 mock/origin 日志复制；清单列出 maccms 已装站点 dplayer 同步（含备份/回滚/日志/卡片状态）、真实播放页投屏到 PC mock/真实接收端、HLS/MP4 起播、暂停/继续/Seek/停止、失败回退保进度、退出清理、GENA 兼容场景、FLV/MKV 边界与证据落盘路径。

## 验证

### clean 构建静态核验

- `aapt dump badging`：`package: name='com.agentos.vmprobe' versionCode='404' versionName='3.5.113'`；`sdkVersion:'26'`、`targetSdkVersion:'28'`；仅 `arm64-v8a`。
- APK 内嵌 `assets/tpl/mycj-10.7.6.zip` 的 `site/noads/dplayer.html`：52,357 B，SHA-256 `36db20bf4b8c3ce98ff204d74cea98a2244ebb840734ca43760813042e147bf2`，与 `tools/noads/dplayer.html`、`dist/maccms10-linux/maccms10/static/player/dplayer.html` 一致；zip 条目 107 个。

### 模拟器（AVD `agentos35` x86_64，Android 15，`emulator-5554`）+ PC mock DMR + 真实 `AgentOS 投屏` 1.0.0 接收端

- 说明：主 APK 仅 arm64，模拟器验证使用同源码测试壳 `artifacts/cast111-test/emu-app`（包名 `com.agentos.vmprobe.testcast`，版本 `3.5.113-emu`，只测试不入库/不发版）；PC 侧 `origin_server.py`（8766）+ `mock_dmr.py`（49170）；AVD 当前仅 `eth0 10.0.2.15`，ADB forward `tcp:18170→8170`、`tcp:18180→8180`；证据统一在 `artifacts/cast113-test/`。
- **DplayerSync 自测 14/14 PASS**（`DplayerSyncTestReport.txt`）：模板含版本标记 `tplLen=52357`；可更新态 `targetHash=06fc391b / tplHash=36db20bf`；首次同步「已更新（原文件已备份）」`backupLen=72`；幂等；回滚恢复原文件；回滚后再同步；只读目录写入失败 `EACCES` 自动回滚且原文件仍 72 B；缺失目标自动新建；持久日志落盘 `logLen=934`。
- **上次设备置顶/默认选中/投上次设备**：正常投 `PC-Mock-DMR`（`01-cast-normal.png`）；停止后再开弹层 `发现 2 台设备… ★ 上次使用的「PC-Mock-DMR」已置顶并默认选中`，行 `★ 上次使用 · PC-Mock-DMR` 置顶，按钮「重新搜索 / 取消 / 投上次设备」（`02-last-device-top.png`）；点「投上次设备」成功起播（`03-last-device-casting.png`）。
- **换设备**：面板「换设备」弹层标题「切换投屏设备」，按钮「重新搜索 / 取消 / 切到上次设备」（`04-switch-dialog.png`）；切到模拟器内真实接收端时旧 mock 收到 `GENA UNSUBSCRIBE ... existed=True` 与 `Stop -> STOPPED`，新接收端收到 `SUBSCRIBE /evt/avt -> 200`、`GENA subscribe ok timeout=1800s`（`05-switched-to-receiver.png` 记录切换后状态；同设备切真实接收端播放 HLS mock 片源失败的原因是 mock HLS 分片为伪数据不能解码，非切换逻辑失败；随后单独验证 MP4/FLV 真实可播，见下）。
- **上次设备离线提示**：强制停止上次接收端并点「重新搜索」，显示 `未发现设备：… 上次使用的设备「AgentOS 投屏（10.0.2.15）」当前离线或未发现，已列出当前设备`，按钮为禁用态「上次设备离线」（`06-last-device-offline.png`）。
- **GENA 方言宽容**：mock `CAST_GENA_DIALECT=weird`（小写 `lastchange`、`av:` 前缀、单引号 `val`、省略 `CurrentMediaDuration`）→ 发送端日志 `GENA event state=PLAYING pos=0 dur=80000`（连续多次），面板显示 `正在播放 · 实时事件`（`07-gena-weird-dialect.png`；模拟器证据另存 `dmr-final.log`）。
- **无 eventSubURL**：mock `CAST_NO_EVENT_SUB=1` → `SiteView: cast GENA skipped: no eventSubURL, using 1.5s polling`，面板 `· 1.5s 轮询`，进度正常（`08-no-eventsub-polling.png`）。
- **订阅被拒回落**：mock `CAST_GENA_REJECT=1` → 3 次 `GENA subscribe failed HTTP 500`（01:14:44.454 / 46.962 / 51.970）→ `GENA unavailable after retries, keep polling fallback` → `SiteView: cast GENA fallback -> 1.5s polling (event subscription failed)`，面板 `· 1.5s 轮询`，投屏继续（`09-gena-reject-fallback.png`）。
- **真实 `AgentOS 投屏` 接收端 MP4**：模拟器同设备直投 MP4，接收端 `prepare ... uri=http://10.0.2.15:8170/.../cast-test.mp4`、`video decoder init c2.goldfish.h264.decoder`、`audio decoder init`、`transport state: PLAYING`；发送端面板 `投屏到 AgentOS 投屏（10.0.2.15）· 正在播放 · 手机代理 :8170 · 实时事件`、`00:13 / 01:20`（`10-receiver-mp4.png`）。
- **FLV 真实接收端**：`mock-play-flv.html` 点投屏弹「FLV 投屏兼容性提示」含「AgentOS 投屏 接收端已验证可播放」（`11-flv-compat-dialog.png`）；继续选真实接收端，`CastProxy: session ... created kind=flv`；接收端 `prepare gen=2 mime=auto uri=...cast-test.flv`、`video tracks=[video/avc...]`、`audio tracks=[audio/mp4a-latm...]`、`video decoder init`、`audio decoder init`、`transport state: PLAYING`；发送端面板 `正在播放`、`00:07 / 01:20`（`12-flv-receiver-playing.png`）。
- **MKV 边界（未通过，列后续候选）**：`mock-play-mkv.html` 弹提示（MKV 标注接收端兼容性有限）；`CastProxy` 会话 `kind=mkv` 正常透传 206 多段 Range（`origin.log` 记录 `mkv=0-1266735`、`mkv=1245184-...`、`mkv=262144-...` 等）；修复客户端提前关闭后接收端可读取完整代理流，但 Media3 Matroska 解析失败 `No valid varint length mask found` → `transport state: STOPPED`、发送端回退本地播放（`13-mkv-receiver-failed.png`、`logcat-mkv-retest.txt`）。

### 五号机 `2020ba9a`

- 截至本版构建与发版时仍离线：`adb -s 2020ba9a get-state` 返回 `device '2020ba9a' not found`；夜间回归脚本离线时返回码 2 不阻塞。
- 因此 3.5.111（402）、3.5.112（403）、3.5.113（404）主 App 在五号机上的 maccms 真实播放页真机回归（含已装站点 dplayer 自动同步/回滚、投屏到 PC mock/真实接收端、HLS/MP4 起播、暂停/继续/Seek/停止、失败回退保进度、退出清理、截图/日志）**尚未执行**；`tools/release-3.5.112.md`、README/roadmap 中五号机待补测标注保持如实保留，待上线后按 `tools/night-regression-3.5.113.md` 补测并回填。

## 剩余项

- 五号机 `2020ba9a` 上线后按 `tools/night-regression-3.5.113.md` 执行夜间回归脚本并补做 3.5.111/3.5.112/3.5.113 真机验收，回填 release/roadmap。
- MKV 直链：代理侧已支持透传，但 `AgentOS 投屏` 接收端对部分 MKV 解析失败（Media3 Matroska `No valid varint length mask found`），列为后续候选（接收端修复/重封装或转码）；本版 UI 已如实提示风险。
- 真实电视/盒子厂商的 GENA 方言、RenderingControl、字幕兼容待现场验证；GENA 不可用或无 eventSubURL 时自动回落 1.5 秒轮询。
- DASH 未支持（保持明确提示）。

## 产物

- `D:\work\virtual\build-35113\app\outputs\apk\debug\app-debug.apk`
- `D:\work\virtual\artifacts\apk-parts-3.5.113\`（`apk.part0` ~ `apk.part11` + `apk-manifest.json`）
- `D:\work\virtual\artifacts\cast113-test\`（`01-cast-normal.png` ~ `13-mkv-receiver-failed.png`、`DplayerSyncTestReport.txt`、`dmr-final.log`、`origin.log`、`logcat-mkv-retest.txt`）
- `D:\work\virtual\tools\release-3.5.113.md`、`tools\night-regression-3.5.113.md`、`tools\night-regression-3.5.113.ps1`
- Gitee Release `v3.5.113`（Release ID `1527981`）已上传并匿名校验通过（见「基本信息」）