# 3.5.127 发版说明 — maccms 播放页 / 投屏兜底增强

- 日期：2026-12-29
- 版本：`versionCode 418 / versionName 3.5.127`
- 平台：Android 8+ / arm64（主线）
- 真机状态：**本轮真机测试留晚上，未触碰在线 X500**；软件闭环基于 AVD 3.5.127 + PC Mock DMR 与 origin 测试页完成（`siteview_127_e2e.py` 14/14 PASS）。

## 本版重点
- **自动下一集页面级兜底**：当播放页没有 `__agentosGoNext`（非标准/自定义播放器）或 dplayer 返回 `next_fail`（`notdirect` / `nonext` / 解析失败等，典型如 DASH `.mpd`）时，不再直接中断投屏，而是自动探测页面下一集入口并兜底续播：
  - 优先读取 `MacPlayer.PlayLinkNext` / `player_aaaa.link_next` 或按 maccms `/play/id/{id}/sid/{sid}/nid/{nid}.html` 生成下一集地址；也识别 `rel=next`、可见「下一集/下集/下一话/下一期/Next」链接及 maccms 剧集列表中 `nid=当前+1` 的链接。
  - 找到站内下一集 URL：保留当前投屏会话自动跳转到下一集页面（不触发 `stopCastForNavigation`），`onPageFinished` 后轮询捕获新媒体，捕获到不同且受支持的片源（HLS/MP4/DASH/FLV/MKV）后调用 `switchCastTo` 无缝切换；外部域名/同地址/超时给出中文错误并收尾。
  - 仅有可点击的「下一集」按钮（SPA 播放器原地换集）：自动点击并轮询页面媒体变化，发现新媒体后切换投屏。
  - 没有可识别下一集入口或兜底超时：中文提示后停止投屏并回到本地播放，不把投屏状态留在半途。
  - 下一集按钮可用性探测同步兼容无 `__agentosNextState` 的页面（`PlayLinkNext`/`link_next`、maccms URL 递增、DOM 下一集控件），通知栏/控制面板的「下一集」在兜底页面也可用。
- **播放页无法捕获媒体 URL 时的友好提示**：区分 4 类场景给出可操作中文提示，不再只报「未检测到视频」：
  - 第三方解析/跳转地址（`MacPlayer.PlayUrl` / `player_aaaa.url` 非直链）：提示检测到的解析地址，等待解析完成/切线路（HLS/MP4 直链）后重试。
  - `blob:/data:` MSE 播放：提示先缓冲几秒/切清晰度或 HLS/MP4。
  - 捕获到不支持扩展：显示具体扩展名并列出当前支持格式。
  - 页面无媒体：提示先播放 2~3 秒或等待解析源完成。
- **常见解析源 / 聚合播放器兼容**：`scanMedia` 新增解析地址解包 `unwrapMediaUrl`（最多 3 层解码 `url/v/vid/src/playurl/mp4/m3u8/video` 参数，支持 percent-encoded 整串），并补充 `video > source`、`artplayer.url/option.url/video`、`videojs.currentSrc()`、`plyr.media`、`__agentosPlayers`、`meta og:video/contentUrl` 等捕获源；`parserUrl` 随扫描输出用于中文诊断提示。

## 实现位置
- `app/src/main/java/com/agentos/vmprobe/SiteView.java`
  - 脚本捕获：`unwrapMediaUrl`、`addSmart`、`video source`、`artplayer`/`videojs`/`plyr`/`__agentosPlayers`、`meta video`、`parserUrl`。
  - 中文诊断：`captureFailureMessage(o, info)`，替换 `handleCaptured` 中旧版硬编码提示。
  - 自动连播兜底：新增 `GENERIC_NEXT_PROBE_JS`、`tryAutoNextFallback(reqGen, reason)`、`pollAutoNextFallbackCapture(reqGen, attempt)`；`onPageStarted` 放行兜底导航、`onPageFinished` 触发轮询；`invokePlayerGoNext` 无 `__agentosGoNext` 与 `next_fail`（非 busy）时进入兜底；`maybeRefreshNextAvailability` 兼容通用下一集入口；`startAutoNextRequest`/`failAutoNext`/`clearCastLocalUi`/`switchCastTo` 重置兜底状态。
  - 状态字段：`castAutoNextFallbackTried / castAutoNextNavPending / castAutoNextNavUrl`。
- `app/build.gradle.kts`：`versionCode 418 / versionName 3.5.127`；构建配置 `artifacts/_build35127.gradle` 指向 `build-35127`。
- 测试页（origin 8766 `/page127/*` 托管，自动带 `cast_auth=ok`）：`artifacts/cast118-test/share/fallback-ep1.html`、`fallback-ep2.html`（DASH）、`fallback-click-ep1.html`、`parser-only.html`、`no-media.html`、`parser-wrap.html`；`artifacts/cast111-test/origin_server.py` 新增 `/page127/` 静态页路由。

