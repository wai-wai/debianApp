# 夜间真机回归结果 — 3.5.143（LanPortal 再投续播提示修复 + 4 台物理机集中回归）

> 执行时间：2026-12-30 19:15 ~ 20:55（UTC+8），四台在线物理机：`2020ba9a`（V1921A / `192.168.0.7:5555`）、平板 `A3FEUN4104H03842`（HEY2-W09 / `192.168.0.142`）、`d803a8e7`（X21A / `192.168.0.3`）、V2055A（`192.168.0.141:5555`）。X500 `ZSSWOR59U8TCSKNF`、AVD 离线未上线，未空等。
> 测试期间五号机/平板/d803/V2055A 媒体音量已压到 0/静音，接收端测试结束保持静音或 0；未操作 Gitee 网页与旧 Release 附件（若后续主控发版另行记录）。
> 历史累积清单见 `tools/night-regression-3.5.142.md`、`3.5.141.md`、`3.5.140.md`、`3.5.139.md`、`3.5.138.md` 及更早 3.5.132/3.5.133。

## 0. 安装与版本/哈希核对

| 设备 | 主 App 3.5.143 / 434 | 主 App base.apk SHA-256 | 接收端 1.0.14 / vc15 |
| --- | --- | --- | --- |
| 2020ba9a | ✅ 安装成功，`versionCode=434` `versionName=3.5.143` | `17c5bbaa2a73957b29885141d17300025a5488fe388ded4c2d2c061a4f2db74b` 与 clean 包一致 | ✅ 已安装并核对 `0978af73…14ef8` |
| 平板 A3FEUN4104H03842 | ✅ 安装成功（密码 250601/安装确认页自动点），434/3.5.143 | 同上，四机 `base.apk` `sha256sum` 均一致 | ✅ 同上 |
| d803a8e7 | ✅ 安装成功（900318），434/3.5.143 | 同上 | ✅ 同上 |
| V2055A `192.168.0.141:5555` | ✅ 安装成功（891212），434/3.5.143 | 同上 | ✅ 同上 |

- clean 构建：`build-35143/app/outputs/apk/debug/app-debug.apk`，**192,161,084 B**，SHA-256 `17c5bbaa2a73957b29885141d17300025a5488fe388ded4c2d2c061a4f2db74b`，MD5 `9b9f48f42b80c167bc63f99def994124`；aapt：`com.agentos.vmprobe` versionCode **434** / versionName **3.5.143**；分卷 `artifacts/apk-parts-3.5.143/` 12 卷 + manifest 重组一致（`artifacts/3.5.143-main/split.log`）。
- 安装日志与 UI 证据：`artifacts/3.5.143-real/install/`。

## 1. 3.5.143 修复项（P2：LanPortal「再投继续观看」toast 永不显示）

- 根因：`/api/cast/start` 立即响应中的 `startMsApplied` 是投屏投递前快照，异步 Seek 落地前恒为 `false`（`resumedFromMs` 正确）；LanPortal 再投 JS 用 `sj.resumedFromMs>0 && sj.startMsApplied` 拼 toast「已从 mm:ss 继续」，条件永不成立。
- 修复：`LanPortal.java` 第 920 行 replay JS 改为 `sj.resumedFromMs>0 && !sj.startMsIgnored`；状态轮询 JSON 的 `startMsApplied` 仍如实反映 Seek 最终落地（后续变 `true`），不提前谎报。
- 真机复测（`artifacts/3.5.143-real/resume_recheck.py`、`resume-recheck.txt/.log`）：
  - 4 台页面 HTML 均包含新条件、无旧 `resumedFromMs>0&&sj.startMsApplied`（4/4 PASS）。
  - 4 组轮转投屏（2020→平板、平板→2020、d803→V2055A、V2055A→d803）：立即响应 `resumedFromMs=15000` 或历史 `resumeMs=16000`、`startMsIgnored=false`；3 秒后状态 `startMsApplied=true`，接收端位置 16~17s；历史 `resumeable=true`、`resumeMs=15000/16000`；再投接着看落点 16~17s。
  - 结果：22 PASS / 2 FAIL；2 项 FAIL 均为 d803→V2055A 时 V2055A 接收端再次进入 D 状态（见 §4），`am force-stop` + monkey 重启接收端后单对重测 PASS（`after4s state PLAYING applied True resumed 15000 pos 0:00:17`，见 `d803-to-V2055A-retest.txt`）。
