# 3.5.135 发版说明 — 真实低版本 Android 6 兼容（接收端 1.0.8）+ 代理/直投外挂字幕贯通

- 日期：2026-12-30
- 版本：versionCode 426 / versionName 3.5.135
- 平台：Android 8+ / arm64（主线）
- 配套接收端：AgentOS 投屏（CastReceiver）**1.0.8**（versionCode 9，独立仓库 `smalleryuan/debian-app-cast-receiver` 发布）
- 真机状态：**乐视 X500（Android 6.0 / arm64-v8a）运行接收端 1.0.8，协议 86 PASS / 0 FAIL / 0 WARN、字幕 11/11、轨道 OSD/偏好持久化通过；vivo d803a8e7 安装最终 clean 主 App 426 与接收端 release 1.0.8，联合集成 52 PASS / 0 FAIL、recheck 15 PASS / 0 FAIL**；AVD emulator-5554 离线未复测；V2055A、2020ba9a、平板离线未安装未测。

## 本版重点
- **CastMediaProxy 代理路径转发外挂字幕**：`SessionInfo` 新增 `subtitleUrl/subtitleName/subtitleMime/subtitleLang`；代理会话创建时若字幕 URL 为 http/https，登记到同一受控 resources 并以独立 `r/<rid>` 代理 URL 放入 DIDL（不开放任意 URL）；`serveResource` 按字幕类型规范化 UTF-8 输出：VTT → `text/vtt; charset=utf-8`、ASS/SSA → `text/x-ssa; charset=utf-8`、SRT → WebVTT `text/vtt; charset=utf-8`。解码链支持 UTF-8 BOM / UTF-16 BOM、严格 UTF-8、GB18030/Big5 候选打分选优。
- **CastService 代理会话贯通**：新增 `proxyCastInfo(SessionInfo,title)`，在开始代理投屏、切换设备、切换媒体三处向 `DlnaSender.MediaInfo` 传递字幕元数据，代理路径 DIDL 携带 `<agentos:subtitle>`。
- **SiteView 直投/代理页面字幕**：`mediaInfoFrom` 读取字幕字段；注入脚本扫描多 `<track>` 并按中文轨（zh/chi/中文/简/繁 +20）、default（+8）、en（+3）、首个（+2）打分选最佳，输出 `subtitleUrl/subtitleName/subtitleLang/subtitleMime`，忽略 blob/data。
- **LanPortal 字幕状态显示**：`renderSub` 失败优先显示中文原因（无原因时「未返回失败原因」）；旧接收端 `unknown + subtitleSupported=false` 明确提示「状态未知（接收端不支持字幕状态，请升级到 1.0.7+）」，保留文件名/状态前缀。
- **接收端 1.0.8（vc9）**：长按菜单键呼出「音轨 / 字幕」选择 OSD（DPAD 上下高亮、CENTER/ENTER 选中、返回关闭、选中项 ●、可关闭字幕/切换嵌入字幕与音轨、播放不中断、SharedPreferences `track_prefs` 持久化）；编码容错补 BOM（UTF-8/UTF-16LE/UTF-16BE）→ 严格 UTF-8 → GB18030 → Big5 及显式 hint；DIDL 字幕解析/编码/校验/SOAP 校验下沉纯 JVM `:domain`，新增 27 项 JVM 单测；继续失败隔离（坏字幕 failed 不中断视频）。
- **Android 6 真机兼容**：X500 实测协议矩阵 86/86、字幕 11/11（UTF-8/GBK/VTT/ASS/BOM/Big5 ready，404/坏格式 failed 且隔离 PLAYING，none，718，空闲 none）、轨道面板 OSD 与偏好持久化；同机 `com.agentos.vmprobe`（3.6.94/393）全程未触碰。

## 实现位置
- 主 App：`app/build.gradle.kts`（426/3.5.135）、`CastMediaProxy.java`、`CastService.java`、`SiteView.java`、`LanPortal.java`（+216/-40）；构建配置 `artifacts/_build35135.gradle`。
- 接收端（独立仓库 `D:\work\virtual\cast-receiver`，commit `8281868`）：15 文件 +746/−66；`SubtitleTextCodec`、轨道选择 OSD、`PlayerPort`/`CastSession`/`ExoPlayerPort` 轨道接口、`:domain` 纯函数与 JVM 单测、文档与测试工具。

