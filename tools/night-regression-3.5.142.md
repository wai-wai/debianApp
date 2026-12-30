# 夜间真机回归清单 — 3.5.142（LanPortal 视频投屏断点续播）

> **补测记录（2026-12-30 19:15 起）**：本清单已随 4 台在线物理机集中回归执行；原 3.5.142 包（433）安装后完成接收端/主 App 项，发现再投续播提示 P2 并发布 **3.5.143（434）** 修复复测。逐项 PASS/FAIL/PARTIAL/SKIP、证据与遗留见 **`tools/night-regression-3.5.143.md`**；原清单复选框保留作追溯，不重复维护。

> 节奏：本轮按用户指示只做软件/构建/主机验证，**未操作真机/adb/模拟器**；本清单在设备夜间统一上线后批量补装补测。
> 累积引用：`tools/night-regression-3.5.141.md`（离开页面后台自动续投）、`tools/night-regression-3.5.140.md`（迷你条 + 断线重连）、`tools/night-regression-3.5.139.md`（离开页面保活/page_gone）、`tools/night-regression-3.5.138.md`（预载队列闭环）、`tools/night-regression-3.5.137.md`（SetNext 预载）、`tools/night-regression-3.5.136.md`（字幕匹配/接收端 1.0.9）遗留真机项全部仍然有效，均未在本版重跑，需一并回归。

## 0. 基线与安装
- [ ] 待上线设备：五号机 `V1921A/2020ba9a`（密码 891212）、vivo X21A / `d803a8e7`（密码 900318）、平板 `HEY2-W09 / A3FEUN4104H03842`（密码 250601）、V2055A、乐视 X500（Android 6，低版本观察项）、AVD `agentos35`（若可用）。
- [ ] 逐机 UI 自动化安装 clean APK `build-35142/app/outputs/apk/debug/app-debug.apk`（433 / 3.5.142，192,161,084 B，SHA-256 `eab600e7…629d0`）；安装确认页/密码页由自动化点击完成，不等待人工。
- [ ] 复核版本号与 APK 哈希与清单一致；两机媒体音量压到 0/静音，全程低扰。
- [ ] 确认接收端版本：1.0.14（最终 release，重点观察起播/重试 Seek 排队与位置一致性）、1.0.10/1.0.11/1.0.12/1.0.13 用于协议、预载、网络恢复、重试回归；旧版本接收端用于降级观察。

## 1. 本版新增：断点续播
- [ ] **起始进度传参**：投屏面板/历史再投带有效进度时，`/api/cast/start` 携带 `startMs`；负数/超 24h/非法值被忽略并在响应/状态带 `startMsIgnored/startMsNote` 中文提示；图片与旧调用（不传 startMs）行为不变。
- [ ] **就绪后可靠 Seek**：Play 后等待接收端进入 PLAYING/已暂停再 Seek；起始进度落在断线/上次位置；Seek 偶发失败按短退避重试，仍失败时降级从头、不阻断投屏、不报错弹窗。
- [ ] **状态回显**：面板/状态 JSON 显示 `resumedFromMs/startMsApplied/startMsIgnored/startMsNote`；续播成功显示「已从 mm:ss 续播」；Seek 失败时降级从头并提示。
- [ ] **历史接着看 / 从头播放**：历史条目进度 ≥5s、时长 >60s、未到 90% 末尾时卡片显示「上次看到 mm:ss」与「接着看 / 从头播放」；接着看默认带 `startMs=resumeMs`，从头播放传 0；无进度/旧历史条目不出现续播选项，兼容不回归。
- [ ] **回退本地续接**：停止/自然结束/失败回退本地预览时，本地 video 续接到远端当前进度，按原播放状态恢复（原在播继续播、原暂停保持暂停），不误播、不双声。
- [ ] **边界**：接近末尾（≥90%）、超短片段（<60s）、极短进度（<5s）不做续播；maccms/SiteView 本地续播保持原样；音频队列/图片轮播不变（音频按历史进度续播为可选增强，本轮未实现）。
- [ ] 平板/浅色主题、不同字号下面板「已从 mm:ss 续播」与修正文案不截断、不压盖。

