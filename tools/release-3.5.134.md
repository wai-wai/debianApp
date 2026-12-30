# 3.5.134 发版说明 — LanPortal 共享文件夹视频投屏外挂字幕（SRT/VTT/ASS/SSA）+ 接收端 1.0.7

- 日期：2026-12-30
- 版本：versionCode 425 / versionName 3.5.134
- 平台：Android 8+ / arm64（主线）
- 配套接收端：AgentOS 投屏（CastReceiver）**1.0.7**（versionCode 8，独立仓库 `smalleryuan/debian-app-cast-receiver` 发布）
- 真机状态：**AVD emulator-5554（Android 15 x86_64）与在线真机 d803a8e7 已安装最终 clean 主 App 3.5.134（425）并逐机核对 `base.apk` 哈希一致，端到端集成 51 + 52 = 103 PASS / 0 FAIL**；两机集成时接收端为同代码 1.0.7 debug 包（7,080,684 B / `48DC0877…6928F3`），最终 release APK 5,586,945 B / `0844c8c8…a1184` 未在设备覆盖冒烟（设备让位主 App clean 复测）；V2055A ping 可达但 adb 5555 仍超时未补测；2020ba9a、平板 A3FEUN4104H03842 离线未安装未测。

## 本版重点
- **LanPortal 共享文件夹视频投屏外挂字幕**：视频预览页投屏面板新增「外挂字幕」下拉与状态行，默认 `auto` 自动匹配同目录字幕（中文 tag 分组优先于无 tag 同名，再其他 tag；组内 `srt > vtt > ass > ssa`，同分按小写字典序，≤2 MiB），下拉显示匹配文件名或「未找到」；可选「无字幕」或手动选择任一合法字幕；超 2 MiB / 路径穿越 / 不存在 / 不支持扩展名返回中文 400 且不发起投屏。
- **DLNA 字幕元数据与独立字幕通道**：视频且选定字幕时 DIDL-Lite 追加 `xmlns:agentos="https://agentos.local/ns/dlna-subtitle/1/"` 与 `<agentos:subtitle url type name lang encoding="auto"/>`；无字幕/图片/音频与 1.0.6 逐字节兼容。字幕 URL `/castmedia/<mediaToken>/subtitle/<subToken>/<urlEncodedFileName>`，独立 subToken、仅当前 active 直连会话、仅同目录登记文件名、仅 GET/HEAD、仅 LAN、拒绝路径穿越；`application/octet-stream` 无 charset、Content-Length 精确；越权/篡改/换文件名/stop 后 403/404。
- **API 回显与状态查询**：`/api/cast/start`、`/api/cast/status` 回显 `subtitleMode/subtitleName/subtitleState/subtitleError/subtitleSupported`，不返回字幕 URL/token；状态经接收端 `GetAgentOSSubtitleStatus` 短缓存（800ms 超时非阻塞）查询，旧接收端或失败降级 `unknown + subtitleSupported:false`，不中断视频。
- **播放流程贯通**：开始投屏/切设备保留当前字幕选择；连播 `auto` 重匹配、`none` 保持、手动文件切下一集清 `none`；图片/音频固定 `none`。本地浏览器 `<track>` 与 maccms 逻辑未改。
- **接收端 1.0.7（vc8）**：DIDL 任意前缀 `<subtitle>`、`CaptionInfoEx`/字幕 MIME `<res>` 兜底，仅 http/https，相对 URL best-effort，扩展名推断 MIME；后台下载（2s 连接/3s 读取/2 MiB/最多 2 跳）、BOM→严格 UTF-8→GB18030 转 UTF-8、格式校验、Media3 `SingleSampleMediaSource + MergingMediaSource` 挂载；字幕失败仅 failed+中文原因视频照常，解析类错误剥离字幕续播一次；中文居中 OSD「字幕加载中/已加载/加载失败」与 DiagLog；AVTransport `GetAgentOSSubtitleStatus` 返回小写 `none/loading/ready/failed`（空闲不 500、InstanceID≠0 → 718），动作/状态变量写入 SCPD。

## 实现位置
- 主 App：`app/build.gradle.kts`（425/3.5.134）、`app/src/main/java/com/agentos/vmprobe/DlnaSender.java`、`CastService.java`、`LanCastBridge.java`、`LanPortal.java`、`MainActivity.java`（6 文件 +517/-33）；构建配置 `artifacts/_build35134.gradle`。
- 接收端（独立仓库 `D:\work\virtual\cast-receiver`，commit `36f37db`）：16 文件 +764/-20，新增 `SubtitleLoader.kt`、`domain/.../SubtitleSpec.kt`；修改 `CastSession.kt`、`SoapRouter.kt`、`SoapResponses.kt`、`SoapParser.kt`、`DeviceDescriptionDoc.kt`、`ExoPlayerPort.kt`、`PlayerActivity.kt`、`MainActivity.kt`、`DiagLog.kt`、`values/strings.xml`、`values-zh/strings.xml`、`app/build.gradle.kts`、文档与 E2E 工具。

