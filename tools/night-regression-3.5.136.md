# 夜间真机回归清单与结果（3.5.136 字幕匹配增强 / 接收端 1.0.9）

> 版本：主 App `3.5.136 / versionCode 427`；配套接收端 `1.0.9 / versionCode 10`（独立仓库 `smalleryuan/debian-app-cast-receiver`）。
> 本轮状态：**按用户指示，白天只推进软件/构建/主机侧验证，不等待、不操作真机**。以下 [ ] 项全部为设备上线后夜间统一批量补装补测项；不得用旧版真机结果或主机侧单测冒充本版真机结论。
> 真机测试全程先压最低音量/静音；X500（`ZSSWOR59U8TCSKNF`）只碰 `com.agentos.castreceiver`，严禁触碰同机 `com.agentos.vmprobe`（3.6.94/393）。

## 0. 物料
- 主 App clean 离线构建 APK：`D:\work\virtual\build-35136\app\outputs\apk\debug\app-debug.apk`，**192,144,700 B**，SHA-256 `3fbcb949a9581f69ed7eb0dc2a2d0655fd0dce8d472c27cc097d752b3660aceb`，MD5 `33adb03cf773cc7a193bfc44c8157b63`（aapt versionCode 427 / 3.5.136）。
- 主 App 分卷：`artifacts/apk-parts-3.5.136/`（`apk-manifest.json` + `apk.part0`~`apk.part11`），本地重组一致；Gitee Release `v3.5.136`（id `1542993`）https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.136 ，13 附件匿名逐卷校验 `total 192144700 full_sha_ok True all_ok True`（`artifacts/3.5.136-real/release-verify.log`）；旧 `v3.5.135` 13 附件已清理 left 0。
- 接收端最终 clean release APK：`artifacts/castreceiver-1.0.9-release/AgentOS-CastReceiver-1.0.9.apk`，**5,599,066 B**，SHA-256 `4fc9799ace1eb135b536e960f6dcf6d254712a8a233a56bb911a22e6c8486f55`，versionCode 10 / 1.0.9；Gitee Release `castreceiver-v1.0.9`（id `1542939`），匿名下载校验一致；仓库 commit `b374008`、文档 `8da415c`、tag `castreceiver-v1.0.9`。
- 夜间可复用测试物料：`artifacts/3.5.136-integration/`（`integ.py` 52 项、`sub_match_136.py`、`d803_recheck136.py`、`siteview_proxy136.py`、`origin135.py`、`mock_dmr_135.py`、`share/`、`origin/`、`launch_both_108.py`、`hostmatch/hostmatch.log`、`hostmatch/rendersub_check.log`）；接收端证据目录 `artifacts/3.5.136-receiver/`。

## 1. 安装 / 版本校验
- [ ] 确认设备上线：`d803a8e7`（vivo X21A Android 9）、`ZSSWOR59U8TCSKNF`（乐视 X500 Android 6.0）；若 `V2055A` 5555、`2020ba9a`、平板 `A3FEUN4104H03842`、`emulator-5554` 上线则一并补装补测。
- [ ] 测试前两机媒体音量压到 0 / 静音并记录基线；检查 X500 上 `com.agentos.vmprobe` 版本不变、全程不触碰。
- [ ] `d803a8e7` 覆盖安装主 App 3.5.136（427），`dumpsys package com.agentos.vmprobe` 核对 versionCode 427 / 3.5.136 与 `lastUpdateTime`；可 pull `base.apk` 复核大小 192,144,700 B / SHA-256 `3fbcb949…6aceb`。
- [ ] `d803a8e7` 覆盖安装接收端最终 release 1.0.9/vc10，核对 `lastUpdateTime` 与 `versionName`（显式包名 `com.agentos.castreceiver`）。
- [ ] `ZSSWOR59U8TCSKNF` 覆盖安装接收端最终 release 1.0.9/vc10，核对版本/大小/SHA；确认 `com.agentos.vmprobe` 未变。
- [ ] 若 V2055A / 2020ba9a / 平板上线：分别安装主 App 3.5.136 与接收端 1.0.9（平板同时做 3.5.132 多模板队列真机复测；V2055A 同时补接收端 86 项与跨机互投）。

## 2. 接收端 1.0.9 最终 release 真机回归
### 2.1 协议与字幕基线
- [ ] d803 协议矩阵 **86 项**（复用既有 86 项协议驱动），要求 0 FAIL，记录 PASS/WARN 数。
- [ ] X500 Android 6 协议矩阵 **86 项**，重点复核上轮 T014（20KiB 超长 header 时序抖动）是否 PASS；记录 WARN 明细。
- [ ] d803 字幕专项 **16/16**：UTF-8/GBK/VTT/ASS/UTF-8 BOM/Big5 ready；404/403/超 2 MiB/乱码不可识别/超时/未知主机/坏格式 failed 且中文原因正确、失败隔离 PLAYING；none；InstanceID 非 0 fault 718；空闲 none。
- [ ] X500 字幕专项 **16/16**，同上；核对失败中文原因文案与 1.0.8 旧功能无回归。
- [ ] Big5 繁体 cue 清晰像素帧：d803 与 X500 均重新截取（避免控制条遮挡，参考中间构建 `artifacts/3.5.136-receiver/*/sub-big5-clean.png`）。
- [ ] 字幕失败分支文案核对：未知主机→「字幕地址无法解析（网络异常）」、超时→「字幕下载超时」、网络 IOException→「字幕下载失败（网络异常）」、坏格式→「字幕文件格式不支持或已损坏」、404/403/超限中文原因。JVM 已补编码无法识别失败单测（`:domain:test` 38/0）。