## 验证
- **主机/接收端 1.0.8**：JVM `:domain:test` **27 tests / 0 failures / 0 errors**；X500 Android 6 协议 **86 PASS / 0 FAIL / 0 WARN**；字幕专项 **11/11**；轨道面板长按 MENU 呼出，UI dump 含「音轨 / 字幕」「● und」「字幕：关闭」「● track 0」，DPAD/ENTER/返回可用、播放不中断、偏好落盘 `track_prefs`。
- **X500 视觉/证据**：`artifacts/3.5.135-receiver/ZSSWOR59U8TCSKNF/`（`sub-*-loading.png`、`sub-utf8-srt.png`/`sub-gbk-srt.png`/`sub-vtt.png`/`sub-ass.png`/`sub-bom-srt.png`/`sub-big5-srt.png`/`sub-404.png`/`sub-bad-format.png`、`osd-player-foreground.png`、`osd-track-panel.png`、`osd-track-panel-selected.png`、`logcat-108.txt`）。
- **主 App 3.5.135 clean 426 + d803**：安装 `lastUpdateTime=2026-12-30 09:13:22`，`base.apk` 复核 `192,144,696 B` / SHA-256 `c80bc8d9…b1d7` 一致；LanPortal 集成（收端 1.0.7 与 1.0.8）均 **52 PASS / 0 FAIL**，覆盖 auto 匹配/手动 VTT/ASS/GBK/无字幕/坏字幕/超限/穿越/400/连播/切回/切 PC-Mock-DMR 降级 `unknown/supported=false`/切回恢复 ready；字幕状态与历史 **15 PASS / 0 FAIL**（`/api/cast/status` 五字段 ready/file 与 failed 中文原因、`active=true`、`transport PLAYING`、history 新记录 `path=sub134/clip.mp4`、`source=lanportal`、LanPortal JS 分支齐全）。
- **SiteView/maccms 代理字幕**：PC mock DMR 解析 DIDL 与代理响应 **28 PASS / 0 FAIL**（VTT `text/vtt`、ASS `text/x-ssa`、GBK SRT 转 UTF-8 WEBVTT、`prefer-zh.html` 自动选 `clip.zh.srt`/中文字幕/zh-CN）；代理 GBK 字幕投真实 d803 接收端 1.0.8 端到端 **7 PASS / 0 FAIL**（DIDL `<agentos:subtitle>`/`clip.gbk.srt`，收端 `state=ready name=GBK字幕`，`PLAYING`）。
- **d803 接收端 1.0.8 cue 视觉**：VTT/ASS/GBK 在接收端前景 `PlayerActivity` 的像素截图 `artifacts/3.5.135-integration/d803/shots/d803_135_{vtt,ass,gbk}_cue.png`；recheck 输出 `artifacts/3.5.135-integration/d803/recheck135/d803-recheck135.json`。
- **低扰**：全程媒体音量压到最低/静音；d803、X500 系统 `STREAM_MUSIC` 当前均 `Muted:true / speaker 0`；接收端每次投屏前 `SetVolume 0 / SetMute 1`，收尾 `GetVolume=0 / GetMute=1`。

