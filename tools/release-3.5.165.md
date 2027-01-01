# 3.5.165 / 456 发布与收口记录（2027-01-01）

## v3.5.165（versionCode 456）历史记录「换设备续播」

### 新功能
- **纯 JVM `CastHistorySwitchPolicy`**：历史可续播判定、候选过滤（排除原设备 UDN/IP、仅在线、手动添加设备参与、别名优先、稳定排序）、原设备在线/离线中文说明、无候选中文提示、`clampResumeMs`（非负/24h 上限/时长预留 1s）与 `CastResumePolicy` 接近结尾回退策略、队列最多 100 项按 path 重定位下标与下一项线索、AutoNext 保留、安全默认静音/音量 0/不自动播放，成功后只更新目标设备/进度/结果、失败严格返回原历史副本；共享文件校验存在，影视站要求页面与媒体 http(s)，旧缺媒体地址历史给出「缺少媒体地址…请打开页面后重新投屏」等中文说明。
- **三处「换设备续播」入口**：
  - LanPortal 最近投屏卡片与历史列表：对 `switchable` 项新增「换设备续播」按钮（保留接着看/接着听/从头播放/再投/打开页面）；新增 `GET /api/cast/history/switch/candidates?id=` 与 `POST /api/cast/history/switch`（form `id/udn`）；HTML 弹窗展示原设备说明、续播位置、队列/下一项、AutoNext、静音/音量 0 说明，候选搜索/单选、无候选提示与中文失败提示。
  - 主 App 影视站（SiteView）最近投屏历史：由纯文本列表升级为可滚动列表，逐项「换设备续播」按钮 + 候选单选弹窗与切换结果 Toast。
  - 主 App 首页：首页「正在投屏与最近使用」→ 电脑访问弹窗新增「最近投屏历史」入口，原生历史列表 + 换设备续播候选弹窗（修复 Android AlertDialog 同时 setMessage + singleChoice 在部分机型不显示候选列表的问题，改为 ScrollView + RadioGroup 自定义视图）。
- **续播序列**：复用现有 token/代理与 `SetAVTransportURI`→预载队列→`Seek`→同步静音/音量 0→`Play`（沿用历史播放态）；旧接收端不支持 Seek 沿用中文降级；成功后历史目标设备名/IP/UDN 更新为新接收端并保留/更新进度、队列与 AutoNext 线索；失败保留原历史并提示中文原因不崩溃。
- **与 3.5.164 中断上下文隔离**：历史续播不写入也不清理 `cast_interrupted_switch.json`/内存 interrupted；`Active.historySwitch` 防止 `onCastState/onCastEnded` 误清理旧中断上下文；显式停止/低电保护不覆盖原历史。
- **历史持久化扩展**：`CastHistoryStore.Entry` 私有扩展 `mediaUrl/mediaKind/mediaUa/autoNextEnabled/pageHasNext`（`/api/cast/history` 不暴露 `mediaUrl/mediaUa`，新增 `switchable`）；新增 `switchItem`、`updateAfterSwitch/Async`；影视站历史保存 source URL、媒体类型、UA、AutoNext 与页面下一集线索。
- **兼容性**：接收端保持 1.0.32/33，不改协议/端口；主 App 权限清单与 3.5.164 完全一致（aapt 14 项 uses-permission 无新增危险权限、无 `.so`）。

### 主机测试（纯 JVM）
- 新增 `CastHistorySwitchHarness`：**107 PASS / 0 FAIL**（`artifacts/3.5.165-main/cast-history-switch-harness.log`）——候选过滤/离线/仅原设备在线/手动设备/别名优先/排序、resumeMs 夹紧/接近结尾/过短/短媒体/图片/时长未知、队列截断与 path 重定位、nextIndex 计算、AutoNext 保留、暂停态不自动播、安全静音/音量 0、成功更新历史/失败不改历史、旧端降级提示、无候选中文提示。
- 回归 `CastInterruptedSwitchHarness`：**116 PASS / 0 FAIL**；`CastDeviceSwitchHarness`：**63 PASS / 0 FAIL**（日志同在 `artifacts/3.5.165-main/`）。