- 主机回归：`ResumeHarness` 47 项全 PASS（`artifacts/3.5.143-integration/hostmatch/hostmatch.log`）。

## 2. 接收端 1.0.14 / vc15 真机结果

| 设备 | 86 项控制点 E2E（带媒体 URL） | 其他 |
| --- | --- | --- |
| 2020ba9a | ✅ **86 PASS / 0 FAIL / 0 WARN** | — |
| 平板 A3FEUN4104H03842 | ✅ **86 / 0 / 0** | — |
| d803a8e7 | ✅ **86 / 0 / 0** | 字幕专项 **16 PASS / 0 FAIL**（`d803a8e7-subtitles.log`、`receiver/d803a8e7/subtitles/`） |
| V2055A | ✅ 重启接收端后 **86 / 0 / 0** | 首次挂起因接收端 D 状态，force-stop 后恢复；见 §4 |

证据：`artifacts/3.5.142-real/receiver/<设备>/e2e-results.json|.md`、`receiver/*-e2e.log`。

### 2.1 d803 接收端高级项与已知限制

- **轨道面板真实按键（PARTIAL）**：长按 `MENU(82)` 能打开面板（音轨 `und` / 字幕：关闭 / track 0 / 停止投屏）；`DPAD_DOWN` 可移动高亮到「字幕：关闭」与 track 0；`DPAD_CENTER/ENTER` 选择后重开面板焦点回音频行；**短按 MENU 关闭面板**。旧 `panel_probe.py` 用 `BACK` 关闭会退出 `PlayerActivity`，其结果作废；新证据在 `receiver/d803a8e7/panel2/`、`panel3/`。track 0 圆点仍可见、跨源关闭字幕偏好未完全闭环，标 PARTIAL。
- **SetNextAVTransportURI 队列连播 / OSD / GENA / 网络恢复 / 待处理 Seek / 诊断导出 / 跨源字幕偏好闭环**：本轮未完成真机补测（主机/历史证据保留，不冒充本轮通过）。
- 观察：d803 在大量快速 `stop/start` 期间出现一次 ExoPlayer `ERROR_CODE_DECODING_FAILED`，随后自行恢复，未判定为本版回归。

## 3. 主 App 累积清单结果

### 2020ba9a
- ✅ **3.5.132 站点守卫 13 项**：maccms 重启后详情自动体检 12 项通过 + 待修复 1 项；UI 点「一键修复网站」→ 按钮置灰「正在修复网站…」→ 12s 后 `last_report_state=已通过`、`last_report_summary=通过 13 项`，`maccms_site_guard.xml` 13 条 checks 全 `ok`，日志含 `SITE-GUARD-DB-OK | SITE-GUARD-NGINX-OK | SITE-GUARD-DONE`（`2020-guard-prefs.xml`、`guard-heal-busy.png`、`guard-heal-done.png`）。
- ✅ **守卫日志导出/脱敏**：完整日志弹窗显示「网站守卫完整记录/状态：已通过（通过 13 项）」，复制按钮 toast 截屏；导出落盘 `/sdcard/Download`（16940 B），`guard-ui/guard-export-latest.txt` 11486 字符含 13 项全部检查，正则未发现 token/sid/access_token/password/passwd 明文或 Bearer 泄漏。
- ✅ **3.5.142 断点续播**：见 §1 真机复测；历史续播、从头、非法/负数/超上限 `startMs` 中文提示在 `main-matrix/` 通过。
- ⚠️ **低电恢复观察**：电量 96% 充电中仍处低电保护态拦截远程启动，需 UI 点「一键恢复服务（30 个）」；恢复后 maccms 首次仅起 nginx/php-fpm，MySQL 3306 未监听，LanPortal `POST /services/control?port=8091&action=restart` 后恢复站点 200/88726 B。属既有恢复脚本顺序/竞态观察，未在本版改码。
- ⏸️ **3.5.141 真实 maccms 离开播放页后台自动下一集**（直链/解析页/无下一集）：未完成真机 UI 闭环，沿用 host harness `BackgroundNextHarness` 52 项通过；列入遗留。
- ⏸️ 3.5.139 切 Tab 保活、3.5.140 迷你条/浅色主题/断线重连真机 UI：未执行（主机 harness 通过）。

