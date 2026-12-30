# 夜间真机回归清单与结果（3.5.134 投屏外挂字幕 SRT/VTT/ASS/SSA / 接收端 1.0.7）

> 执行时间：2026-12-30（本地）
> 版本：主 App `3.5.134 / versionCode 425`；配套接收端 `1.0.7 / versionCode 8`（独立仓库 `smalleryuan/debian-app-cast-receiver`）。
> 当前状态：**本版核心验证已完成并回填；V2055A 无线 adb 仍超时、2020ba9a/平板离线，相关真机项如实列为待补**。不得用 AVD 结果冒充真机；已执行项见下。

## 0. 物料
- 主 App clean 离线构建：`D:\work\virtual\build-35134\app\outputs\apk\debug\app-debug.apk`，`192,128,316 B`，SHA-256 `791967dd54b2b096d081599b7f545b21243b80a06c473aed1eb61eb012167c6e`，MD5 `7a87e810c87af290b067c5c3da5d2bf2`（`artifacts\3.5.134-main\clean-build.log`）。
- 主 App 分卷：`artifacts\apk-parts-3.5.134\`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷），本地重组 `recombine 192128316 True`。
- Gitee Release：`v3.5.134`（id `1541380`）https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.134 ；附件 13 个（manifest `4442258` + 12 卷 `4442268/4442269/4442272/4442273/4442276/4442279/4442280/4442281/4442282/4442291/4442297/4442298`）；匿名逐卷/整包重组校验 `total 192128316 full_sha_ok True all_ok True`（`artifacts\3.5.134-real\release-verify.log`）；旧 `v3.5.133` 13 个 APK 分卷附件已清理（`artifacts\3.5.134-real\cleanup-35133.log`，left 0）。
- 接收端最终 release：`artifacts\castreceiver-1.0.7-release\AgentOS-CastReceiver-1.0.7.apk`，`5,586,945 B`，SHA-256 `0844c8c8c374ff6d04f07464c673738aa914b0bfa07ebed2d026889f655a1184`，vc8 / 1.0.7（clean release 离线构建）；Gitee Release `castreceiver-v1.0.7`（id `1541367`，attach_id `4442238`），匿名校验一致；仓库提交 `36f37db`，tag `castreceiver-v1.0.7`。
- 设备：`emulator-5554`（AVD Android15 x86_64）、`d803a8e7`（vivo X21A Android9）；`V2055A` ping 可达但无线 adb 5555 超时（仍 423/3.5.132 + 1.0.5）；`2020ba9a`、`A3FEUN4104H03842` 离线未上线；未触碰 X500（`ZSSWOR59U8TCSKNF`）。

## 1. 安装 / 版本校验（AVD + 真机）
- [x] `emulator-5554` 安装最终 clean 主 App 3.5.134（425），`base.apk` 复核 `192,128,316 B` / SHA-256 `791967dd…67c6e` 与 clean APK 一致（`artifacts\3.5.134-integration\emulator-5554-base-clean.apk`）。
- [x] `d803a8e7` 安装最终 clean 主 App 3.5.134（425）成功（vivo「继续安装」bounds 中心 540,2118，安装完成点「完成」；lastUpdateTime `2026-12-30 08:16:50`）；`base.apk` 复核 `192,128,316 B` / SHA-256 `791967dd…67c6e` 一致（`artifacts\3.5.134-integration\d803a8e7-base-clean.apk`）。
- [x] `emulator-5554`、`d803a8e7` 接收端均已装 1.0.7/vc8（集成时为 debug 7,080,684 B / `48DC0877…6928F3`，与单机/集成同代码）；最终 release APK 5,586,945 B / `0844c8c8…a1184` 未覆盖冒烟（设备让位主 App clean 复测），待设备空闲补跑。
- [ ] `V2055A` 无线 adb 5555 超时：未安装 3.5.134/1.0.7，未补测 3.5.133+1.0.6；需人工亮屏解锁并恢复无线 adb 后补 3.5.133+1.0.6 与 3.5.134+1.0.7。
- [ ] `2020ba9a`、平板 `A3FEUN4104H03842` 离线：未安装未测。

## 2. 主 App 3.5.134 外挂字幕 + 接收端 1.0.7 端到端集成
- [x] 主机 harness 19 pass / 0 fail（DIDL/匹配/安全）；DEX 常量 13 项命中（`artifacts\3.5.134-main\validate`、`dex-strings.txt`）。
- [x] 接收端 1.0.7 emulator 单机字幕专项 **9/9 符合预期**；兜底探针 3/3 ready；旧 1.0.6 E2E **86 PASS / 0 FAIL / 0 WARN**（`artifacts\3.5.134-receiver\emulator-5554\subtitle-e2e-report.md`、`e2e-results.md`）。
- [x] AVD `emulator-5554` 集成 **51 PASS / 0 FAIL**；真机 `d803a8e7` 集成 **52 PASS / 0 FAIL**（合计 **103 PASS / 0 FAIL**），真实 LanPortal HTTP API + 接收端 UPnP SOAP（`artifacts\3.5.134-integration\INTEGRATION-REPORT.md`、`avd/integration-results-clean425.json`、`d803/integration-results-clean425.json`）。
- [x] 字幕面板/协议/安全：下拉与 9 处 JS 连线；auto 中文优先匹配与默认值；手动 VTT/ASS/GBK；none/无候选；坏字幕 failed 中文错误且视频 PLAYING；超 2MiB/路径穿越/缺失/错误扩展名 400 中文错误不启动；DIDL 携带字幕 URL 与独立 32 位 mediaToken/subToken；免认证 GET/HEAD 字节/长度/Content-Type 精确；篡改 token/换文件名 404、穿越 403、API 401、stop 后旧 URL 404；start/status 不泄露 URL/token；列表连播 auto 重匹配、手动清 none；同机 stop→start 保留字幕；d803 切 `PC-Mock-DMR` 保留字幕并降级 `unknown/supported=false`，切回真接收端恢复 ready。
- [x] 视觉证据：AVD `avd_s1_auto_cue.png`（自动匹配中文 cue）、`avd_S5_vtt_cue.png`（VTT）、`avd_S6_ass_cue.png`（ASS）、`avd_s2_none_cue.png`（无字幕）、`avd/recheck/gbk_cue_visual.png`（GBK 中文 cue）；真机 d803 `d803_s1_auto_cue.png`（自动匹配中文 cue）。
- [ ] 字幕 OSD 胶囊（加载中/已加载/加载失败）未取得前台播放器像素截图；状态/中文错误经 SOAP/API/logcat 验证，待前台补拍。
- [ ] 真机 d803 仅 SRT 取得 cue 画面；VTT/ASS/GBK 在 d803 状态 ready+PLAYING，画面与 cue logcat 在 AVD 取得。
- [ ] 非直连 `CastMediaProxy` 路径未转发字幕字段；本地浏览器 `<track>` 与 maccms 逻辑未改未回归。
- [ ] 接收端 1.0.7 未写 JVM 单测；超时/403/编码无法识别/超限/剥离续播文案未单独触发；Big5 未覆盖；release APK 未设备覆盖冒烟。

## 3. 低扰与设备状态
- [x] 低扰前提：开测前 AVD 与 d803 媒体音量（STREAM_MUSIC）压到 0/静音（AVD `streamVolume:0 / Muted:true`；d803 `Muted:true`、speaker 当前 0 / 默认 10）；每次投屏前接收端 `SetVolume 0 / SetMute 1`；全程短时静音验证、无长时间外放。
- [x] 收尾：两机投屏均 stop（`/api/cast/status active:false`，字幕字段 none；`CastService` 计数 0）；emulator 媒体音量 0/Muted true；d803 Muted true、speaker 0；接收端两机 `GetVolume=0 / GetMute=1`（`artifacts\3.5.134-integration\final_vol_check.py` 输出）。
- [ ] V2055A 离线前音量已置 0，基线 10 无法回读；上线后需复核并保持静音后补测。

## 4. 旧累积项（按夜间清单继续跟踪）
- [ ] Android 8 / API<28 接收端 GIF 首帧降级真机验证。
- [ ] KBUSQGGE998HH6R4 上线后补测 3.5.111~3.5.134。
- [ ] 真实电视/盒子对 GENA、字幕、控制、图片、DASH 的兼容性抽查。
- [ ] 2020ba9a / 平板 / V2055A 上线后补齐安装与真机 E2E、3.5.133+1.0.6 与 3.5.134+1.0.7 补测。

## 5. 结论
- 主 App 3.5.134 LanPortal 共享文件夹视频投屏外挂字幕（SRT/VTT/ASS/SSA）与接收端 1.0.7 在最终 clean 主 App 425 上完成 AVD 51 + 真机 d803 52 = **103 PASS / 0 FAIL**；接收端单机字幕 9/9、兜底 3/3、旧 E2E 86 PASS；双 Gitee Release 已发布、旧附件已清理、匿名逐卷/整包重组校验通过。
- V2055A 无线 adb 超时、2020ba9a/平板离线、OSD 胶囊像素截图、release 覆盖冒烟、JVM 单测、代理字幕等缺项均如实列为待补，不视为已通过。