### 2.2 轨道面板真实按键（X500 + d803）
- [ ] 长按 MENU 呼出轨道面板（前台 `PlayerActivity`），UI dump/截图确认面板列出音轨与字幕轨、当前选中项高亮。
- [ ] DPAD_DOWN / DPAD_UP 高亮移动到目标行（含「字幕：关闭」/字幕轨）；CENTER/ENTER 选中立即生效（关闭字幕时字幕立即隐藏）：播放不中断（`GetTransportInfo=PLAYING`）。
- [ ] 返回键关闭面板、不退出播放；关闭字幕选中态/高亮截图留存。
- [ ] X500（Android 6）与 d803（Android 9）均完成按键闭环（1.0.9 已加 `dispatchKeyEvent` 抢先拦截与 `requestFocus` 同步加固，待真机复测）。

### 2.3 跨 source 轨道/字幕偏好
- [ ] 选音轨（如中文/英文）后切到另一 source 播放，自动恢复同语言音轨；日志/轨道状态确认。
- [ ] 选字幕轨/关闭字幕后切 source 或自动下一集，保持对应语言字幕或关闭字幕；外挂字幕侧载源在 off 偏好下不挂载、`subtitleView` 隐藏。
- [ ] 新投媒体无同语言匹配时回退默认轨道/默认字幕，不崩溃。
- [ ] 偏好清空（清除应用数据）后回到默认；损坏/乱码偏好值（可用 `run-as`/debug 写 SharedPreferences）回退默认不崩溃。
- [ ] 旧 1.0.8 `group:index` 键被忽略（可用旧偏好数据验证）。

## 3. 主 App 3.5.136 真机回归
### 3.1 新增字幕自动匹配（`artifacts/3.5.136-integration/sub_match_136.py`）
- [ ] d803 安装 3.5.136 后运行 `sub_match_136.py`（约占 20 断言）：`Show.EP01` 匹配 `Show.EP01.ZH.srt`/`SHOW.01.zh-CN.srt`/`show.e01.chs.srt`/`SHOW.EP01.srt`/`show.ep01.en.srt` 顺序，排除 `show.ep02.zh.srt`；`Series.02` 顺序并排除 `e03`；`Case.Mixed` 大写扩展；`nomatch` 自动匹配中文提示「自动匹配未找到字幕（可手动选择或无字幕）」；显式「无字幕」仍显示「无字幕」；自动匹配标签/状态显示实际文件名；历史回归。
- [ ] 主机侧对照已过：`hostmatch.log` 7/7、`rendersub_check.log` 5/5（仅本地软件验证，不替代真机）。

### 3.2 主 App 投屏/LanPortal/历史回归
- [ ] d803 运行 `integ.py` 旧 52 项回归（auto/手动 VTT/ASS/GBK/无字幕/坏字幕/超限/穿越/400/连播/切回/切 PC-Mock-DMR 降级/切回恢复 ready），要求 52/0。
- [ ] d803 运行 `d803_recheck136.py` 15 项回归：`/api/cast/status` 五字段、failed 中文原因、history 新记录、active/transport PLAYING、LanPortal JS 分支。
- [ ] 播放列表连播/换设备/历史回归：连续投多个字幕文件/视频，检查自动匹配、切设备降级与恢复、历史记录字段。
- [ ] maccms/LanPortal 字幕状态与失败中文原因回归（失败原因显示、旧接收端 `unknown/supported=false` 提示）。

### 3.3 SiteView/maccms 代理字幕补齐（3.5.135 待验项）
- [ ] d803 运行 `siteview_proxy136.py`：mock DMR 28 项（VTT `text/vtt`、ASS `text/x-ssa`、GBK SRT→UTF-8 WEBVTT、prefer-zh 自动选中文轨）。
- [ ] 代理 VTT/ASS/GBK 投真实 d803 接收端 1.0.9，端到端 DIDL `<agentos:subtitle>`、接收端 `state=ready`、`PLAYING`。
- [ ] 补齐 SiteView 代理 GBK 字幕前景 `PlayerActivity` cue 像素帧或录屏证据（3.5.135 截图落在 MainActivity「正在播放」未取得 cue）；VTT/ASS/GBK 真机回归。

## 4. 其他设备 / 累积项
- [ ] 平板 `A3FEUN4104H03842`：3.5.132 多模板队列真机复测 + 安装 3.5.136 与接收端 1.0.9。
- [ ] V2055A 上线：接收端 1.0.9 86 项、跨机投屏与历史补测。
- [ ] 2020ba9a 上线：安装 3.5.136 与接收端 1.0.9 并补测。
- [ ] `emulator-5554` AVD 若恢复：补 AVD 集成/OSD（仅作补充，不冒充真机）。
- [ ] 旧累积项：Android 8/API<28 接收端 GIF 首帧降级真机验证；KBUSQGGE998HH6R4 上线后补测 3.5.111~最新版；真实电视/盒子对 GENA、字幕、控制、图片、DASH 兼容性抽查。

## 5. 夜间结果回填模板
- 安装校验：主 App d803 versionCode / lastUpdateTime / SHA；接收端 d803、X500 versionCode / lastUpdateTime / SHA。
- 接收端：d803 86 项 X PASS/X FAIL/X WARN；X500 86 项 X PASS/X FAIL/X WARN（T014 结果）；两机字幕 16/16 结果、Big5 清晰帧路径；面板按键与跨源偏好各项 PASS/FAIL 与证据截图路径。
- 主 App：d803 `sub_match_136` X/X、`integ` X/0、`recheck` X/0、SiteView mock X/X、代理真实收端 X/X、cue 像素帧路径。
- 其他设备：平板/V2055A/2020ba9a/AVD 是否上线、安装与补测结果。
- 低扰收尾：两机媒体静音/音量 0、接收端 `GetVolume=0/GetMute=1/STOPPED`，`com.agentos.vmprobe` 未触碰确认。