## 构建
- 主 App clean 离线构建：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35135.gradle --console=plain --no-daemon`，`BUILD SUCCESSFUL`（1m23s，`artifacts/3.5.135-main/clean-build.log`）；APK `build-35135/app/outputs/apk/debug/app-debug.apk`，**192,144,696 B**，SHA-256 `c80bc8d9d23156a1155aeb87a41d4ef4389c0c2ab32674083d53afb82a36b1d7`，MD5 `ddb2b6020b814d6d955216db9360853e`，versionCode 426 / 3.5.135（aapt 复核）。
- 主 App 分卷：`artifacts/apk-parts-3.5.135/`（`apk-manifest.json` + `apk.part0`~`apk.part11`），本地重组 `recombine 192144696 True`。

| 分卷 | 大小(B) | SHA-256 |
| --- | ---: | --- |
| apk.part0 | 16,777,216 | 83ff35ba4abe412071c2e8c8fbea937ecb4b105868f776e1e96c47827b9a4f41 |
| apk.part1 | 16,777,216 | 7f9faa33c577b4f0c03ef2b4be335772dd966b3d012867a7270892dcb4c72834 |
| apk.part2 | 16,777,216 | 9d302bed23459a126e42ded2374a06b97044c9245a708464f8558e4a789db12c |
| apk.part3 | 16,777,216 | 317d59d090b7781d47315b29a2ee6c81a9a2a2c7864684e6e1e06b2201fafa4d |
| apk.part4 | 16,777,216 | 6ddb35dc3856bf4be7ae72dab244ebceb07205a351a8ffa94cf1f4d76b9730a2 |
| apk.part5 | 16,777,216 | 8bb967e1107c4af15627cb2a7a9df970dd2fb1f3a2434e72379c07624ed8f201 |
| apk.part6 | 16,777,216 | 83635ff90f6c644c2c05b0314b8cf333fa14de2b480ce24bb625bbcc33b4bebc |
| apk.part7 | 16,777,216 | 7494518cff496677f6b34b8b2953280644e39d8462fe8ba0cbe929e5917f5d23 |
| apk.part8 | 16,777,216 | b4548bd697ae5362263b6e6f7af6238cdc4c4c0bd7b0a29556c9fb971002e090 |
| apk.part9 | 16,777,216 | a89a19b4fc1f032f6872ddcdabb0ad341c47aee54655df51194d9461ed1c7224 |
| apk.part10 | 16,777,216 | e57933cc9415090e315caeb1703a66a6bf42907e4bf5da053f0633b9ebdbb5e5 |
| apk.part11 | 7,595,320 | 7426a84a5effac9423dbaa558b24174081affcbb8aed514dfb2baa50fca19e9f |

- 接收端 1.0.8 clean release：`gradlew clean assembleRelease --offline --console=plain --no-daemon`，`BUILD SUCCESSFUL`；`AgentOS-CastReceiver-1.0.8.apk` **5,596,020 B**，SHA-256 `5d75ec959cc0f721767d071ace5909c1e193f8b048dc1dbf1aac3fde331bc5bc`，versionCode 9 / 1.0.8（minSdk 21/targetSdk 28，release 回退 debug 证书签名、未开混淆）。

## 发版
- 主 App Gitee Release `v3.5.135`（id `1541793`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.135
- 主 App 附件 13 个（`apk-manifest.json` + `apk.part0`~`apk.part11`，附件 id `4443599/4443601/4443605/4443609/4443612/4443613/4443617/4443623/4443625/4443628/4443636/4443640/4443645`）；匿名逐卷与整包重组校验 `total 192144696 full_sha_ok True all_ok True`（`artifacts/3.5.135-real/release-verify.log`）。
- 旧版清理：已清理 `v3.5.134` 的 13 个旧 APK 分卷附件（`artifacts/3.5.135-real/cleanup-35134.log`，left 0；Release 说明/tag/本地备份保留）；受 Gitee 1GB 附件配额限制先清理后上传。
- 接收端 Gitee Release `castreceiver-v1.0.8`（id `1541744`，commit `8281868`，tag `castreceiver-v1.0.8` 已推）：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.8 （attach_id `4443435`）；匿名下载 5,596,020 B / SHA-256 `5d75ec95…bc5bc` 逐字节一致；仓库 README/docs/VERIFY.md/RELEASE_NOTES 已回填；旧 1.0.0–1.0.7 Release 保留。

## 限制与待补
- AVD `emulator-5554` 本轮离线：主 App 3.5.135 / 接收端 1.0.8 未在 AVD 复测（AVD 为 Android 15 x86_64，不能代表 Android 6 真机；Android 6 以 X500 真机为准）。
- 接收端 1.0.8 Big5/繁体字幕 cue 瞬间未单独截到清晰逐字帧（以 ready + 轨道挂载 + JVM Big5 编码用例为据）；跨 source 轨道偏好自动恢复未实现（偏好同会话/下次启动保留）；部分失败文案（下载超时/编码无法识别/超限/403/剥离续播）代码已实现但本轮未单独构造触发。
- d803 上 SiteView 代理 GBK 字幕已通过 DIDL + 接收端 ready/PLAYING 端到端；该场景接收端前景截图显示 MainActivity「正在播放」，未单独取得 PlayerActivity 的代理字幕 cue 像素帧（直连路径 VTT/ASS/GBK cue 像素帧已在 d803 取得）。
- 接收端 1.0.8 Release APK 未在 X500 上出包后二次覆盖复测（X500 回归使用同构建输出 1.0.8/vc9）；已在 d803 安装最终 release 1.0.8 并完成 52/0 + 15/0 联合集成。
- V2055A 无线 adb 5555 仍超时；2020ba9a、平板 A3FEUN4104H03842 离线，未安装未测。