## 验证
- **主机侧**：DIDL/匹配/安全 harness **19 pass / 0 fail**；DEX 常量 13 项命中；修复 auto 匹配含扩展名 stem 的 bug。
- **接收端 1.0.7 单机（emulator-5554）**：字幕专项 **9/9 符合预期**（utf8-srt/gbk-srt/vtt/ass ready；404「字幕文件不存在（HTTP 404）」；bad-format「字幕文件格式不支持或已损坏」；no-subtitle none；InstanceID≠0 fault 718；idle none）；兜底探针 3/3 ready；旧 1.0.6 E2E **86 PASS / 0 FAIL / 0 WARN**（`artifacts/3.5.134-receiver/emulator-5554/subtitle-e2e-report.md`、`e2e-results.md`）。
- **端到端集成（最终 clean 主 App 425 + 接收端 1.0.7 debug 同代码）**：AVD **51 PASS / 0 FAIL**、真机 d803 **52 PASS / 0 FAIL**（合计 **103 PASS / 0 FAIL**）；真实 LanPortal HTTP + 接收端 UPnP SOAP，覆盖下拉/9 处 JS 连线、auto 中文优先、手动 VTT/ASS/GBK、none/无候选、坏字幕 failed 中文错误且视频 PLAYING、超 2MiB/穿越/缺失/错误扩展名 400 不启动、DIDL 字幕 URL 与独立 32 位 token、免认证 GET/HEAD 字节/长度/类型、篡改/换名/穿越/401/stop 后 404、start/status 不泄露 token、连播重匹配与手动清 none、同机 stop→start 保留、d803 切 `PC-Mock-DMR` 降级 `unknown/supported=false` 切回恢复 ready（`artifacts/3.5.134-integration/INTEGRATION-REPORT.md`、`avd/integration-results-clean425.json`、`d803/integration-results-clean425.json`）。
- **视觉证据**：AVD `avd_s1_auto_cue.png`（自动匹配中文 cue）、`avd_S5_vtt_cue.png`、`avd_S6_ass_cue.png`、`avd_s2_none_cue.png`；`avd/recheck/gbk_cue_visual.png`（GBK 中文 cue）与 `gbk-recheck.log`；真机 d803 `d803_s1_auto_cue.png`（SRT cue）。
- **低扰**：开测前两机 `STREAM_MUSIC` 静音/0（AVD streamVolume 0/Muted true；d803 Muted true、speaker 当前 0）；每次投屏前接收端 `SetVolume 0 / SetMute 1`；结束两机 `GetVolume=0 / GetMute=1`，设备媒体音量保持静音/0；全程短时静音验证，无长时外放。
- **安装与版本**：emulator-5554 与 d803a8e7 安装最终 clean 主 App 425，逐机 pull `base.apk` 复算 192,128,316 B / SHA-256 `791967dd…67c6e` 一致；两机接收端 1.0.7/vc8 debug 7,080,684 B / `48DC0877…6928F3`。V2055A 在线但无线 adb 5555 超时（仍 423/3.5.132 + 1.0.5）；2020ba9a、平板离线未装。