## 2. 既有投屏回归（本版改动邻接，需回归）
- [ ] 3.5.141：离开页面后台自动续投、线索采集与持久化、抓取成功续投同一接收端单会话、解析失败 completed 中文收尾、停止/低电/新投屏抢占。
- [ ] 3.5.140：迷你条可见性/文案/按钮/进度/隐藏/打开控制；断线进入重连不回退本地、退避序列、恢复回补（状态/进度 Seek/GENA/预载/通知）、同 UDN 换 IP、超窗 interrupted 收尾、停止/低电抢占。
- [ ] 3.5.139：离开播放页/返回/切 Tab/进其他详情/SiteView finish/页面跳转，投屏不被打断；页面销毁后自然播完走 page_gone 收尾；通知点回重建重连；本地 video 不双声。
- [ ] 3.5.138：LanPortal 视频/音频队列预载、接收端自动推进同步、快速推进不漏检、末集清空、停止/切设备清空重载、下一项状态 API/页面文案。
- [ ] 3.5.137：SetNext 下一集预载、第二路 token、预载失败隔离。
- [ ] 3.5.136：外挂字幕 auto 匹配/手动选择/无字幕/坏字幕中文失败原因、字幕状态回显。
- [ ] LanPortal 共享文件夹视频/音频/图片投屏、设备发现、暂停/继续/Seek、音量±/静音、切换设备保进度、刷新恢复、回退本地；通知栏暂停/继续/下一集/停止、前台服务与通知清理、投屏历史写入与再投。

## 3. 3.5.136~3.5.141 累积遗留（沿用，未在本版重跑）
- 详见 `tools/night-regression-3.5.141.md` §1~§5、`tools/night-regression-3.5.140.md` §1~§5、`tools/night-regression-3.5.139.md` §1~§5、`tools/night-regression-3.5.138.md` §1~§5、`tools/night-regression-3.5.137.md`、`tools/night-regression-3.5.136.md`，包括 maccms/SiteView 代理路径、接收端 1.0.9 X500+d803 86 项/字幕 16 项/Big5/面板按键/跨源偏好、AVD 离线项、V2055A 5555 超时、2020ba9a/平板未安装、平板多模板队列复测、V2055A 接收端 86 项/跨机投屏等。

## 4. 记录与回填
- [ ] 逐项记录 PASS/FAIL/PARTIAL/SKIP 与证据（logcat、截图、SOAP 抓包/日志、起始进度与 Seek 时序日志），失败项标注中文原因与复现路径。
- [ ] 回填 README / roadmap / release 文档与本清单实际结果；未跑项如实标注，不把主机 harness 结果当作真机结论。

## 接收端 1.0.9 ~ 1.0.14（CastReceiver，累积）夜间真机项
- 1.0.10 详细清单：`artifacts/3.5.137-receiver-night-items.md`（A 队列连播 10 项 / B 最终 release 包全量回归 / C 1.0.9 遗留 / D 基线纪律）。
- 1.0.12 详细清单：`artifacts/3.5.140-receiver-night-items.md`（A 网络恢复 8 项 / B 最终 release 包全量回归 / C 1.0.9~1.0.11 carry-over / D 基线纪律）。
- 1.0.13 详细清单：`artifacts/3.5.141-receiver-night-items.md`（A 播放网络抖动重试 6 项 / B 全量回归 / C 1.0.9~1.0.12 carry-over / D 基线纪律）。
- 1.0.14 详细清单：`artifacts/3.5.142-receiver-night-items.md`（A 起播/重试 Seek 排队 6 项 / B 全量回归 / C 1.0.9~1.0.13 carry-over / D 基线纪律）。
- [ ] X500（`ZSSWOR59U8TCSKNF`，只碰 `com.agentos.castreceiver`，严禁触碰 `com.agentos.vmprobe`）与 d803a8e7 覆盖安装最终 release，复核版本/SHA-256。
- [ ] 86 项协议回归 + 字幕专项 16/16 + Big5 清晰帧 + 1.0.9 面板真实按键/跨源偏好闭环（最终包）。
- [ ] 1.0.10 队列连播：SetNext 200、GetMediaInfo 回显 NextURI/NextURIMetaData、自然播完自动推进继续 PLAYING、下一集字幕/音轨偏好恢复、Next 切换、Stop/新 SetAVTransportURI 清空、非法 URI 402、待播失败不死循环、旧发送端零回归。
- [ ] 1.0.11（在位）：预载 OSD、可选自定义状态动作；与主 App 离开页面/后台续投联合验证接收端侧播放不被中断。
- [ ] 1.0.12（在位）：网络切换/WiFi 重连/监听异常自动重建，保留会话/进度/队列预载/字幕；WiFi 开关/AP 切换/断网恢复后 SSDP 可重新发现、控制接口正常、GENA 订阅继续收事件；中文诊断日志。
- [ ] 1.0.13（在位）：网络抖动重试 OSD「网络波动，正在重试 x/3」/恢复/耗尽收尾/永久失败快速失败；与 1.0.14 Seek 排队联合验证。
- [ ] 1.0.14（最终 release）：`SetAVTransportURI+Play` 后立即 `Seek`/startMs 不丢目标、不跳回 0；TRANSITIONING/BUFFERING/重试中 Seek 排队并在就绪后应用；重试恢复从上次位置继续；`GetPositionInfo`/`GetTransportInfo`/GENA LastChange 位置状态与实际一致；队列预载/字幕/轨道偏好/网络恢复/重试策略全量回归。
