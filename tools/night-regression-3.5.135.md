# 夜间真机回归清单与结果（3.5.135 真实 Android 6 兼容 / 接收端 1.0.8）

> 执行时间：2026-12-30（本地）
> 版本：主 App `3.5.135 / versionCode 426`；配套接收端 `1.0.8 / versionCode 9`（独立仓库 `smalleryuan/debian-app-cast-receiver`）。
> 当前状态：**本版核心验证已完成并回填；AVD 离线、V2055A/2020ba9a/平板未上线，相关真机项如实列为待补**。不得用 AVD 结果冒充真机；已执行项见下。

## 0. 物料
- 主 App clean 离线构建：`D:\work\virtual\build-35135\app\outputs\apk\debug\app-debug.apk`，`192,144,696 B`，SHA-256 `c80bc8d9d23156a1155aeb87a41d4ef4389c0c2ab32674083d53afb82a36b1d7`，MD5 `ddb2b6020b814d6d955216db9360853e`（`artifacts\3.5.135-main\clean-build.log`）。
- 主 App 分卷：`artifacts\apk-parts-3.5.135\`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷），本地重组 `recombine 192144696 True`。
- Gitee Release：`v3.5.135`（id `1541793`）https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.135 ；附件 13 个（manifest `4443599` + 12 卷 `4443601/4443605/4443609/4443612/4443613/4443617/4443623/4443625/4443628/4443636/4443640/4443645`）；匿名逐卷/整包重组校验 `total 192144696 full_sha_ok True all_ok True`（`artifacts\3.5.135-real\release-verify.log`）；旧 `v3.5.134` 13 个 APK 分卷附件已清理（`artifacts\3.5.135-real\cleanup-35134.log`，left 0）。
- 接收端最终 release：`artifacts\castreceiver-1.0.8-release\AgentOS-CastReceiver-1.0.8.apk`，`5,596,020 B`，SHA-256 `5d75ec959cc0f721767d071ace5909c1e193f8b048dc1dbf1aac3fde331bc5bc`，vc9 / 1.0.8（clean release 离线构建）；Gitee Release `castreceiver-v1.0.8`（id `1541744`，attach_id `4443435`），匿名校验一致；仓库提交 `8281868`，tag `castreceiver-v1.0.8`。
- 设备：乐视 X500 `ZSSWOR59U8TCSKNF`（Android 6.0 / arm64-v8a，192.168.0.9:49152，同机 `com.agentos.vmprobe` 3.6.94/393 全程未动）、`d803a8e7`（vivo X21A Android 9）；`emulator-5554` 离线；`V2055A` 无线 adb 5555 超时；`2020ba9a`、`A3FEUN4104H03842` 离线未上线。

## 1. 安装 / 版本校验
- [x] `d803a8e7` 安装最终 clean 主 App 3.5.135（426），`base.apk` 复核 `192,144,696 B` / SHA-256 `c80bc8d9…b1d7` 与 clean APK 一致；`lastUpdateTime=2026-12-30 09:13:22`；aapt 复核 versionCode 426 / 3.5.135。
- [x] `ZSSWOR59U8TCSKNF` 安装接收端 1.0.7 release 作基线，后由接收端任务升级 1.0.8/vc9（`lastUpdateTime=2026-12-30 09:36:53`）；同机 `com.agentos.vmprobe` 未触碰/覆盖/启停。
- [x] `d803a8e7` 安装接收端 release 1.0.8/vc9（UI「继续安装」「打开」自动点击，`lastUpdateTime=2026-12-30 09:48:40`）。
- [ ] `emulator-5554` 离线：未安装 3.5.135/1.0.8、未跑 AVD 集成/OSD。
- [ ] `V2055A` 无线 adb 5555 超时：未安装 3.5.135/1.0.8，未补测 3.5.132 队列/86 项关键项与 3.5.133+1.0.6/3.5.134+1.0.7。
- [ ] `2020ba9a`、平板 `A3FEUN4104H03842` 离线：未安装未测。

## 2. 接收端 1.0.8
- [x] JVM 单测 `:domain:test` **27 tests / 0 failures / 0 errors**（DidlParser 11、SubtitleTextCodec 9、SubtitleSpec 2、SoapRouter 5）。
- [x] X500 Android 6.0 真机协议矩阵 **86 PASS / 0 FAIL / 0 WARN**（`artifacts\3.5.135-receiver\ZSSWOR59U8TCSKNF\e2e-results.md`）。
- [x] X500 字幕专项 **11/11**（UTF-8/GBK/VTT/ASS/UTF-8 BOM/Big5 ready；404/坏格式 failed 且视频保持 PLAYING；无字幕 none；InstanceID 非 0 fault 718；空闲 none；`subtitle-e2e.json`）。
- [x] X500 遥控器轨道选择 OSD：长按 `KEYCODE_MENU` 呼出「音轨 / 字幕」面板，UI dump 含 `音轨 ● und`、`字幕：关闭 ● track 0`；DPAD 高亮/ENTER 选中/返回关闭，选择期间播放不中断；SharedPreferences `track_prefs` 持久化（`_panel.xml`、`osd-player-foreground.png`、`osd-track-panel.png`、`osd-track-panel-selected.png`）。
- [x] X500 字幕 OSD 胶囊像素截图：`artifacts\3.5.135-receiver\ZSSWOR59U8TCSKNF\sub-*-loading.png`（加载中）与 `sub-utf8-srt.png`/`sub-gbk-srt.png`/`sub-vtt.png`/`sub-ass.png`/`sub-bom-srt.png`/`sub-big5-srt.png`（已加载）、`sub-404.png`/`sub-bad-format.png`（失败/隔离）。
- [x] `d803a8e7` 接收端 release 1.0.8 + 主 App 3.5.135 联合集成 **52 PASS / 0 FAIL**（10.0.7 亦 52/0）；recheck **15 PASS / 0 FAIL**，VTT/ASS/GBK 接收端前景 `PlayerActivity` cue 像素截图（`artifacts\3.5.135-integration\d803\shots\d803_135_{vtt,ass,gbk}_cue.png`）。
- [ ] Big5 繁体 cue 逐字清晰帧未单独截到；跨 source 轨道偏好自动恢复未实现；部分失败文案未单独构造触发。
- [ ] 接收端 release 1.0.8 未在 X500 出包后二次覆盖复测（同构建 vc9 已回归）；AVD 未复测。

## 3. 主 App 3.5.135 字幕贯通
- [x] `CastMediaProxy` 代理路径转发字幕：DIDL 带 `<agentos:subtitle>`，代理响应 VTT/ASS/GBK 正确；`CastService.proxyCastInfo` 三处贯通；`SiteView` 多 `<track>` 中文优先打分；`LanPortal.renderSub` 中文原因与旧接收端提示。
- [x] d803 LanPortal 集成 52/0（收端 1.0.8）：auto/手动 VTT/ASS/GBK/无字幕/坏字幕/超限/穿越/400/连播/切回/切 PC-Mock-DMR 降级/切回恢复 ready。
- [x] d803 字幕状态/历史 15/0：`/api/cast/status` 五字段 ready/file 与 failed 中文原因、`active=true`、`transport PLAYING`；`/api/cast/history` 新记录 `path=sub134/clip.mp4`/`source=lanportal`；LanPortal JS 分支齐全。
- [x] SiteView/maccms 直投代理字幕（mock DMR）**28 PASS / 0 FAIL**：VTT `text/vtt`、ASS `text/x-ssa`、GBK SRT 转 UTF-8 WEBVTT、`prefer-zh.html` 自动选中文轨。
- [x] SiteView 代理 GBK 字幕投真实 d803 接收端 1.0.8 **7 PASS / 0 FAIL**（DIDL 字幕字段、收端 `state=ready name=GBK字幕`、`PLAYING`）。
- [ ] SiteView 代理字幕在接收端前景 `PlayerActivity` 的 cue 像素帧未单独取得（代理场景截图落在 MainActivity「正在播放」；直连路径 VTT/ASS/GBK cue 像素帧已取得）。
- [ ] 非直连路径的更多组合（如代理 VTT/ASS 投真实接收端、切设备/连播）未逐一实机扩展；核心代理 GBK 端到端已过。

## 4. 低扰与设备状态
- [x] 低扰前提：d803 与 X500 全程媒体静音/0；接收端每次投屏前 `SetVolume 0 / SetMute 1`，结束 `GetVolume=0 / GetMute=1`、`STOPPED`。
- [x] 收尾：d803 `STREAM_MUSIC Muted:true / speaker 0`，X500 `Muted:true / speaker 0`；无长时外放。

## 5. 旧累积项（按夜间清单继续跟踪）
- [ ] Android 8 / API<28 接收端 GIF 首帧降级真机验证（X500 Android 6 本轮仅跑协议/字幕/轨道 OSD，未跑 GIF 图片专项）。
- [ ] KBUSQGGE998HH6R4 上线后补测 3.5.111~3.5.135。
- [ ] 真实电视/盒子对 GENA、字幕、控制、图片、DASH 的兼容性抽查。
- [ ] 2020ba9a / 平板 / V2055A 上线后补齐安装与真机 E2E、3.5.132 队列/86 项关键补测与 3.5.133~3.5.135 补测。

## 6. 结论
- 接收端 1.0.8 在乐视 X500 Android 6 真机完成协议 86/0/0、字幕 11/11、轨道选择 OSD/偏好持久化、27 项 JVM 单测；主 App 3.5.135 在 d803 上与接收端 release 1.0.8 完成 52/0、15/0、代理 mock 28/0、代理真实收端 7/0；双 Gitee Release 已发布、旧附件已清理、匿名逐卷/整包重组校验通过。
- AVD 离线、V2055A/2020ba9a/平板未上线、Big5 字形帧、跨 source 偏好自动恢复、代理 cue 像素帧等缺项均如实列为待补，不视为已通过。
