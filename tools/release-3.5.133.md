# 3.5.133 发版说明 — 模板队列收尾增强、接收端 1.0.6 适配与低扰音量回归

- 日期：2026-12-30
- 版本：versionCode 424 / versionName 3.5.133
- 平台：Android 8+ / arm64（主线）
- 配套接收端：AgentOS 投屏（CastReceiver）**1.0.6**（versionCode 7，独立仓库 `smalleryuan/debian-app-cast-receiver` 发布）
- 真机状态：**AVD emulator-5554（Android 15 x86_64）与在线真机 d803a8e7 已安装最终 clean 主 App 3.5.133（424）与接收端最终 release 1.0.6（vc7），`base.apk` 哈希与 clean/附件一致，并完成队列/控制/音量/协议验证**；2020ba9a 本轮因低电 adb 离线未安装最终包、未跑最终 release E2E；平板 A3FEUN4104H03842、V2055A 未上线，已列入待补清单。

## 本版重点
- **3.5.132 安装队列收尾增强**
  - 任务列表支持查看/复制/导出失败任务日志（对话框含任务信息、状态、时间、中文原因、过程与三段 rootfs 日志：`/var/log/agentos-tpl-<key>-apt.log`、`/tmp/agentos-tpl-<key>-after.log`、`/tmp/agentos-tpl-<key>.log`）。
  - 「清理任务」只清理 `DONE`/`STOPPED`，保留 `FAILED` 供重试，并保留运行中/排队中；失败任务「重试」复用原条目重新排队，不产生重复任务。
  - 失败原因中文化：`apt` 失败区分「网络连接失败（DNS/网络不通）」「apt 超时被掐断」「apt 软件包安装失败」；下载失败区分「所有下载地址都连不上」与「下载中断」；解包后检测端口占用并给出「端口 X 被其他进程占用…」。
  - 商店/概览刷新继续使用 `storeSig` 指纹（追加队列 `id:state`）：仅任务状态变化/清理/重试/成败切换时重绘一次，进度推进仍行内更新，状态不变不整页重绘。
- **配合接收端 1.0.6 的投屏侧适配**
  - DASH / 中文字幕 / GIF 动图提示统一改为需 AgentOS 投屏接收端 **1.0.6+**（SiteView、LanPortal 图片提示与启动成功提示、设备列表提示），并保留普通电视/盒子中文兼容提示（DASH/FLV/MKV 支持不一，建议改 HLS/MP4 或本地播放）。
  - 控制失败中文原因加固：音量读取失败回退本地已知值并提示「读取电视音量失败：设备未返回当前音量，无法加减」；控制超时/空错误兜底「控制请求超时，请稍后重试」「控制失败，请稍后重试」；无进行中会话返回 409「当前没有进行中的投屏会话」。
- **音量边界与静音状态对齐**
  - 音量加减到 0 不再下发冗余请求并提示「已是最低音量（0）」；到 100 提示「已是最高音量（100）」，不出现负数/越界/卡死。
  - 音量调高后本地静音状态自动对齐解除，避免静音错乱；接收端 `SetVolume`/`SetMute` 幂等且 0~100 夹取，`Volume=0` 正常显示「音量 0%」/静音 OSD。
  - 低扰回归约定：测试前 AVD 与真机媒体音量全部压到 0/静音；测试中仅以最小可测状态验证状态机与 OSD，不长时间外放；测试后接收端复位 Volume 0 / Mute 1，设备媒体音量保持静音/0，报告记录测试前后数值。
  - 音量实测（主 App 后端 → 接收端 1.0.6）：静音→取消静音→音量 10→`delta=-100` 到 0→`delta=-5` 返回「已是最低音量（0）」且 GetVolume=0→`delta=+100` 到 100→`delta=+5` 返回「已是最高音量（100）」；无负数/越界/异常。
- **主 App 与接收端 1.0.6 协议兼容**
  - 1.0.6 未改 SCPD 动作、控制端口（49152）、`/ctl|/evt|/scpd` 路径与 UDN 规则；主 App `DlnaSender` 假设与抓包 desc/SCPD 一致；GENA `SUBSCRIBE`/`UNSUBSCRIBE`、图片/视频投屏控制链路回归通过。

