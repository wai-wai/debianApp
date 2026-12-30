# 夜间真机回归清单 — 3.5.137（投屏播放列表下一集预载）

> 节奏：本轮按用户指示只做软件/构建/主机验证，**未操作真机/adb/模拟器**；本清单在设备夜间统一上线后批量补装补测。
> 累积引用：`tools/night-regression-3.5.136.md`（3.5.136 遗留真机项全部仍然有效，未在本版重跑，需一并回归）。

## 0. 基线与安装
- [ ] 待上线设备：五号机 `V1921A/2020ba9a`（密码 891212）、vivo X21A / `d803a8e7`（密码 900318）、平板 `HEY2-W09 / A3FEUN4104H03842`（密码 250601）、V2055A、乐视 X500（Android 6，低版本观察项）、AVD `agentos35`（若可用）。
- [ ] 逐机 UI 自动化安装 clean APK `build-35137/app/outputs/apk/debug/app-debug.apk`（428 / 3.5.137，192,144,700 B，SHA-256 `138250fb…c9d3ff0`）；安装确认页/密码页由自动化点击完成，不等待人工。
- [ ] 复核版本号与 APK 哈希与清单一致；两机媒体音量压到 0/静音，全程低扰。
- [ ] 确认接收端版本：优先 AgentOS 投屏 1.0.10（支持标准 `SetNextAVTransportURI`）；旧版本接收端用于降级观察。

## 1. 本版新增：下一集预载（LanPortal 共享文件夹视频播放列表）
- [ ] 准备同目录 ≥3 个视频（含一集带同目录 SRT/VTT 字幕），目录页进入预览页投屏到 1.0.10 接收端。
- [ ] 观察主投屏成功后，发送端后台向接收端下发一次 `SetNextAVTransportURI`（SOAP 动作名、`InstanceID=0`、`NextURI` 为 `/castmedia/<token>/<下一集>` 可达 URL、`NextURIMetaData` DIDL 含标题与字幕 `agentos:subtitle` 字段）。
- [ ] 第二路 token 拉流：接收端请求下一集媒体 URL 与字幕 URL 时，`/castmedia/` 端点 200/206 返回正确文件，不出现 403/404/路径穿越；下一集字幕与当前项字幕口径一致。
- [ ] 最后一项：播放列表最后一集投屏成功后，不发送预载动作（无 `NextURI`）；无播放列表/单文件投屏同样不预载。
- [ ] 停止投屏：点停止后 best-effort 下发空 `NextURI` 清空；旧会话预载槽位被清空（不影响当前项已播内容）。
- [ ] 切换设备：先停旧会话并清空旧预载，新设备会话按新下一项重新预载；换设备后当前项进度/字幕保持既有行为。
- [ ] 旧接收端降级：对不支持 `SetNextAVTransportURI` 的接收端（401/500/fault/超时/异常），主投屏 SetAVTransportURI+Play 正常，LanPortal 状态/响应不受影响，日志仅有预载失败/跳过记录，无崩溃、无重复弹窗。
- [ ] 预载失败隔离：人为让下一集文件不可读/损坏，主投屏当前项照常播放，预载失败不阻断。

## 2. 既有投屏回归（本版改动邻接，需回归）
- [ ] LanPortal 共享文件夹视频/音频/图片投屏：设备发现、起播、暂停/继续/Seek、音量±/静音、停止、切换设备保进度、刷新恢复、回退本地。
- [ ] 外挂字幕：auto 匹配、手动选择、无字幕、坏字幕中文失败原因；DIDL `agentos:subtitle` 与字幕通道状态回显（沿用 3.5.134~3.5.136 用例）。
- [ ] 音频队列自动连播、图片轮播幻灯片：确认本版未接入预载的路径行为与 3.5.136 一致（不回归、不退化）。
- [ ] maccms `SiteView` 代理路径投屏（若设备上线）：起播/换集/自动连播/停止/历史记录不受本版改动影响。
- [ ] 低电保护、通知栏暂停/继续/下一集/停止、前台服务与通知清理、投屏历史记录写入与再投。

## 3. 3.5.136 累积遗留（沿用，未在本版重跑）
- 见 `tools/night-regression-3.5.136.md` §1 主 App 3.5.136（integ.py 52、recheck136 15、sub_match_136、siteview_proxy136 mock 28 + 真实接收端 VTT/ASS/GBK 前景 cue 像素帧、maccms/LanPortal 失败中文原因）。
- §2 接收端 1.0.9：X500 + d803 覆盖安装最终 release 复核 86 项、字幕 16 项、Big5 干净帧、轨道面板真实按键、跨源偏好切换/自动下一集/清空/异常回退。
- §3 其余：AVD 离线项、V2055A 5555 超时、2020ba9a/平板未安装、平板 3.5.132 多模板队列复测、V2055A 接收端 86 项/跨机投屏。

## 4. 记录与回填
- [ ] 逐项记录 PASS/FAIL/PARTIAL/SKIP 与证据（logcat、截图、SOAP 抓包/日志），失败项标注中文原因与复现路径。
- [ ] 回填 README / roadmap / release 文档与本清单实际结果；未跑项如实标注，不把主机 harness 结果当作真机结论。

## 接收端 1.0.10（CastReceiver，vc11）夜间真机项（累积）
- 详细清单：`artifacts/3.5.137-receiver-night-items.md`（A 队列连播 10 项 / B 最终 release 包全量回归 / C 1.0.9 遗留 / D 基线纪律）。
- [ ] X500（`ZSSWOR59U8TCSKNF`，只碰 `com.agentos.castreceiver`，严禁触碰 `com.agentos.vmprobe`）与 d803a8e7 覆盖安装最终 release 1.0.10 APK，复核 versionCode 11 / 1.0.10 / SHA-256 `9626c781…c55393`。
- [ ] 86 项协议回归 + 字幕专项 16/16 + Big5 清晰帧 + 1.0.9 面板真实按键/跨源偏好闭环（最终包）。
- [ ] SetNextAVTransportURI 真机队列连播：SetNext 成功 200、GetMediaInfo 回显 NextURI/NextURIMetaData、自然播完自动推进下一集继续 PLAYING 且不落 STOPPED、下一集字幕/音轨偏好恢复、Next 立即切换、Stop/新 SetAVTransportURI 清空队列、非法 URI 402 不动现有状态、待播加载失败停止不死循环、旧发送端零回归。
- [ ] 与主 App 3.5.137 联合验证：LanPortal 播放列表投屏下发预载、停止/切设备清空、旧接收端 1.0.9 静默降级不影响主投屏。
