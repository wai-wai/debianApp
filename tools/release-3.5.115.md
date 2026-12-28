# Release 3.5.115 · DASH（.mpd）投屏全链路与接收端 1.0.2

## 基本信息

- 版本：`versionName 3.5.115` / `versionCode 406`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.115`（Release ID `1529299`，发布名 `v3.5.115 DASH 投屏与接收端 1.0.2`，创建于 `2026-12-28 13:17:41`；tag `v3.5.115` 指向代码提交 `5056d7265c464232537cff7ea8a46eb278f1a274`）
- 构建：clean 离线构建 `app-debug.apk`，`191,974,191 B`，SHA-256 `00ab9d512d06fb2fdefa1844410c40ea8aeb3e1733779b79208583e0c450ef12`（arm64-v8a，包名 `com.agentos.vmprobe`，minSdk 26 / targetSdk 28，`versionCode 406 / versionName 3.5.115`）
- 构建命令：`JAVA_HOME=D:\android\jdk17`、`ANDROID_HOME=D:\android\sdk`，`.\gradlew.bat -I artifacts\_build35115.gradle clean assembleDebug --offline --console=plain`（日志 `artifacts\cast115-test\build-clean-35115.log`）
- 分卷：`artifacts/apk-parts-3.5.115/`（16 MiB/卷，`apk.part0` ~ `apk.part11` + `apk-manifest.json`；末卷 `7,424,815 B`，manifest `versionName 3.5.115 / versionCode 406 / size 191974191 / sha256 00ab9d51...`，`recombine True`）
- 附件：本次上传 12 分卷 + `apk-manifest.json`，共 13 个 APK 附件（附件 id `4403508`、`4403518`、`4403523`、`4403524`、`4403530`、`4403534`、`4403535`、`4403537`、`4403539`、`4403543`、`4403544`、`4403546`、`4403551`）；匿名逐卷下载大小与 SHA-256 及拼接全量 SHA-256 全部校验通过（`artifacts/_verify_35115.py`，日志 `artifacts/_verify_35115.log`，`all_ok True`）。
- 配额清理：上传前删除 v3.5.114 的 13 个旧 APK 分卷/清单附件（id `4401875`、`4401876`、`4401877`、`4401879`、`4401882`、`4401884`、`4401888`、`4401890`、`4401891`、`4401892`、`4401897`、`4401900`、`4401901`）；v3.5.114 Release（ID `1528768`）的标题、说明、tag 与源码归档保留；旧包本地完整备份在 `artifacts/apk-parts-3.5.114/`。
- 代码提交：`5056d72 feat(3.5.115): DASH 投屏代理与 MPD 重写、接收端 1.0.2 适配`（4 文件，+672 / -24：`app/build.gradle.kts`、`DashMpdRewriter.java`、`CastMediaProxy.java`、`SiteView.java`）；本文档与 README/roadmap/app-update/casting-research/夜间清单回填随后提交。
- 辅助仓（接收端 1.0.2）：`D:\work\virtual\cast-receiver`，提交 `39cfcf957b5c54f1a54f8f882e7b82b23675a89f`（4 文件：`PlayerActivity.kt`、`README.md`、`docs/VERIFY.md`、`NOTICE`），annotated tag `castreceiver-v1.0.2`（tag 对象 `9ff308f1e5706ec89abab80aeab0b4f0c903f206`，已 `push -f` 更新）；Release `https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.2`，附件 `AgentOS-CastReceiver-1.0.2.apk`（`5,536,390 B`，SHA-256 `ce1bf3f85618aec15c0db425bd667f10a4ea15584d9a1a5b653364a0ec871105`，versionCode 3 / versionName 1.0.2，minSdk 21 / targetSdk 28）、`SHA256SUMS.txt`、`RELEASE_NOTES.md`、`VERIFY.md`（附件 id `4403192`、`4403193`、`4403194`、`4403197`，匿名逐项下载校验一致；旧 APK `feda09cf...` 已被替换不再提供）。

## 变更内容

### 1）主 App DASH（.mpd）代理与 MPD 重写

- 新增 `app/src/main/java/com/agentos/vmprobe/DashMpdRewriter.java`（纯 Java）：
  - 重写 MPD 中需要经手机代理的地址：MPD 级/层级 `BaseURL` 栈；`SegmentTemplate@media` 与 `SegmentTemplate@initialization` 模板（`$RepresentationID$` / `$Number$` / `$Time$` / `$Bandwidth$` 等）；`SegmentList/SegmentURL`；任意 `sourceURL`（含 `media`、`initialization`、`bitstreamSwitching` 等）；`href` / `xlink:href`。
  - 保留相对路径、绝对路径与查询串，处理 XML 实体；拒绝 `..` 路径与非法值。模板地址通过 `/t/<rid>/<替换后后缀>` 按请求后缀回填；BaseURL 通过 `/b/<rid>/<相对路径>` 同源解析；静态分片通过 `/r/<rid>/<name>` 提供。
  - 单测 `artifacts/cast115-test/DashMpdRewriterTest.java` 26/26 PASS。
- `app/src/main/java/com/agentos/vmprobe/CastMediaProxy.java`：
  - DASH 识别：`.mpd`、`application/dash+xml`、MPD 响应体 `<MPD` 提示；会话 `kind=dash`。
  - 拉取并重写 MPD（8 MB 上限、支持 gzip 解压、去 BOM），返回 `application/dash+xml; charset=utf-8` 与 `Cache-Control: no-store`；日志 `mpd ok bytes=... refs=... templates=... bases=...`。
  - 分片/子资源继续走现有会话令牌路径与 Range/206 透传；`/b/`、`/t/` 渲染结果限制在原始上游 origin 内并拒绝 `..`；负例（无 token / 路径穿越 / 跨 origin）返回 403/404，不开放匿名代理。
- `app/src/main/java/com/agentos/vmprobe/SiteView.java`：
  - `.mpd` 放开捕获（页面播放器 URL 捕获与 `sessionStorage` 兜底识别 DASH）。
  - DASH 兼容提示明确：「需 AgentOS 投屏 1.0.2+（1.0.2 已支持 DASH 与中文字幕/音轨优先；旧版 1.0.1 及以下不支持 DASH）」「通用电视/盒子对 DASH 支持不一；如无法播放请改用 HLS/MP4 片源或本地播放」，确认后仍可选择设备。
  - `app/build.gradle.kts`：`versionCode 406` / `versionName 3.5.115`；`artifacts/_build35115.gradle` 指向 `D:/work/virtual/build-35115/`。

### 2）接收端 1.0.2（辅助仓 `debian-app-cast-receiver`）

- DASH：`MimeInference.kt` 将 `.mpd` / `application/dash+xml` 识别为 DASH；`ExoPlayerPort.kt` 为 DASH 使用 Media3 `DashMediaSource.Factory`（新增 `androidx.media3:media3-exoplayer-dash:1.3.1` 依赖），并记录 prepare / media source route / 轨道 / GENA 状态日志。
- 中文音轨与字幕优先：`TrackSelectionParameters` 对 `zh` / `zh-CN` / `zh-Hans` / `chi` / `zho` / `cmn` 语言优先，`setSelectUndeterminedTextLanguage(true)` 兜底选择字幕轨；日志输出 `selected audio track`、`selected subtitle track` 与 `active cues=...`。
- 字幕实际显示修复：根因为 TTML 内嵌 `tts:fontSize="16c"` 被 Media3 1.3.1 的 `SubtitleView` 当成极小绝对像素字号，1080p 下几乎不可见；`PlayerActivity.kt` 的 `createPlayerView` 改为 `subtitleView.setApplyEmbeddedFontSizes(false)` + 固定 22sp 大号白字黑底、透明背景。修复后经主 App 代理 DASH 播放时中文字幕清晰可见。
- 版本与发布：`versionCode 3` / `versionName 1.0.2`、minSdk 21 / targetSdk 28、全 ABI debug 签名；辅助仓文档与 `docs/VERIFY.md` 如实记录代理链路实测、22sp 字幕截图证据及直连静态源限制，并说明旧 1.0.2 字幕 bug 的根因与修复。

### 3）夜间真机回归清单/脚本（3.5.115）

- 新增 `tools/night-regression-3.5.115.md` 与 `tools/night-regression-3.5.115.ps1`：五号机 `2020ba9a` 上线后自动安装 3.5.115 APK（离线返回码 2 不阻塞）、核对主 App 3.5.115/406 与接收端 1.0.2/3、启动/截图/UI dump/logcat、采集 `dumpsys activity services` / `dumpsys notification --noredact` / `dumpsys power` / `dumpsys wifi` / `/proc/net/tcp` 并复制 PC mock/origin 日志；清单在保留 3.5.114 前台服务/通知/停止/换集/诊断与 3.5.113 回归项基础上，新增 DASH（`.mpd`）经主 App 代理投真实接收端 1.0.2（兼容提示、`kind=dash`、`mpd ok`、`DashMediaSource`、中文音轨 id=1 / 字幕 id=3、`active cues=2`、22sp 字幕截图、11s 自然结束无错误）、BaseURL/SegmentList + mock DMR 控制链路、HLS 真实源/MP4/FLV/MKV 回归与直连静态源限制记录。

## 验证

### clean 构建与静态核验

- `versionCode 406` / `versionName 3.5.115`，`app-debug.apk` `191,974,191 B`，SHA-256 `00ab9d512d06fb2fdefa1844410c40ea8aeb3e1733779b79208583e0c450ef12`；日志 `artifacts/cast115-test/build-clean-35115.log`。
- `artifacts/apk-parts-3.5.115/` 12 卷 + `apk-manifest.json`，manifest `recombine True`；匿名逐卷校验 `all_ok True`（`artifacts/_verify_35115.log`）。

### 模拟器（AVD `agentos35` x86_64，Android 15，`emulator-5554`）+ 真实接收端 1.0.2

- **DASH（最终 clean 主 App 3.5.115 经代理 → 真实接收端 1.0.2）**：`manifest.mpd` 经代理重写 `session 37d57d created kind=dash`、`mpd ok bytes=4536 refs=10 templates=2 bases=0`；接收端 `prepare gen=1 mime=application/dash+xml .../manifest.mpd` → `media source route=DashMediaSource` → `selected audio track: lang=zh ... id=1`、`selected subtitle track: lang=zh ... id=3 mime=application/ttml+xml` → `transport state: PLAYING`（GENA `dur=11000`）→ `active cues=2 text=[ | 中文字幕第一句：DASH 投屏测试]` → 自然播完 `STOPPED`；全程无 `playback error` / `ParserException` / `Invalid NAL length`。日志 `artifacts/cast115-test/logcat-115-final-dash-real.txt`，截图 `59-final-dash-subtitle.png`、`60-final-dash-ended.png`。
- **字幕字号**：修复前旧字幕后仅数像素高（`35-subtitle-crop2.png`）；修复后 22sp 大号白字黑底清晰可见（`37-proxy-receiver-subtitle-large.png`，日志 `logcat-115-proxy-receiver-subtitle-large.txt`）；`active cues=2` 与中文音轨 id=1、中文字幕轨 id=3 均确认。
- **DASH BaseURL/SegmentList + mock DMR 控制链路**：`base.mpd`（MPD 级 BaseURL + SegmentList + query）经代理重写 `mpd ok bytes=2927 refs=12 templates=0 bases=1`；mock DMR 面板 7 个按钮齐备，暂停/继续/Seek/Stop 通过（`18-mock-panel.png`、`19-paused.xml`、`20-playing.xml`、`21-seeked.xml`）；会话 `dd28ccd09d77a553` / `e8a1f9cf1e0da460` 验证 `/t/`、`/b/`、query 保留、Range 206 与负例 403/404。
- **DASH fMP4 素材校验**：`check_nals.py` 核对 `chunk-0-00001/2/3.m4s`：各 100 samples、4-byte NAL 长度合法、bad=0，`trun` sample_sizes 总和与 `mdat_payload` 完全一致（init avcC lengthSize=4）。`python -m http.server` 直连静态 DASH 源（HTTP/1.0、无 Range）间歇 `ParserException: Invalid NAL length`，属直连静态源/链路限制；经主 App 代理 Range/206 链路实测稳定完整播放 11s。
- **HLS / MP4 / FLV / MKV 回归（真实接收端 1.0.2）**：
  - HLS 真实源（`/mock-play-hls-real.html` → `/origin/hls-real/cast-test.m3u8` + `seg_*.ts`，auth + Range/206）：最终 clean APK 投真实接收端 → `HlsMediaSource`，video `avc1.42C016 640x360`、audio `id=1/15`，`PLAYING`、GENA `dur=80000`，无错误；`logcat-115-hls-real.txt`、`44-hls-real-receiver.png`。
  - MP4：最终 clean APK 投真实接收端 → `ProgressiveMediaSource`，`PLAYING`、GENA `dur=80000`，无错误；`logcat-115-mp4-final2.txt`、`48-mp4-final-receiver.png`。
  - FLV：测试壳 3.5.115-emu 投真实接收端 → `ProgressiveMediaSource`，`PLAYING`、GENA `dur=80000`，无错误；`logcat-115-flv-real.txt`、`54-flv-receiver.png`。
  - 标准封装 MKV：测试壳 3.5.115-emu 投真实接收端 → `ProgressiveMediaSource`，`PLAYING`、GENA `dur=12000`，无错误；`logcat-115-mkv-real.txt`、`57-mkv-receiver.png`。

### 五号机与限制

- 五号机 `2020ba9a` 构建与验证时仍离线；3.5.111 / 3.5.112 / 3.5.113 / 3.5.114 / 3.5.115 主 App 真机回归尚未执行，release/roadmap 的「五号机待补测」标注如实保留；夜间清单与脚本见 `tools/night-regression-3.5.115.md` / `.ps1`。
- AVD 为 x86_64 软件解码；未在五号机或其它真机复测 3.5.115 DASH。
- 通用电视/盒子对 DASH、GENA、RenderingControl 与字幕支持不一，DASH 体验以 `AgentOS 投屏` 1.0.2+ 为准；旧版接收端 1.0.1 及以下不支持 DASH。
- 直连静态 DASH 源（`python -m http.server`、HTTP/1.0 无 Range）仍可能间歇 `Invalid NAL length`；建议通过主 App 代理或支持 Range/206 的源站播放。
- 接收端 Gitee Release 1.0.2 当前附件为字幕修复后的最终 APK（commit `39cfcf9`，与 AVD 验证的 debug 构建同 commit）；`artifacts/cast115-receiver/AgentOS-CastReceiver-1.0.2.apk` 可本地对照 SHA-256 `ce1bf3f8...`。

## 剩余项

- 五号机 `2020ba9a` 上线后按 `tools/night-regression-3.5.115.md` 补做真机回归并回填 release/roadmap。
- 音频页投屏入口、真实电视/盒子 GENA/字幕/控制兼容、DASH 更多封装/DRM 兼容待后续。