## 实现位置
- `app/src/main/java/com/agentos/vmprobe/MainActivity.java`：`collectTplTaskLog`/`showTplTaskLog`/`exportTplTaskLog`、`clearFinishedTplTasks` 保留失败项、`existingTplTask` 重试复用、`aptFailureReason`/`mirrorsAllUnreachable`/端口占用中文原因、`storeSig` 队列指纹。
- `app/src/main/java/com/agentos/vmprobe/CastService.java`：音量 0/100 边界、读取失败兜底、静音对齐、控制失败中文原因。
- `app/src/main/java/com/agentos/vmprobe/SiteView.java`、`LanPortal.java`：接收端 1.0.6+ 能力提示与普通电视中文兼容提示。
- `app/build.gradle.kts`：`versionCode = 424 / versionName = "3.5.133"`；构建配置 `artifacts/_build35133.gradle` 指向 `build-35133`。
- 接收端 1.0.6（独立仓库 `D:\work\virtual\cast-receiver`）：`SoapRouter.kt`/`SoapParser.kt`/`UpnpService.kt`/`UpnpDialect.kt`/`CastSession.kt`/`ControlServer.kt`/`PlayerActivity.kt`/`MainActivity.kt`/`DiagLog.kt`/`ExoPlayerPort.kt`、中英文字符串与 `tools/e2e_control_point.py`/`e2e_dialect.py`。

## 验证
- **AVD emulator-5554（Android 15 x86_64）队列验证**：重启恢复旧 running→failed 中文中断原因；失败任务日志对话框打开/复制 toast「已复制：安装任务日志」/导出 `/sdcard/Download/agentos-tpl-openlist-20261229-205758.txt`（517 B）；清理后仅保留 failed 的 openlist、stopped 的 filebrowser 被移除且 toast「已清除已完成/已停止…失败任务已保留」；重试后队列仍只有 1 条 openlist（无重复入队）；商店指纹刷新与行内进度无整页闪烁。证据 `artifacts/3.5.133-main/avd-*.png/.xml`、`avd-exported-openlist.txt`、`SUMMARY.md`。
- **投屏协议与 GENA 回归**：抓取接收端 1.0.6 `desc.xml`、RCS/AVT SCPD（Volume 0..100 step 1、`sendEvents=yes`、路径与动作不变）；GENA `SUBSCRIBE` 200+SID、`UNSUBSCRIBE` 200；LanPortal 后端图片投屏 `PLAYING`、`/api/cast/start|status|control|stop` 全链路通过；停止后 `lastEnd.reason=stopped`。证据 `artifacts/3.5.133-main/receiver-106-desc.xml`、`receiver-106-rcs-scpd.xml`、`receiver-106-avt-scpd.xml`、`gena-subscribe.txt`、`cast-devices-discovery.json`、`cast-mainapp-volume-cycle.txt`。
- **低扰音量回归**：三台设备测试前 STREAM_MUSIC `Muted: true / volume 0`（`audio-baseline-all.txt`），测试后仍为静音/0（`audio-after-all.txt`），接收端 RCS 复位 Volume 0 / Mute 1；全过程最小可测、无长时间外放。
- **接收端 1.0.6 E2E（最终 release APK，5,574,452 B / SHA-256 `dd49f13b…add150`）**：见 `artifacts/3.5.133-receiver/e2e-results.md` 与 `cast-receiver/docs/VERIFY.md`——`emulator-5554` 全量 86 PASS、`d803a8e7` 全量 86 PASS，合计 **172 PASS / 0 FAIL / 0 WARN**；T015 413、T024 400 + fault XML 均通过；`2020ba9a` 本轮离线未装未跑，旧包 78 PASS 归档 `2020ba9a/previous-build/` 不计入合计。OSD 实测见 `artifacts/3.5.133-receiver/osd-01-seek.png`、`osd-02-pause.png`、`osd-04-vol0.png`（已静音 · 音量 0%）、`osd-05-mute.png`、`osd-06-unmute.png`、`osd-07-vol30.png`、`osd-08-error.png`（播放失败居中错误 OSD）。
- **安装与版本校验**：AVD 与 d803a8e7 完成最终 clean 主 App 424/3.5.133 安装（`base.apk` 192,128,312 B / SHA-256 `8e583111…cae4a827` 逐机核对一致；AVD 概览显示 `v3.5.133`）与接收端最终 1.0.6/vc7 安装（`base.apk` 5,574,452 B / SHA-256 `dd49f13b…add150` 与附件一致）；2020ba9a 本轮离线未装；平板 A3FEUN / V2055A 未上线未安装，列入待补。

