# 3.5.136 发版说明 — 字幕自动匹配增强（大小写/语言后缀/集号等价）+ 接收端 1.0.9 跨源轨道偏好与失败收口

- 日期：2026-12-30
- 版本：主 App `versionCode 427 / versionName 3.5.136`；接收端 `1.0.9 / versionCode 10`（独立仓库 `smalleryuan/debian-app-cast-receiver`，tag `castreceiver-v1.0.9`）
- 平台：Android 8+ / arm64（主线）；接收端保持 minSdk 21
- 验证节奏：**按用户指示，本轮只做软件/构建/主机侧验证，不等待、不操作真机**；3.5.136 与接收端 1.0.9 的全部真机项已汇总到 `tools/night-regression-3.5.136.md`，晚上设备统一上线后批量补装补测。上一版 3.5.135 / 接收端 1.0.8 的真机结果仅作为历史基线，不作为本版真机结论。

## 本版重点

### 主 App 3.5.136（versionCode 427）
- **LanPortal 外挂字幕自动匹配增强**：`LanCastBridge.matchSubtitleFiles` 统一供投屏候选与浏览器 `<track>` 复用。
  - 大小写不敏感：视频名、字幕名、扩展名、语言标签全部归一化。
  - 语言后缀扩展：`.zh/.zh-CN/.zh-Hans/.zh-Hant/.chs/.chi/.cht/.zho/.cn/.sc/.tc` 及 `.en/.eng/.ja/.ko` 等，中文组优先。
  - 剧集编号等价识别：`S01E01`、`EP01`、`E01`、`第01集`、独立数字 `01` 均可等价匹配，`Show.EP01.mp4` 匹配 `show.e01.chs.srt` / `SHOW.01.zh-CN.srt`，不匹配 `ep02`。
  - 排序：中文语言组 → 同名无标签 → 其他语言；同组内同名直配优先于集号等价，再按 srt/vtt/ass/ssa、文件名排序；>2 MiB 排除；保留单段任意标签兼容。
  - 展示：自动匹配项显示实际文件名，`/api/cast/start` 与 `/api/cast/status` 返回实际 `subtitleName`；`renderSub` 在 auto 无匹配时显示中文提示「自动匹配未找到字幕（可手动选择或无字幕）」，显式「无字幕」保留。
- 实现位置：`app/build.gradle.kts`、`app/src/main/java/com/agentos/vmprobe/LanCastBridge.java`、`LanPortal.java`。

### 接收端 1.0.9（versionCode 10）
- **跨 source 轨道/字幕偏好自动恢复**：新增 `:domain` 纯策略 `TrackPreference`（BCP-47 主语言归一化；`und/zxx/mul/mis/none`/损坏值回退无偏好）与 `TrackPrefs`（`track_prefs`：`audio_lang` / `text_on` / `text_lang`）；`ExoPlayerPort` 在新媒体轨道就绪后自动匹配同语言音轨/字幕轨并恢复；无匹配回退默认；「关闭字幕」偏好会禁用外挂字幕侧载并隐藏字幕视图；切换 source / 自动下一集保持偏好；旧 1.0.8 `group:index` 键不再读取，缺失/乱码退化不崩溃。
- **失败分支中文原因**：`SubtitleLoader` 区分未知主机→「字幕地址无法解析（网络异常）」、超时→「字幕下载超时」、网络 IOException→「字幕下载失败（网络异常）」、格式错误→「字幕文件格式不支持或已损坏」；404/403/超 2 MiB/乱码沿用并保持失败隔离，视频继续播放。
- **轨道面板按键加固**：`PlayerActivity.dispatchKeyEvent` 在面板打开时抢先处理 DPAD/ENTER/返回，`requestFocus` 同步合成高亮与真实焦点，长按 MENU 呼出；关闭字幕时立即隐藏 `subtitleView`，选回恢复显示。
- 实现位置：独立仓库 `D:\work\virtual\cast-receiver`，commit `b374008`（代码）、`8da415c`（文档），tag `castreceiver-v1.0.9`（对象 `186d262…`）。

## 构建与产物

### 主 App 3.5.136（clean 离线构建）
- 命令：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35136.gradle --console=plain --no-daemon`，`BUILD SUCCESSFUL`（1m17s，日志 `artifacts/3.5.136-main/clean-build.log`）。
- APK：`build-35136/app/outputs/apk/debug/app-debug.apk`，**192,144,700 B**，SHA-256 `3fbcb949a9581f69ed7eb0dc2a2d0655fd0dce8d472c27cc097d752b3660aceb`，MD5 `33adb03cf773cc7a193bfc44c8157b63`；aapt 复核 versionCode **427** / versionName **3.5.136**，minSdk 26 / targetSdk 28。
- 分卷：`artifacts/apk-parts-3.5.136/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷每卷 16 MiB），本地重组 `recombine 192144700 True`（`artifacts/3.5.136-main/split.log`）。

### 接收端 1.0.9（clean release 离线构建，独立仓库）
- 命令：`gradlew clean assembleRelease --offline --console=plain --no-daemon`，`BUILD SUCCESSFUL`。
- APK：`artifacts/castreceiver-1.0.9-release/AgentOS-CastReceiver-1.0.9.apk`，**5,599,066 B**，SHA-256 `4fc9799ace1eb135b536e960f6dcf6d254712a8a233a56bb911a22e6c8486f55`；versionCode **10** / versionName **1.0.9**，minSdk 21 / targetSdk 28，debug 证书签名、未开混淆、纯 Kotlin 无 `.so`。