### 真机验证（2027-01-01，全程媒体音量 0/静音）
1. **LanPortal UI 真点击（首次 3.5.165 构建，2020ba9a）**：V2055A 原有历史 `lp-mycwtwf1-1`（v1.mp4，pos 6000/80000，队列 v1/v2，interrupted）；强制 `am force-stop com.agentos.castreceiver` 使 V2055A 离线后，Edge headless CDP 打开 LanPortal 并点击该行「换设备续播」：弹窗显示「原设备 V2055A 当前离线，不可选」、续播位置 0:06、队列共 2 项下一项 matrix/v2.mp4、自动连播开启、静音/音量 0 说明，候选不含 V2055A；选择 vivo X21A 点击「开始续播」成功。截图 `2020_history_switch_modal.png`、`2020_history_switch_after_click.png`、`2020_lanportal_history_switched.png`；恢复 V2055A 在线后 desc.xml 200。
2. **Harness/API 全链路 E2E**：`history-switch-e2e.log/json` 最终 **23 PASS / 0 FAIL**——V2055A 历史 `lp-mycwp909-2` 切到 d803：PLAYING、`resumedFromMs=6000/startMsApplied=true`、位置前进、`volume=0/volumeKnown=true/muted=true`、队列 v1/v2、`nextRel=matrix/v2.mp4/nextPrefetched=true`、SOAP d803 PLAYING/URI v1.mp4/RelTime 约 12s/volume 0/mute 1；历史更新为 vivo X21A/.3/UDN/playing/pos6000/queue/switchable，另一条 V2055A 历史保持不变；无 `files/cast_interrupted*` 文件产生；失败路径选原设备 409、目标不存在 404、缺 udn 400 且历史严格不变；停止后 active=false、历史保留队列/AutoNext/stopped。首次离线测试 22 PASS/1 FAIL 仅因测试期望离线原设备返回 404 而非 409，日志保留为 `history-switch-e2e-first-run.*`。
3. **最终 clean 构建 + 主 App 首页原生 UI 实测（2020ba9a）**：最终 APK 安装后点击桌面主 App 图标 → 首页「正在投屏与最近使用」→「最近投屏历史」→ 第一条可续播历史「换设备续播」：弹窗显示历史 v1.mp4、原设备 vivo X21A 已排除、续播位置 0:12、队列共 2 项下一项 matrix/v2.mp4、自动连播开启、静音/音量 0；候选列表可见（V2055A 192.168.0.141、V1921A），选择 V2055A 点击「开始续播」成功：状态 `PLAYING`、位置由 12000ms 前进到 16000ms、`resumedFromMs=12000/startMsApplied=true`、`volume=0/volumeKnown=true/muted=true`、`nextPrefetched=true`、`nextRel=matrix/v2.mp4`；历史 `lp-mycwp909-2` 更新为 V2055A / 192.168.0.141 / UDN `uuid:c5a4760b-11ff-3508-835b-0e56e9ca92b8` / playing / pos12000 / queue 2 项 / AutoNext true。点击停止后 active=false，历史为 stopped / pos43000 / 队列与 AutoNext 保留。截图 `2020_final_home.png`、`2020_final_history_list.png`、`2020_final_candidates.png`、`2020_final_switch_started.png`、`2020_final_switch_after.png`、`2020_final_state.png`、`2020_final_state_d803.png`，日志 `final-ui-stop-verify.log`。
4. **五机升级与最终状态**：2020ba9a、d803a8e7、KBUSQGGE998HH6R4、V2055A（192.168.0.141:5555）、A3FEUN4104H03842（平板）全部升级到 3.5.165/456，设备内 `base.apk` SHA-256 均为 `6f6e9c8b229e55a9ea3207fa631f2dd62d5c640ee02760f3b474f9ea3b04172f`（192,370,130 B），权限与 3.5.164 一致；接收端保持 1.0.32，五机 desc.xml 均 200（KBUS/平板自定义名保留：AgentOS-V1986A、AgentOS-HEY2）；测试结束已停止主 App 服务、恢复各机接收端首页、媒体音量 0/静音（vivo d803 扬声器 0 且 Muted=true），已清理 2020 测试共享媒体 `matrix`（`final-device-audit.log`）。

### 构建与校验
- clean 离线构建：`gradlew.bat --offline --init-script artifacts/_build35165.gradle clean :app:assembleDebug --no-daemon` → 最终含 MainActivity 候选弹窗修复后 clean：BUILD SUCCESSFUL in 1m7s（`artifacts/3.5.165-main/build.log`）。
- 最终 APK：`AgentOS-3.5.165-debug.apk`，192,370,130 B；SHA-256 `6f6e9c8b229e55a9ea3207fa631f2dd62d5c640ee02760f3b474f9ea3b04172f`；MD5 `1ed1e83904863bad8d9359f9b3d1ac94`；versionCode 456 / versionName 3.5.165，minSdk 26 / targetSdk 28。
- 分卷：`artifacts/apk-parts-3.5.165/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，16MiB/卷，末卷 7,820,754 B），本地重组校验一致。
- 权限清单与 3.5.164 完全一致（aapt `PERM_DIFF=EMPTY`；无新增危险权限、无新增/变更 `.so`）。
- 接收端：保持 `castreceiver-v1.0.32`（1.0.32/33）不重发。

### Gitee Release 与附件
- Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.165`（标题：`v3.5.165 历史记录「换设备续播」发版`）。
- 上传前清理 v3.5.164 旧 13 个 APK 附件（Release 页面保留；`artifacts/3.5.165-main/cleanup-35164.log` 剩 0）。
- v3.5.165 13 个附件：manifest `4504702` + part0..11 `4504706,4504709,4504713,4504716,4504719,4504720,4504724,4504734,4504739,4504740,4504749,4504750`（`release-submit.log`、`upload.log`、`finish.log`）。
- 匿名逐卷校验：`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192370130 manifest_sha256=6f6e9c8b229e55a9ea3207fa631f2dd62d5c640ee02760f3b474f9ea3b04172f`（`artifacts/3.5.165-main/release-verify.log`）。

### 发版后清理
- 清理过期 `build-35164/` 与旧分卷 `artifacts/apk-parts-3.5.164/`，保留 `build-35165/` 与 `artifacts/apk-parts-3.5.165/`；清理后 D 盘剩余空间约 52.7 GB。
