# 夜间真机回归 3.5.147（主 App 438）+ 接收端 1.0.18（vc 19）

时间：2026-12-31 09:49 起；当前 **adb devices 全部离线**，按约定只做纯软件推进与主机验证，以下真机项留待设备上线逐项销账。测试期间若设备上线，继续按媒体音量 0/静音执行。

## 本轮主机验证结果

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 音频投屏 `startMs` 规则（正数保留 / 负数忽略 / 超长夹取 / 非法中文提示 / 图片强制 0 / 音频不归零 / 视频保留） | PASS（`AudioResumeHarness` 75/75） | `artifacts/3.5.147-integration/hostmatch/audio-resume.log` |
| 音频进度周期落盘节流 + 历史 `kind/playMode/queue/playlistIndex` 持久化 + 同 id 覆盖置顶 | PASS（75/75；`audio-resume.log`） | `AudioResumeHarness.java`、`audio-resume.log` |
| 历史卡片「上次听到 mm:ss · 接着听 / 从头播放」、toast 字段 `resumedFromMs/startMsApplied/startMsIgnored/startMsNote` 一致 | PASS（75/75 + 两段生成 JS `node --check` 通过） | `recent.js`、`castui.js`、`audio-resume.log` |
| 回本地恢复：停止 / 自然播完 / 失败 audio seek 到远端位置（末尾 300ms→0）+ 原播放状态恢复；无历史 / 显式从头 / 停止清理 | PASS（75/75，含源码接线断言） | `AudioResumeHarness.java`、`audio-resume.log` |
| 队列推进 seq/list/one/shuffle 与预载切换：旧项写 `completed` 结束进度、新项下标/队列/模式/进度同步 | PASS（75/75） | `audio-resume.log` |
| LanPortal 生成 JS 换行转义修复（4 处 `join('\n')`→`join('\\n')`） + 导出脚本语法校验 | PASS（`recent.js` / `castui.js` 均 exit 0） | `artifacts/3.5.147-integration/hostmatch/recent.js`、`castui.js` |
| 主 App clean 离线构建 | PASS 438/3.5.147；192,179,821 B；SHA-256 `273a9fb9…88bce8`；aapt 438/3.5.147；12 分卷重组一致 | `artifacts/3.5.147-main/clean-build.log`、`split.log` |
| 接收端 1.0.18 单测/构建 | PASS：`:domain:test --offline` **106 tests / 0 failures / 0 errors**（新增 `CastSessionAudioPendingSeekTest` 9 例 + `CastSessionPreviousTest` 7 例）；`:app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` 19 / 1.0.18，无新增危险权限；APK 7,697,558 B / SHA-256 `374eb933…a68d2a` | `artifacts/castreceiver-1.0.18/domain-test.log`、`app-assemble-debug.log`、`SHA256SUMS.txt` |
| 主 Release 13 附件逐卷匿名校验 / 清 v3.5.146 旧附件 | PASS：主 Release `v3.5.147` 13 附件（manifest `4474790` + parts `4474791/4474797/4474801/4474805/4474806/4474807/4474808/4474809/4474810/4474814/4474818/4474820`）匿名逐卷下载 SHA-256 全一致 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192179821`；旧 `v3.5.146` 13 附件已删 `left 0` | `artifacts/3.5.147-main/release-verify.log`、`cleanup-35146.log` |
| 接收端 1.0.18 Release 匿名校验 | PASS：接收端 Release `castreceiver-v1.0.18` 附件 `4474748`/`4474752` 匿名下载 APK SHA-256 `374eb933…a68d2a` 一致 | `artifacts/castreceiver-1.0.18/release-verify.log` |

## 保留真机清单（设备上线后补测）

### 1) 音频投屏断点续播（3.5.147 / 接收端 1.0.18）

- [ ] 四台设备安装主 App 3.5.147/438 与接收端 1.0.18/vc19，核对 `base.apk` SHA-256/MD5；X500 只装接收端（勿动 vmprobe）。
- [ ] LanPortal 音频列表投屏：本地音频播到中段点投屏，请求带 `startMs`；接收端从该位置续播，不从头播放。
- [ ] 音频播放队列投屏：seq/list/one/shuffle 四种模式，当前项 `startMs` 生效、下一项预载与切换写入 `completed`，队列/下标/模式同步到历史。
- [ ] 非法 / 超长 / 负数 / 图片规则：负数忽略；超长夹取到时长；非法字符串中文提示「起始进度格式无效，已忽略，从头播放」；图片强制 0；音频不被强制归零、视频保留 `startMs`。
- [ ] 音频投屏期间周期进度落盘：停留 ≥5 秒并前进 ≥2 秒后历史刷新为「投屏中」；历史卡片显示「上次听到 mm:ss · 接着听 / 从头播放」。
- [ ] 历史卡片「接着听」按队列/模式续播（toast 显示「已从 mm:ss 接着听」，ignored 显示原因）；「从头播放」明确从 0 开始。
- [ ] 停止投屏 / 自然播完 / 投屏失败回本地：本地 audio seek 到远端位置并按原播放状态恢复（原在播则继续，原暂停则保持暂停）；末尾 300ms 归 0；无历史从 0；停止后清理待恢复状态。
- [ ] 回显一致性：`resumedFromMs` / `startMsApplied` / `startMsIgnored` / `startMsNote` 在首页、播放页、历史卡片与 toast 字段一致。
- [ ] 接收端 1.0.18：纯音频投屏显示居中音频卡片（标题、封面或音乐图标占位、中文状态、上一项/播放暂停/下一项/停止）；上一项仅历史非空时可用并恢复上一项（保留已预载下一项、连续回退至耗尽）；下一项仅预载时可用并切歌；无队列/历史不显示无效按钮；通知栏标题/状态与 `ACTION_SKIP_TO_PREVIOUS/NEXT` 适配音频且播放/暂停/停止可用；标准 AVTransport `Previous` 回退（空历史 701），视频 UI、DLNA 动作/SOAP 返回与 E2E 协议不回归。
- [ ] 接收端 1.0.18 音频待处理 Seek：缓冲/加载中 AVTransport `Seek` 在 READY 后生效一次；断网/重试后目标不丢失且不从头播放；成功清理；新源/Stop/队列推进清空；诊断日志含音频续播、待处理 Seek 应用结果与重试结果（有界异步）。
- [ ] 接收端 1.0.18 回归：1.0.17 开机自启/复制分享诊断/重试 UI、E2E 86 项、字幕 16 项、队列/OSD/待处理 Seek 11 项。

### 2) maccms / 2020ba9a（离线）

- [ ] 安装主 App 3.5.147/438 + 接收端 1.0.18/vc19，核对 `base.apk` SHA-256/MD5。
- [ ] 服务详情「maccms 网站守卫 · 14 项体检」：确认 14 行（含 PHP ajax 日期修复、索引表健康）、中文状态、最近操作耗时。
- [ ] 点「一键修复」两次验证幂等、结果与耗时；点「重建搜索索引」验证后台 init+step 与日志；点「导出体检日志」验证下载 txt。
- [ ] 2020 真机 maccms 自动 heal 链路（`SITE-GUARD-AJAX-DATE-FIXED` / `SITE-GUARD-TABLE-REPAIR` / `REBUILD`）及 `/index.php/ajax/data?mid=1&limit=2` 200、`/`/搜索/后台 200；体检报告「索引表健康」「PHP ajax 日期修复」截图。
- [ ] 保留：3.5.141 后台自动下一集、3.5.139 切 Tab 保活、3.5.140 迷你条/断线重连、3.5.142 回本地续接。

### 3) LanPortal 8086 / 8446 恢复闭环

- [ ] 首次全新安装/清数据后默认关闭（不强制开启），概览/弹层显示 `未开启（默认关闭 · 点这里开启）`。
- [ ] 手动开启成功 → 显示 `运行中 · HTTP :8086 · HTTPS :8446 · 端口监听正常`；LanPortal 首页 hero 显示 `运行状态：运行中 · HTTP 端口 8086 · HTTPS 端口 8446`；电脑访问 8086/8446 正常。
- [ ] 关闭开关 → 监听停止、守护通知消失、重开 App 保持关闭。
- [ ] 开启后 `adb shell am force-stop com.agentos.vmprobe` / 划掉任务/系统回收 → 守护恢复 8086；重启设备 → 开机恢复 8086；重开 App → 8086 自动恢复且切回主 Host。
- [ ] 低电保护触发后不拉起 LanPortal；充电恢复后自动拉起（含滞回）。
- [ ] 平板/V2055A 拉起 8086 后重跑 `resume_recheck_3dev.py` 10 项全 PASS（解决 3.5.145 的 4 项失败）。
- [ ] 平板队列 4 模板最终逐个完成/失败明确状态、任务不丢、商店不闪；平板授权后后台投屏实拍。

### 4) 接收端 1.0.17 遗留真机

- [ ] 开机自启开关：默认开启、关闭后重启不自动起前台服务、开启后重启自动起接收服务；中文说明与权限不新增危险权限。
- [ ] 自检卡/诊断页：「复制诊断」写入剪贴板、「分享/导出诊断」调起分享；导出 header 含权限/电池/通知/错误历史/近期网络重试记录。
- [ ] 断网重试与待处理 Seek UI：显示 `重试 x/3`、`待处理 Seek` 中文提示与手动重试按钮；断网→恢复后重试计数重置。

### 5) 其它遗留

- [ ] d803 面板焦点/按键复测（确保接收端在前台）、网络重试、Big5 清晰帧、错误历史非空诊断。
- [ ] 主 App 3.5.139/140/142 真实 WebView UI 项；四机跨机互投矩阵（视频/音频/图片/字幕/连播/续播/离开页面保活/新投屏替换/停止）。
- [ ] 2020/平板/ d803/V2055A 上线后补装最终包并核对哈希；X500 只碰接收端（勿动 vmprobe）。