## 构建
- 主 App clean 离线构建：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35134.gradle --console=plain --no-daemon`，`BUILD SUCCESSFUL`（`artifacts/3.5.134-main/clean-build.log`）；APK `build-35134/app/outputs/apk/debug/app-debug.apk`，**192,128,316 B**，SHA-256 `791967dd54b2b096d081599b7f545b21243b80a06c473aed1eb61eb012167c6e`，MD5 `7a87e810c87af290b067c5c3da5d2bf2`，versionCode 425 / 3.5.134（aapt 复核）。
- 主 App 分卷：`artifacts/apk-parts-3.5.134/`（`apk-manifest.json` + `apk.part0`~`apk.part11`），本地重组 `recombine 192128316 True`。

| 分卷 | 大小(B) | SHA-256 |
| --- | ---: | --- |
| apk.part0 | 16,777,216 | 45c26b9bc05769f92b376057703daf5fb9c0733ed1154c8c55ec1e0e2a404aec |
| apk.part1 | 16,777,216 | 1e4467817ac15aab2deaec91be6bf30b68d1ed1c014d6e51ed0e51f64c339b51 |
| apk.part2 | 16,777,216 | f90c45f7f83380f1b6295a3142ee1232527204b3841fcac34db04f0f5e1a72a0 |
| apk.part3 | 16,777,216 | b27b86701632836a19a812a8bf21de5f44f4c40c92e476d2d33cdac1d538b425 |
| apk.part4 | 16,777,216 | ffde3275a00f84d355c7ebdffbe77251119e153805c92f61a52ab4bc4722be99 |
| apk.part5 | 16,777,216 | ca91f43d72445d6e23ecc7e9a0f5ab59eeb7ebb39a9990fa46babfc61210cb0f |
| apk.part6 | 16,777,216 | 9ae495371ec52dce2b996504fd20e53c18e23ee787dbc2a06a7e784278e745a0 |
| apk.part7 | 16,777,216 | ff78dd731e0b59a9eaf9ea53f6d12cf720b8a08ce85fdab36e591b0411f90335 |
| apk.part8 | 16,777,216 | e96c27b48f0d05373614df74b8e64d0207d37ededbfb19f8c9f1c77c4adcfe98 |
| apk.part9 | 16,777,216 | d97982626161a5e89a7a3fc3984ac90eaab12aa7bd8d83b478f91fbb46d59406 |
| apk.part10 | 16,777,216 | c12f8be2e328b1211f34145d3e154c961e68e5d09ee1c5dcb58ec1584ed3007d |
| apk.part11 | 7,578,940 | 73d66f934097a7fee65d59e47c943fed57cbdcdc29ad5e482d29ffd4c64c5b74 |

- 接收端 1.0.7 clean release：`gradlew clean assembleRelease --offline --console=plain --no-daemon`，`BUILD SUCCESSFUL`（2m36s，日志 `artifacts/castreceiver-1.0.7-release-build.log`）；`AgentOS-CastReceiver-1.0.7.apk` **5,586,945 B**，SHA-256 `0844c8c8c374ff6d04f07464c673738aa914b0bfa07ebed2d026889f655a1184`，versionCode 8 / 1.0.7（minSdk21/targetSdk28，release 回退 debug 证书签名、未开混淆）。

## 发版
- 主 App Gitee Release `v3.5.134`（id `1541380`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.134
- 主 App 附件 13 个（`apk-manifest.json` + `apk.part0`~`apk.part11`，附件 id `4442258/4442268/4442269/4442272/4442273/4442276/4442279/4442280/4442281/4442282/4442291/4442297/4442298`）；匿名逐卷下载与整包重组校验 `total 192128316 full_sha_ok True all_ok True`（日志 `artifacts/3.5.134-real/release-verify.log`）。
- 旧版清理：已清理 `v3.5.133` 的 13 个旧 APK 分卷附件（日志 `artifacts/3.5.134-real/cleanup-35133.log`，left 0；Release 说明/tag/本地备份保留）；受 Gitee 1GB 附件配额限制先清理后上传。
- 接收端 Gitee Release `castreceiver-v1.0.7`（id `1541367`，commit `36f37db`，tag `castreceiver-v1.0.7` 已推）：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.7 （attach_id `4442238`）；匿名下载 5,586,945 B / SHA-256 `0844c8c8…a1184` 一致。仓库 README/docs/VERIFY.md/RELEASE_NOTES 已回填；按 1.0.6 惯例仅挂 APK 附件、notes 写发布正文、旧 release 未清理。

## 限制与待补
- 字幕 OSD 胶囊（加载中/已加载/加载失败）像素截图本轮未取得（坏字幕失败瞬间截图落在接收端 MainActivity）；状态/中文错误经 SOAP/`/api/cast/status`/logcat 验证，像素级 OSD 留待前台播放器补拍。
- 真机 d803 仅 SRT 取得中文 cue 画面；VTT/ASS/GBK 在 d803 状态 ready + PLAYING，画面与 cue logcat 在 AVD 取得（AVD 有 VTT/ASS/GBK cue 视觉）。
- Android 15 AVD 快速 stop→start 存在既有 `CastService` FGS 超时竞态（非字幕改动；集成脚本已等待服务销毁再启动，103 项全过）；模拟器快速连续投屏曾一次 `Detaching surface timed out`（`subtitleRelated=false`），fresh 复测视频正常。
- 非直连 `CastMediaProxy` 路径未转发字幕字段（LanPortal 直连主路径已验证），代理回退带字幕需后续补。
- 接收端 1.0.7 未写 JVM 单测；超时/403/编码无法识别/超限/剥离续播文案未单独触发；1.0.7 clean release APK 本轮未在设备覆盖安装冒烟（同代码 debug 已跑 9+3、旧 E2E 86/0/0、集成 103 PASS），待设备空闲补跑；Big5 未覆盖。
- V2055A ping 可达但无线 adb 5555 仍超时（仍 423/3.5.132 + 1.0.5，离线前音量已置 0）；需人工解锁并恢复无线 adb 后补装补测 3.5.133+1.0.6 与 3.5.134+1.0.7；2020ba9a、平板 A3FEUN4104H03842 离线未安装未测。