## 验证（AVD emulator-5554 + PC Mock DMR 49155，Android 15，3.5.127 vc418）
- 环境：AVD `com.agentos.vmprobe` 418/3.5.127；Mock DMR 49155 以 `CAST_FETCH_REWRITE=10.0.2.15:8170=127.0.0.1:8170` + `CAST_CALLBACK_REWRITE=10.0.2.15:8180=127.0.0.1:8180`、`adb forward tcp:8170 tcp:8170`、`tcp:8180 tcp:8180` 启动；测试页从 `http://192.168.0.63:8766/page127/` 加载（同源 Cookie/Referer，投屏代理拉流可校验）。
- **`siteview_127_e2e.py`：14/14 PASS**（日志 `artifacts/3.5.127-real/siteview-127-e2e.log`、`console.log`）：
  1. 非标准播放器 EP1（无 `__agentosGoNext`）投屏到手动 Mock DMR 成功；触发 `/debug/finish` 自然播完后日志出现 `auto-next __agentosGoNext unavailable: nofn, trying page fallback` → `auto-next fallback navigate to .../page127/fallback-ep2.html` → `auto-next fallback captured new media attempt=0 kind=dash`，UI 显示 `投屏中` + 新标题 `127 兜底自动下一集 EP2 DASH` + `自动连播下一集`（截图 `127-01`~`03`）。
  2. 无链接 SPA 页面（仅「下一集」按钮原地换集）自然播完后 `auto-next fallback clicked next control label=下一集` → `captured new media attempt=1 kind=mp4 url=...cast-test.mp4?ep=2`，页面标题/UI 变为 `127 SPA 按钮 EP2`、继续 `投屏中`（截图 `127-04`~`05`）。
  3. 解析源无直链页：`无法投屏` 弹窗显示「检测到解析/跳转地址（https://jx.example.com/player?vid=abc），尚未解析出可直接投屏的媒体流…」中文建议（截图 `127-06`）。
  4. 无媒体页：弹窗显示「未在当前页面检测到正在播放的视频…等待 2~3 秒」中文建议（截图 `127-07`）。
  5. 解析地址包裹真实 m3u8：自动解包后弹出设备选择，投屏成功显示 `投屏中` + `127 解析源包裹直链`（截图 `127-08`）。
- 日志证据：`logcat-fallback-nav.txt`、`logcat-fallback-click.txt`；截图 `127-01-ep1-page.png`~`127-08-parser-unwrapped-casting.png`；文本 dump `127-03-texts.txt`。
- 真机回归留晚上（见 `tools/night-regression-3.5.127.md`），未触碰在线 X500。

## 构建
- clean 离线构建：`artifacts/3.5.127-clean-assemble.log`（`BUILD SUCCESSFUL in 24s`）；APK `build-35127/app/outputs/apk/debug/app-debug.apk`，`192,077,957 B`，SHA-256 `cf83500060bee4f7b8aeb15aa8c1e194a31a8541fe4336a7a5eeabad7b76c1ec`。
- 分卷：`artifacts/apk-parts-3.5.127/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷 16MB + 尾部 `7,528,581 B`），本地重组校验 `recombine 192077957 True`。

| 分卷 | 大小(B) | SHA-256 |
| --- | ---: | --- |
| apk.part0 | 16,777,216 | `24d93241c6d2abd7b020dcd96e885538d85d8ac9e70fbbe1996ed7bc6bc6ca03` |
| apk.part1 | 16,777,216 | `4d6005a1e492e761bb8170ac438a7954eb2228c3dbe5f0c089da0e33a02b5647` |
| apk.part2 | 16,777,216 | `eebec8bae2da2c61590ae1d5ba1d30029a125e41b812674fc294af3b2ba860b0` |
| apk.part3 | 16,777,216 | `459ee5826569aaa290561098788490a98d4006fdf3d021611008cd014a61b80a` |
| apk.part4 | 16,777,216 | `4a9dba77110d3aa7fa4e1aade272ede328d233faeb5b12dc4424c9bc6b2869ae` |
| apk.part5 | 16,777,216 | `0a6e4fa52da4092ba8224ce86830f116217f22ccd81ec5a691c7cabd2d4923c1` |
| apk.part6 | 16,777,216 | `9d57daf0c173d5531572783327920f23bf5d1bac258bf6f69b42286d987b972c` |
| apk.part7 | 16,777,216 | `5eebd737895c7cdb834a7236fbfa4b4564b7d420607d32de8e2152a1f30fe41c` |
| apk.part8 | 16,777,216 | `60ecbf29e9bf24a72b60f395ecfd13a6f07e31a15bb3bd95da6cf57feb0e81e2` |
| apk.part9 | 16,777,216 | `f6c05b34c613f4d5e82f9bf14e9849605641b3ab9e5d9fe8854d0de8526806cf` |
| apk.part10 | 16,777,216 | `1913bf7a35481531ed4c146430c455cae3c0478c40c92187a500850ac5fc2632` |
| apk.part11 | 7,528,581 | `12ab41d9e08135074e43be190dfa679651364ca4bbefa19b13bccfdd0a86be51` |

## 发版
- Gitee Release `v3.5.127`（id `1535665`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.127
- 附件 13 个（`apk-manifest.json` + `apk.part0`~`apk.part11`，附件 id `4422881/4422892/4422893/4422898/4422900/4422901/4422904/4422908/4422913/4422912/4422915/4422916/4422917`）；匿名逐卷下载与整包重组校验 `total 192077957 full_sha_ok True all_ok True`（日志 `artifacts/3.5.127-real/release-verify.log`）。
- 旧版清理：已清理 `v3.5.126` 的 13 个旧 APK 分卷附件（编辑页附件数 13 → 0），Release 说明/tag/本地备份保留；受 Gitee 1GB 附件配额限制，先清理旧附件再上传并校验通过。

## 真机待补（晚上统一执行）
- 见 `tools/night-regression-3.5.127.md`：四机/平板安装 3.5.127（vc418）；maccms 真实播放页（dplayer/解析源/非标准播放器/DASH）自动下一集兜底、无法捕获提示、常见解析源兼容、既有投屏控制/轮播/连播不回归。