## 构建
- 主 App clean 离线构建：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35133.gradle --console=plain --no-daemon`，`BUILD SUCCESSFUL in 1m 11s`（日志 `artifacts/3.5.133-main/clean-build.log`）；APK `build-35133/app/outputs/apk/debug/app-debug.apk`，`192,128,312 B`，SHA-256 `8e5831111b492e02a8c6a8d32d420242f5b70f40f25cfd6853ca1bcfcae4a827`，MD5 `345ddbe849326f2b88183568dbabe455`。
- 分卷：`artifacts/apk-parts-3.5.133/`（`apk-manifest.json` + `apk.part0`~`apk.part11`），本地重组 `recombine 192128312 True`。

| 分卷 | 大小(B) | SHA-256 |
| --- | ---: | --- |
| apk.part0 | 16,777,216 | 82c6bb68f3846fd31e1e7374debff50bf95682f461a6c4951d80a9d0a6643cb4 |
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
| apk.part11 | 7,578,936 | 23964c97dcdddf47d16c84848b414245332185278f376f037c50881842b2b23f |

- 接收端 1.0.6 clean release 构建：`gradlew clean assembleRelease --offline --console=plain --no-daemon`，`BUILD SUCCESSFUL`（日志 `artifacts/3.5.133-receiver/release-1.0.6-build.log`）；`AgentOS-CastReceiver-1.0.6.apk`，**5,574,452 B**，SHA-256 `dd49f13b6d961ba5d72baad8a0dbd40b68d30ef6674fbaa45b382cf5d6add150`，versionCode 7 / versionName 1.0.6（aapt badging 复核）。

## 发版
- 主 App Gitee Release `v3.5.133`（id `1541170`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.133
- 主 App 附件 13 个（`apk-manifest.json` + `apk.part0`~`apk.part11`，附件 id `4441583/4441589/4441590/4441591/4441592/4441593/4441594/4441595/4441596/4441597/4441599/4441600/4441601`）；匿名逐卷下载与整包重组校验 `total 192128312 full_sha_ok True all_ok True`（日志 `artifacts/3.5.133-real/release-verify.log`）。
- 旧版清理：已清理 `v3.5.132` 的 13 个旧 APK 分卷附件（日志 `artifacts/3.5.133-real/cleanup-35132.log`，编辑页附件数 13 → 0；Release 说明/tag/本地备份保留）；受 Gitee 1GB 附件配额限制，先清理旧附件再上传并校验通过。
- 接收端 Gitee Release `castreceiver-v1.0.6`：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.6（attach_id `4441551`）；仓库提交 `c281f05` + `dd44b32`，tag `castreceiver-v1.0.6` 已推送；匿名下载 5,574,452 B / SHA-256 `dd49f13b…add150` 校验一致。

## 限制与待补
- 平板 A3FEUN4104H03842、V2055A 本轮未上线：平板连续 3~4 模板放后台入列表/串行执行真机复测、横屏任务列表、失败网络路径真机未验（AVD 已验证队列/重试/清理/日志/重启恢复；`apt 网络不通 / apt 超时 / 软件包 / 下载中断 / 端口占用` 分支代码已落地但 AVD 无外网未逐条目击，中文中断原因已目击）。
- vivo 真机 logcat 受限情况如实记录在 `artifacts/3.5.133-receiver/e2e-results.md`；OSD 视觉证据以 AVD/可用真机截图为准，未能截图的项不冒充实测。
- 2020ba9a 测试期间电量低（2%~3%），可能随时离线；未验证的部分已列明。
- 旧累积项（Android 8 API<28 GIF 降级、KBUSQGGE998HH6R4 离线、3.5.111~3.5.118 等）仍按夜间回归清单跟踪。