## 验证（本版实际执行）
- **主 App 主机侧匹配验证**：从实际 `LanCastBridge.java` 抽取 `matchSubtitleFiles` 生成 Host JVM harness 编译运行，**7/7 PASS**：`Show.EP01` 候选顺序 `[Show.EP01.ZH.srt, SHOW.01.zh-CN.srt, show.e01.chs.srt, SHOW.EP01.srt, show.ep01.en.srt]` 且排除 `ep02`；`Series.02` 为 `[series.02.chi.srt, Series.E02.zh.srt, series.02.en.srt]` 且排除 `e03`；`Case.Mixed` 匹配大写 `CHS.SRT`；`nomatch` 空；`clip` 保持旧 6 项排序；`clip2` 匹配；`clip3` 空（`artifacts/3.5.136-integration/hostmatch/hostmatch.log`）。
- **主 App JS 状态渲染验证**：从实际 `LanPortal.java` 抽取 `renderSub(s)` 源码在 Node 执行，**5/5 PASS**：auto 无匹配中文提示、auto 实际文件名 ready、显式无字幕、failed 中文原因、旧接收端 `unknown+supported=false` 提示（`rendersub_check.log`）。
- **接收端 JVM 单测**：`:domain:test` **38 tests / 0 failures / 0 errors**（DidlParser 11、SubtitleTextCodec 11、TrackPreference 9、SoapRouter 5、SubtitleSpec 2）。
- **接收端已有真机证据（中间构建，非最终 clean release；本轮按指示未再操作设备）**：d803a8e7 协议 **86 PASS / 0 FAIL / 0 WARN**、字幕专项 **16/16**；乐视 X500 Android 6 协议 **85 PASS / 0 FAIL / 1 WARN**（T014 20KiB 长 header 时序抖动）、字幕专项 **16/16**；两机失败中文原因（404/403/超 2 MiB/乱码不可识别/超时/未知主机/坏格式）实测可触发且失败隔离视频 PLAYING；Big5 清晰像素帧 `artifacts/3.5.136-receiver/d803a8e7/sub-big5-clean.png`、`artifacts/3.5.136-receiver/ZSSWOR59U8TCSKNF/sub-big5-clean.png`。
- **未完成（如实标注）**：主 App 3.5.136 未做任何真机/AVD 测试（AVD 离线）；接收端最终 clean release 1.0.9 未在 X500/d803 覆盖安装复跑 86 项与字幕 16 项；轨道面板真实按键闭环未完成（d803 DPAD/CENTER 选中未稳定，X500 重装后面板探针为空，已加 `dispatchKeyEvent` 加固待复测）；跨源偏好设备端闭环（切 source/自动下一集/清空/异常回退）仅由 JVM 单测覆盖，缺真机证据；3.5.135 遗留的 SiteView 代理 GBK 前景 `PlayerActivity` cue 像素帧、VTT/ASS/GBK 真机回归、maccms/LanPortal 字幕失败原因回归均未在本版重跑；V2055A、2020ba9a、平板 `A3FEUN4104H03842` 离线未测。

## 发版
- 主 App Gitee Release `v3.5.136`（id `1542993`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.136
- 13 附件：`apk-manifest.json` `4447651`，`apk.part0`~`apk.part11` `4447653/4447655/4447657/4447661/4447663/4447668/4447670/4447674/4447676/4447680/4447683/4447686`；匿名无 cookie 逐卷下载与整包重组校验 `manifest match_local True`、12 卷全部 ok、`total 192144700 full_sha_ok True all_ok True`（`artifacts/3.5.136-real/release-verify.log`）。
- 旧版清理：已清理 `v3.5.135`（id `1541793`）的 13 个 APK 分卷附件，`left 0`（`artifacts/3.5.136-real/cleanup-35135.log`；旧 Release 说明/tag 保留）。
- 接收端 Gitee Release `castreceiver-v1.0.9`（id `1542939`）：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.9 ；APK 下载 https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/download/castreceiver-v1.0.9/AgentOS-CastReceiver-1.0.9.apk ，匿名下载 5,599,066 B / SHA-256 `4fc9799a…6f55` 逐字节一致；仓库 master `8da415c`、tag `castreceiver-v1.0.9` 已推、工作树干净；旧 1.0.0–1.0.8 Release 保留。

## 待办（夜间统一清单）
- 详见 `tools/night-regression-3.5.136.md`：设备上线后一次性补装主 App 3.5.136（427）与接收端 1.0.9 最终 release，执行主 App 真机匹配/投屏/代理/历史回归、接收端 86 项+字幕 16 项+Big5 帧+面板真实按键+跨源偏好闭环，并补平板 3.5.132 多模板队列复测、V2055A 接收端 86 项/跨机互投、2020ba9a 与 AVD（若上线）。
- 接收端已知限制：偏好清空当前通过清除应用数据，面板/设置暂无独立「清除轨道偏好」按钮；跨 source 偏好真机证据待补（见 `cast-receiver/docs/VERIFY.md` §11.4/11.5）。