### 平板 A3FEUN4104H03842
- ⚠️ **3.5.132 多模板后台队列（PARTIAL）**：服务商店 77 模板/已装 0，依次通过 UI「安装→装并启动→放后台」入队 4 个模板，任务列表实时显示 1→2→3→4 项、`安装中 N / 已完成 N / 排队 N` 串行推进，任务未丢失：FileBrowser（20:23:50→20:24:07 完成）、OpenList（20:24:42→20:25:20 完成）、Syncthing（20:25:14→20:30:32 完成），苹果CMS（20:26:05 入队，20:30:38 开始「建目录 /opt/maccms10…」4%）。过程 vmprobe 进程中途死亡/重启后 `shared_prefs/tpltasks_v1.xml` 仍保留 4 条记录（前 3 条 `done/已完成，服务已启动`，maccms `running/4%`），`/opt/filebrowser`、`/opt/openlist`、`/opt/syncthing`、`/opt/maccms10` 目录均存在（`d803-syncthing` dpkg info 确认已装）。但重启后未观察到 maccms 自动续跑至完成（仍停在 running 4%），亦未做帧率级闪烁量化；标 PARTIAL，需确认进程被杀后的恢复策略。
- ⏸️ 3.5.139 切 Tab 投屏保活、3.5.140 迷你条/浅色主题/断线重连、接收端 1.0.14 字幕/轨道面板：未执行真机 UI 专项（86 项协议已过）。

### d803a8e7
- ✅ 3.5.142 断点续播/再投（作发送端）/ 3.5.141 后台续投静态 harness / 3.5.139/140 回归：主机 harness 通过；真机续播见 §1。
- ⚠️ LanPortal 8087 曾整端口 HTTP 超时而主 App 进程存活；`am force-stop` 后从桌面「Debian 环境」图标启动恢复，单次 `castStart` 2.44s 成功。判断为 vivo 后台冻结/瞬时问题，非代码定论（`d803-portal-hang-threaddump.txt`）。
- ⏸️ 接收端高级项见 §2.1。

### V2055A
- ✅ **LanPortal 8086/8446 HTTPS**：`/api/status` 返回 `port=8086, httpsPort=8446, httpsAvailable=true`；`https://192.168.0.141:8446/api/status`（忽略自签校验）HTTP 200 返回 `vivo V2055A · Debian 环境 3.5.143 (434)`；匿名 HTTP 401。2020 同样 8446 HTTPS 200；平板/d803 `httpsPort=0, httpsAvailable=false, httpsError=证书缺失`（记录现状）。
- ✅ **SSDP**：四台设备互相均能发现其余 3 台接收端（矩阵前探测）。
- ⚠️ **49152 可达性反复退化（已记录证据）**：接收端 `com.agentos.castreceiver` 在持续/快速投屏后多次进入内核 `D (disk sleep)` 状态（如 PID 14275，`/proc/<pid>/status` State D、线程 48，`/proc/<pid>/wchan=0`），导致 `http://192.168.0.141:49152` 连接/HTTP 超时、`curl` 返回 000、发送端 `/api/cast/start` 后状态回落非 active。`am force-stop com.agentos.castreceiver` + `monkey` 重启后恢复：`ps` 为 `S<`，SOAP `GetTransportInfo` 返回 `NO_MEDIA_PRESENT`，86 项 E2E 全过，d803→V2055A 续播重测 PASS。属 V2055A 设备/系统或 MediaCodec 级稳定性问题，尚未定位到 app 代码根因；记录为遗留风险。
- ✅ 跨机互投与续播补测通过（见 §5）。

## 4. 四台物理机跨机互投矩阵（`artifacts/3.5.142-real/main-matrix/matrix-results.json/.md`）

