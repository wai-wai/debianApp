# 夜间真机回归清单与结果（3.5.133 模板队列收尾增强 / 接收端 1.0.6 适配与低扰音量回归）

> 执行时间：2026-12-30（本地）
> 版本：主 App `3.5.133 / versionCode 424`；配套接收端 `1.0.6 / versionCode 7`（独立仓库 `smalleryuan/debian-app-cast-receiver`）。
> 当前状态：**本版核心验证已完成并回填；2020ba9a 低电离线、平板/V2055A 未上线，相关真机项如实列为待补**。不得用 AVD 结果冒充真机；已执行项见下。

## 0. 物料

- 主 App clean 离线构建：`D:\work\virtual\build-35133\app\outputs\apk\debug\app-debug.apk`，`192,128,312 B`，SHA-256 `8e5831111b492e02a8c6a8d32d420242f5b70f40f25cfd6853ca1bcfcae4a827`，MD5 `345ddbe849326f2b88183568dbabe455`（`artifacts\3.5.133-main\clean-build.log`）。
- 主 App 分卷：`artifacts\apk-parts-3.5.133\`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷），本地重组 `recombine 192128312 True`。
- Gitee Release：`v3.5.133`（id `1541170`）https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.133；附件 13 个（manifest + 12 卷，附件 id `4441583/4441589/4441590/4441591/4441592/4441593/4441594/4441595/4441596/4441597/4441599/4441600/4441601`）；匿名逐卷/整包重组校验 `total 192128312 full_sha_ok True all_ok True`（`artifacts\3.5.133-real\release-verify.log`）；旧 `v3.5.132` 13 个 APK 分卷附件已清理（日志 `artifacts\3.5.133-real\cleanup-35132.log`）。
- 接收端最终 release：`artifacts\castreceiver-1.0.6-release\AgentOS-CastReceiver-1.0.6.apk`，`5,574,452 B`，SHA-256 `dd49f13b6d961ba5d72baad8a0dbd40b68d30ef6674fbaa45b382cf5d6add150`，vc7 / 1.0.6（clean release 离线构建）；Gitee Release `castreceiver-v1.0.6`（attach_id `4441551`），匿名校验一致；仓库提交 `c281f05` + `dd44b32`，tag `castreceiver-v1.0.6`。
- 设备：`emulator-5554`（AVD Android15 x86_64）、`d803a8e7`（vivo X21A Android9）；`2020ba9a`（vivo V1921A Android10）本轮 adb 离线（低电量掉线）；`A3FEUN4104H03842`、`V2055A` 未上线；未触碰 X500。

## 1. 安装 / 版本校验（AVD + 真机）

- [x] `emulator-5554` 安装最终 clean 主 App 3.5.133（424）；`base.apk` pull 复核 `192,128,312 B` / SHA-256 `8e5831…a827` 与 clean APK 一致；启动概览显示「arm64 用户态 · v3.5.133」（证据 `artifacts\3.5.133-main\main-final-emulator.png`、`emulator-5554-base.apk`）。
- [x] `d803a8e7` 安装最终 clean 主 App 3.5.133（424）成功（vivo「继续安装 / 打开」确认页自动点击；lastUpdateTime `2026-12-30 06:24:00`）；`base.apk` pull 复核 `192,128,312 B` / SHA-256 `8e5831…a827` 与 clean APK 一致（`d803a8e7-base.apk`）。
- [x] `emulator-5554`、`d803a8e7` 接收端已装最终 release 1.0.6（vc7），逐机 pull `base.apk` 复核 `5,574,452 B` / SHA-256 `dd49f13…add150` 与附件一致。
- [ ] `2020ba9a` 本轮离线（低电量掉线）：未安装主 App 3.5.133 / 接收端最终 release，未跑 E2E；上线后补装并补跑接收端全量 86 项。
- [ ] 平板 `A3FEUN4104H03842`、`V2055A` 未上线：未安装 3.5.133。
- [ ] `KBUSQGGE998HH6R4` 离线未测。

## 2. 主 App 3.5.133 队列收尾增强（AVD）

- [x] 重启恢复：旧 `running` 转 `failed`，中文原因「上次 App 被关闭/进程中断，任务没跑完…」；`stopped` 保留。
- [x] 失败日志：打开日志对话框（模板/状态/时间/原因/过程 + 三段 rootfs 日志），复制 toast「已复制：安装任务日志」，导出 `/sdcard/Download/agentos-tpl-openlist-20261229-205758.txt`（517 B，与对话框一致）。
- [x] 清理策略：只清 `DONE`/`STOPPED`，保留 `FAILED`；toast「已清除已完成 / 已停止的安装任务（失败任务已保留）」。
- [x] 重试不重复入队：重试后队列仍只有 1 条 openlist（`running`），未生成第二条。
- [x] 商店去整页重绘：`storeSig` 追加队列 `id:state`，状态/清理/重试变化才重绘；进度行内更新。
- [ ] AVD 无外网，`apt 网络不通 / apt 超时 / 软件包 / 下载中断 / 端口占用` 五条中文原因分支代码已落地并编译通过，未在失败 UI 逐条目击（仅目击中断类原因）。
- [ ] 平板连续 3~4 模板入队、串行执行、横屏任务列表真机复测（平板未上线）。

## 3. 投屏协议 / 音量 / 低扰回归（主 App 3.5.133 + 接收端 1.0.6）

- [x] 低扰前提：测试前 AVD 与在线真机媒体音量（STREAM_MUSIC）压到 0/静音（AVD `dumpsys audio`: `Muted: true / streamVolume:0`）；接收端 UPnP 基线 Volume 0 / Mute 1；全程最小可测，不长时间外放；结束后接收端复位 Volume 0 / Mute 1，设备媒体音量保持 0/静音。测试记录/报告已注明测试时音量已压低。
- [x] 主 App 侧抓取 1.0.6 `desc.xml`、RCS/AVT SCPD：三服务、`/ctl|/evt|/scpd` 路径、Volume 0..100 step1、`sendEvents=yes` 与 `DlnaSender` 假设一致；GENA `SUBSCRIBE` 200+SID、`UNSUBSCRIBE` 200。
- [x] 主 App 后端（发送端门户）图片投屏 `/api/cast/start|status|control|stop` 全链路 PLAYING，停止后 `active=false / lastEnd.reason=stopped`。
- [x] 主 App 音量链路：静音「已静音」→ 取消静音「已取消静音」→ 音量 10 → `delta=-100` 到 0 → `delta=-5`「已是最低音量（0）」→ `delta=+100` 到 100 → `delta=+5`「已是最高音量（100）」；无负数/越界/卡死；结束后复位 Volume 0/Mute 1；无会话控制返回 409「当前没有进行中的投屏会话」。
- [x] 接收端最终 release E2E：`emulator-5554` 86 PASS / 0 FAIL / 0 WARN、`d803a8e7` 86 PASS / 0 FAIL / 0 WARN，合计 **172 PASS / 0 FAIL / 0 WARN**；T015 413、T024 400 + fault XML 通过；SOAP 方言、非法参数、Seek 边界、音量夹取/幂等、GENA 订阅/续订/退订/初始事件全通过（`artifacts\3.5.133-receiver\e2e-results.md`）。
- [x] 接收端 OSD（AVD，媒体音量 0）：Seek「已跳转 00:03」、暂停「已暂停 00:03 / 01:20」、静音「已静音」、取消静音「已取消静音 · 音量 0%」、音量 30%「音量 30%」、静音+音量 0「已静音 · 音量 0%」、坏片源居中「播放失败 / 片源格式不支持或文件已损坏」。证据 `artifacts\3.5.133-receiver\osd-01-seek.png`、`osd-02-pause.png`、`osd-04-vol0.png`、`osd-05-mute.png`、`osd-06-unmute.png`、`osd-07-vol30.png`、`osd-08-error.png`。
- [ ] 真机视频/音频站内播放页投屏端到端本轮未复测（仅 LanPortal 后端图片投屏 + 协议/控制/音量回归）。
- [ ] 2020ba9a 最终 release 接收端 E2E 未执行（离线）；旧包 78 PASS 归档 `artifacts\3.5.133-receiver\2020ba9a\previous-build\` 不计入合计。

## 4. 旧累积项（按夜间清单继续跟踪）

- [ ] Android 8 / API<28 接收端 GIF 首帧降级真机验证。
- [ ] KBUSQGGE998HH6R4 上线后补测 3.5.111~3.5.133。
- [ ] 真实电视/盒子对 GENA、字幕、控制、图片、DASH 的兼容性抽查。
- [ ] 2020ba9a / 平板 / V2055A 上线后补齐 3.5.133 安装、平板多模板串行队列、接收端最终 release 真机 E2E。

## 5. 结论

- 主 App 3.5.133 队列收尾增强（日志/复制/导出、清理保留失败、重试不重复、中文原因、指纹去重）AVD 验证通过；主 App 与接收端 1.0.6 协议/控制/音量低扰回归通过；接收端最终 release 在 AVD + d803a8e7 全量 E2E **172 PASS / 0 FAIL / 0 WARN**。
- 2020ba9a 低电离线、平板/V2055A 未上线导致的多模板队列真机/部分真机 E2E 缺项已如实列在待补，不得视为已通过。