- 总览：**185 项 / 165 PASS / 20 FAIL**，逐条失败归类与干净复测（`followup.py`、`followup-results.txt`）：
  1. `cross-tablet->2020` 7 项失败：旧 d803→2020 会话残留污染；干净重测 6/6 PASS（start、PLAYING、pause、seek 18000 落点 18000ms、resume、stop 且 `lastEnd.reason=stopped`）。
  2. 图片投屏 `tablet->d803`、`V2055A->2020` 4 项失败：见 §5 根因（vivo 后台启动 PlayerActivity 受限）。打开接收端 App 后 d803 图片投屏 `PLAYING` 且 `PlayerActivity` 前台（`image-d803-receiverfg2.png`）；2020 视频投屏在接收端前台后 `PlayerActivity` 前台（`video-2020-receiverfg.png`）。
  3. 4 台续播 8 项失败：3.5.143 已修 UI 条件并复测通过（§1）。
  4. `replace-2020` 1 项失败：脚本在活跃会话上直接二次 `/api/cast/start` 被设计返回 409「已有投屏会话进行中，请先停止当前投屏」；非替换缺陷。干净复测：新投屏替换（他机顶替）通过，旧发送端 `active=false, lastEnd.reason=interrupted`，新接收端 PLAYING；同发送端 stop→再投其它设备通过（`followup-results.txt`）。
- 已通过矩阵项：12 对跨机 video + `zh-long.srt`（除 1 对被污染均通过 start/PLAYING/字幕 ready/pause/seek 18000/resume/volume 0/stop，SOAP 状态吻合）；每机 audio/image；queue 预载（`nextTitle=demo-audio.wav`、`nextPrefetched=true`、`nextSupported=true`）；历史续播 `startMs=15000` 落点正确、停止后 `resumeable/resumeMs`、按 resumeMs 再投落点正确、`startMs=0` 从头；负数/超 24h/非数字 `startMs` 中文提示与安全处理。

## 5. 重要真机发现：vivo 后台弹出界面限制

- 现场：2020 与 d803 在 vmprobe/LanPortal 前台、接收端 App 在后台时，投屏后 `PlayerActivity` 未自动前台：
  - 2020：视频 SOAP 可到 PLAYING，但前台仍为 vmprobe，屏幕不显示接收端画面；接收端图标手动启动后投屏立即 `PlayerActivity` 前台并显示 `demo-video.mp4`。
  - d803：图片投屏 SOAP 停在 `TRANSITIONING`；手动从桌面打开「AgentOS 投屏」后再投，4 秒内 `PLAYING` 且 `PlayerActivity` 前台。
- 权限检查：三台 vivo `appops get com.agentos.castreceiver SYSTEM_ALERT_WINDOW` 原均为 `ignore`；临时 `appops set ... allow` 未恢复（测试后已还原为 ignore）。需在系统权限页允许「后台弹出界面/显示在其他应用上层」或投屏前先打开接收端 App；属 OEM 后台活动启动限制，非本版代码回归，但影响无人值守自动弹出，列入后续引导/适配项。

## 6. 遗留与未执行（如实标注）

- 2020 3.5.141 真实 maccms 后台自动下一集真机闭环；平板 3.5.139/140 及 2020/d803 3.5.139/140 真机 UI；接收端 d803 SetNext 队列连播/OSD/GENA/网络恢复/重试/待处理 Seek/诊断导出/跨源字幕偏好闭环；平板 3.5.132 maccms 最终完成与进程死亡后续跑策略；3.5.142 回退本地续接真实 WebView 页面验证。
- V2055A 接收端 D 状态复现与根因未定位；d803/2020 vivo 后台弹出界面需用户授权或改用前台启动引导。

## 7. 证据索引

- `artifacts/3.5.143-real/install/`、`artifacts/3.5.143-main/clean-build.log`、`split.log`
- `artifacts/3.5.143-real/resume_recheck.py`、`resume-recheck.txt/.log`、`d803-to-V2055A-retest.txt`
- `artifacts/3.5.143-integration/hostmatch/hostmatch.log`
- `artifacts/3.5.142-real/main-matrix/matrix-results.json/.md`、`main_cross_matrix.py`、`followup.py`、`followup-results.txt`
- `artifacts/3.5.142-real/receiver/`、`d803a8e7-subtitles.log`、`d803a8e7/panel2|panel3/`
- `artifacts/3.5.142-real/guard-ui/`、`2020-guard-prefs.xml`、`guard-heal-*.png`
- `artifacts/3.5.142-real/tablet-queue/`、`tablet-queue.log`、`tablet-queue.log` 内 `tpltasks_v1.xml` 证据；设备 `shared_prefs/tpltasks_v1.xml`
- 截图：`image-d803-receiverfg2.png`、`image-2020.png`、`video-2020-check.png`、`video-2020-receiverfg.png`、`video-2020-receiverfg2.png`、`tablet-now.png`
