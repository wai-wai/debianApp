# 夜间真机回归清单（3.5.131 网站守卫体检 + 3.5.130 / 3.5.129 / 3.5.128 / 接收端 1.0.5 累积项）

> 适用时间：2026-12-29 晚上物理手机/平板上线后。
> 当前状态：**2026-12-29 夜已执行（五台在线：2020ba9a / A3FEUN4104H03842 / d803a8e7 / 192.168.0.141:5555 V2055A / emulator-5554；KBUSQGGE998HH6R4 离线未测）**。主 App 3.5.131(422) 与接收端 1.0.5(6) 四台物理机安装与哈希校验通过。逐机结果、跨设备互投与未完成项见第 6 节；**无 FAIL，未改源码，未升 3.5.132**。3.5.131 软件闭环（AVD `guard_check_131.py` 40/40、clean 构建 422/3.5.131、分卷、Gitee Release）仍有效。
> 低版本兼容：按用户决定，Android 4.4 兼容版暂缓（仅记录在 `tools/roadmap-remaining.md` 待启动），本清单不包含低版本兼容变体测试。

## 0. 物料与设备
- 最新主 App：3.5.131 `versionCode=422`，`D:\work\virtual\build-35131\app\outputs\apk\debug\app-debug.apk`，`192,111,548 B`，SHA-256 `39f902a82e70d2051529931dd3c5ddd95096a3a9360f72ff108349bb69a59e0c`；分卷 `artifacts\apk-parts-3.5.131\`。
- 最新接收端：`AgentOS 投屏` 1.0.5 `versionCode=6`，`artifacts\castreceiver-1.0.5-release\AgentOS-CastReceiver-1.0.5.apk`，`5,566,763 B`，SHA-256 `5e51ff611daccbbed5893153de154dd335c225334311902bc803096352377cfe`，包名 `com.agentos.castreceiver`，`minSdk=21 targetSdk=28`；Release https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.5 。
- 测试媒体：`artifacts\3.5.128-test\share\q128\`（`a/a1.jpg`、`a/a2.jpg`、`a/a1.wav`、`b/b1.jpg`、`b/b1.wav`；如需自然播完自动下一首请使用 3 秒 WAV或手机端 mp3/m4a）；旧媒体 `artifacts\3.5.121-real\media\`；大图/GIF 测试素材 `artifacts\castreceiver-1.0.5-test\`（big-8000.jpg、panorama-12000x4000.jpg、animated.gif、many-frames.gif、big-header.gif、bad.jpg）。
- 测试页（PC 192.168.0.63:8766）：`/page127/fallback-ep1.html`、`/page127/fallback-click-ep1.html`、`/page127/parser-only.html`、`/page127/no-media.html`、`/page127/parser-wrap.html`（3.5.127 播放页兜底回归用）；必要时启动 `artifacts\cast111-test\origin_server.py 8766` 与 `artifacts\3.5.125-real\mock_dmr_manual.py 49155`。
- 夜间手机状态记录（以 `adb devices` 为准）：
  - `2020ba9a` vivo V1921A（1080x2340，密码 891212，LanPortal 8090/实际端口 8089，pwd `bBS2Ep8Ewv9f`）
  - `KBUSQGGE998HH6R4` vivo V1986A（Android 12/SDK31，IP 192.168.0.145，LanPortal 8086，Basic `agentos:ATwwKEzdVyaJ`）
  - `A3FEUN4104H03842` 荣耀 HEY2-W09 平板（Android 14/SDK34，IP 192.168.0.83，解锁/安装密码 **250601**，LanPortal 8086，Basic `agentos:64G8QarM6F8p`，已装接收端 1.0.4）
  - `d803a8e7` vivo X21A（Android 9/SDK28，IP 192.168.0.143，密码 900318）
  - `95897164690050H`（此前离线；上线则一并安装补测）
- 真机安装注意：vivo「外部来源应用」确认页需 `uiautomator dump` 取「继续安装」真实坐标点击，`am start` 报 4002 时点桌面图标启动；荣耀 HEY2 安装器风险确认 CheckBox +「继续安装」+ 锁屏密码 `250601`；每次安装后核对 `versionCode/versionName` 与 `base.apk` SHA-256 与 clean APK 一致。

## 0.1 3.5.131 maccms 网站守卫体检报告卡片（本版重点，晚上补测）
- [ ] 安装 3.5.131（vc422）后核对版本；在真实已安装 maccms 站点（nginx/PHP-FPM/mariadb 运行中）打开 8091 服务详情，确认「网站守卫体检报告」卡片显示状态行与 10 项检查（站点档案/守卫脚本/CSS-JS 版本戳/bottom-nav 导航/会员入口清理/会员路由 302/模板缓存/`mac_group` 用户组/分类授权/PHP-FPM/nginx）。
- [ ] 健康站点应为「已通过」或如实显示待验项；`curl -I http://127.0.0.1:8091/index.php/user/index` 实测 302 → `/`，`/user/*` 同样 302；核对 `mac_group` 存在守卫用户组、`mac_type` 分类授权完整、`SITE-GUARD-CHECK-DB/ROUTE` 解析正确并记录修复项数与时间。
- [ ] 破坏性（可恢复）验证：停 nginx/PHP-FPM/mariadb 后重新体检对应项显示「○ 未运行/未验」中文提示；临时改坏守卫 JS/CSS/SQL/SH、版本戳、bottom-nav 会员 tab、会员入口、nginx 302 规则或写入模板缓存，重新体检显示「✗ 待修复」及中文失败明细。
- [ ] 点击「一键修复网站」：后台执行 UI 不卡、按钮禁用防重入；修复后文件/缓存/nginx 规则恢复，数据库 `mac_group` 与分类授权补齐、路由重载，站点首页与后台仍可访问；显示最近修复时间/修复项数/中文记录与 `[manual]` 日志；真实 rootfs 执行 `/tmp/agentos-site-guard-check.sh` 输出合法 DB/ROUTE 结果。
- [ ] 点击「重新体检」：状态与「最近检查」时间刷新；快速连续点击不并发/不闪退；`am force-stop` 重启后最近检查/修复/时间/项数/日志保留；`dumpsys activity lastanr` 无新 ANR；全过程无崩溃。

## 0.2 3.5.130 全页面性能 / ANR 巡检与优化（累积未验证项，晚上补测）
- [ ] 安装 3.5.130（vc421）后核对版本；在真机准备 40+ 登记服务、200+ 文件共享目录、80+ 任务历史（可通过正常操作累积或临时合成，测试后可恢复）。
- [ ] 冷启动 3 次用 logcat `ActivityTaskManager: Displayed com.agentos.vmprobe/.MainActivity` 记录，确认真机首屏可交互、不 ANR；`adb logcat -s AgentOSPerf` 记录 `slow-render page= ms= views=`，重点看概览/服务详情/文件/任务页有无 >300ms 慢渲染并附值。
- [ ] 概览「我的服务」：首屏只显示 12 张卡；底部「显示其余 N 个服务（共 M 个）」点击后展开、筛选/只看停了的/排序/卡片点击进入详情/宽屏 3 列均正常；切换页面再回概览骨架不卡。
- [ ] 文件页：进入 200+ 目录流畅滚动到底；选择模式逐项勾选/取消滚动位置不跳、不丢数据；全选/批量操作/返回上级/刷新正常。
- [ ] 任务页：80+ 历史首屏 30 条，滚到底显示「显示更早的 N 条任务（共 M 条）」，点击展开后最旧任务可见；执行新任务后刷新、搜索/筛选、滚动位置保持正常。
- [ ] maccms（8091）服务详情：打开先显示「正在检测…/正在清点…」再异步回填，守卫/投屏脚本/备份/模板包版本均显示正确；加载中快速返回/切页不崩溃、不串写其它服务页；`确认清空 /tmp`、`瘦身` 统计期间不卡、弹窗中文正常。
- [ ] 服务商店筛选/搜索/宽屏详情不回归；LanPortal 首页/文件页/视频/音频/图片预览/最近投屏卡片正常；SiteView 投屏面板/历史弹窗/轮播/音频队列不回归。
- [ ] `dumpsys gfxinfo com.agentos.vmprobe`、`dumpsys activity lastanr`（无新 ANR）、`dumpsys meminfo com.agentos.vmprobe` 记录真机数据并回填 `tools/perf-audit-3.5.130.md`；对比 3.5.129 真机如可得。
- [ ] 3.5.131 maccms 网站守卫体检报告卡片（随后发布）真机补测见清单后续追加。

## 0.3 3.5.129 投屏历史记录与一键重投（累积未验证项，晚上补测）
- [ ] 安装 3.5.129（vc420）后核对版本；LanPortal 首页/视频/音频/图片预览页均出现「最近投屏」卡片；无历史时显示空态。
- [ ] LanPortal 投视频（手动停止→已停止；自然播完→已完成）、图片轮播停止（已停止）、音频队列自然结束（已完成）、投屏失败（失败）、远端提前停止（已中断）、低电（低电量停止）均写入正确中文结果与时长；同一会话不重复记录。
- [ ] 历史持久化：`am force-stop` 或划掉重启 App/设备重启后历史仍在；连续投屏超过 30 次仅保留最新 30 条且最近优先。
- [ ] 单条删除、清空历史生效；硬件/软件返回刷新后卡片与空态一致。
- [ ] 「再投」：`lanportal` 来源文件仍在时，对在线接收端与手动设备均能重投成功并新增历史；共享文件被删/移走后点击提示中文缺失且不启动；目标设备离线时中文离线提示。
- [ ] maccms 播放页投屏自然结束写入 `source=maccms`、标题、`pageUrl` 已去 `token/sid` 等敏感参数（不泄露 token），卡片显示「影视站」与「打开页面」且链接脱敏。
- [ ] 主 App SiteView 投屏设备弹层「最近投屏」弹窗显示最近记录（与 LanPortal 同源）、来源/设备/中文结果/时间/时长/失败原因/页面；刷新与清空可用；清空后 LanPortal 同为空。
- [ ] 确认主线程无磁盘 I/O 卡顿：快速打开/关闭历史卡片、弹窗不 ANR；大历史（30 条）下投屏结束不阻塞控制操作。
- [ ] 回归 3.5.128 轮播/跨目录音频队列、3.5.125 手动设备/IP 直连投屏不回归；低电保护后 `dumpsys battery reset` 恢复。

## 1. 四机/平板安装校验（3.5.131 + 3.5.130 + 3.5.129 + 3.5.128 + 接收端 1.0.5）
- [ ] `adb install -r` + UI 模拟确认页/密码，安装主 App 3.5.131（vc422）；核对版本与 `base.apk` 哈希一致。
- [ ] 安装/升级接收端 `AgentOS 投屏` 1.0.5（vc6，Android 8+ 真机与 TV 盒子/平板均覆盖）；核对版本与 `base.apk` 哈希一致。
- [ ] App 启动、LanPortal 首页 200、共享文件夹页面正常；证据记录到 `artifacts/night-3.5.131/<serial>/`。

## 2. 接收端 1.0.5 真机 / TV 盒子验证（重点）
- [ ] 大图：投屏 `big-8000.jpg`（8000×8000）与 `panorama-12000x4000.jpg`：不 OOM/不崩溃，日志含 `sample=4`/`decoded=2000x2000`/`secondary=true`（或对应二次降采样信息）、`image decoded`；低内存设备（如有）验证 OOM 后重试成功。
- [ ] GIF：`animated.gif` 正常动画播放且帧间截图不同；`many-frames.gif`（200 帧）触发帧数上限中文提示；`big-header.gif`（8000×8000）触发生成/体积保护中文提示；确认无崩溃/无黑屏残留。
- [ ] Android 8 以下（API<28）真机/盒子：GIF 降级提示为中文、静态首帧或提示可用；记录系统版本与实际表现。
- [ ] 坏图 `bad.jpg`：中文错误提示、会话回到 STOPPED，可继续下一次投屏。
- [ ] 方言与动作：小写 SOAP action、未知 action 返回 401 可容错；Seek/Pause/Resume/Stop 正常。
- [ ] 诊断：主界面网络/SSDP 卡片可见（电视/盒子遥控器可操作），诊断弹窗宽屏可读、复制/导出/关闭可用；`DiagLog.exportToFile` 导出文件含 `image decoded`、`SSDP socket bound`、`image fit reset` 等；GENA 订阅与变化 NOTIFY 正常。
- [ ] 投屏兼容：主 App 3.5.128 投屏大图/视频/音频到 1.0.5 正常播放、暂停/继续/停止、图片轮播/音频队列自动下一首不回归。

## 3. 3.5.128 LanPortal 投屏体验增强验证（累积未验证项）
### 3.1 图片轮播持久化 / 跨目录队列
- [ ] 文件夹页勾选图片 →「加入轮播清单」；切换目录再勾选图片 → 再次加入，计数提示累加且去重；非图片不进入清单。
- [ ] 点击「开始轮播清单」→ 自动打开图片预览并显示「已载入跨目录轮播清单 N 张」；选择接收端/手动设备开始投屏，按清单跨目录切图。
- [ ] 预览页轮播间隔（3/5/8/10/15 秒）与顺序（顺序/倒序/随机）修改后刷新页面仍保持；暂停状态刷新/重新打开仍保持；恢复暂停状态启动先不自动切图，点「继续轮播」后按间隔/顺序推进。
- [ ] 单目录多选轮播与原 3.5.127 行为兼容；空清单/未选图片给出中文提示。
- [ ] 「清空跨目录队列」清空图片轮播清单与音频队列并更新计数。

### 3.2 音频播放列表 / 跨目录队列与自动下一首
- [ ] 文件夹页勾选音频 →「加入音频队列」；切换目录继续加入，计数累加且仅接受 mp3/m4a/wav/ogg/flac/aac；空队列提示中文。
- [ ] 音频预览页显示「共 N 首 · 跨目录持久队列」，点击「投屏音频队列」从当前音频所在队列位置开始投屏到设备。
- [ ] 开启「播完自动播放下一首」：第一首自然播完后自动切到下一目录音频，页面不刷新；核对播放器/接收端实际播放与状态接口 `path`；再播完后提示「音频队列播放结束」并收起面板、无残留。
- [ ] 播放模式：顺序（到末尾结束）、列表循环（回到第一首）、单曲循环（重复当前）、随机（非当前随机）行为符合预期；关闭自动下一首后播完即停止并回到本地。
- [ ] 无设备/空队列/投屏失败/无法连接内网服务台时中文错误提示；手动停止后队列状态清理。
- [ ] 视频预览仍保持原播放列表/自动连播，不出现音频队列行。

## 4. 回归
- [ ] 3.5.127 播放页/投屏兜底：非标准/DASH 自动下一集、SPA 按钮兜底、解析源无直链中文提示、无媒体中文提示、解析地址解包投屏。
- [ ] 3.5.126 设备别名/编辑/连通性/排序/手动设备与接收端并存；投屏开始/暂停/继续/Seek/停止、图片轮播、通知栏、低电保护快速回归。
- [ ] maccms 首页/详情/播放页会员清理不回归；合规提醒：只测试自建/授权源，不记录/不传播违规片源信息。

## 5. 结果回填（如实）
- [ ] 逐项 PASS/FAIL/跳过原因与证据路径写入本文件；不把 AVD 结果写成真机通过。
- [ ] 回填 `README.md`（P247/P246/P245/P244）、`tools/roadmap-remaining.md`、`tools/release-3.5.131.md`、`tools/release-3.5.130.md`、`tools/release-3.5.129.md`、`tools/release-3.5.128.md`、`dist/app-update.json` 真机状态；接收端 1.0.5 同时回填辅助仓 `docs/VERIFY.md`（如适用）。
- [ ] 失败项附 logcat/截图/串号/版本并新建修复任务；清理临时 `adb forward` 与 Mock 进程。

---

## 6. 执行结果回填（2026-12-29 20:00~20:25，五台在线，如实）

> 结论：**无 FAIL**；2020ba9a 27 项 = **22 PASS / 5 PARTIAL / 0 FAIL / 0 SKIP**；平板 60 项 = **50 PASS / 10 SKIP / 0 FAIL**；V2055A 本机 5 项 = **5 PASS**；X21A 接收端 1.0.5 真机 **44/56 PASS**（功能项全 PASS，12 项失分仅因 vivo `adb logcat` 读不到接收端 app 日志）、LanPortal API **23/24**（唯一 FAIL 为当时 V2055A 未出现在 SSDP 列表，非产品失败）、3.5.128 UI **24/24**、3.5.129 历史 UI **8/8**、3.5.120 视频列表/控制面板 UI **10/10**；AVD 3.5.131 + 1.0.5 热启动 2217ms、无 ANR。**本轮未修改任何源码，未构建/未发布 3.5.132。** 证据目录：`artifacts/3.5.131-real/`（逐机子目录 + `cross/`）。

### 6.1 设备、安装与校验

| 设备（serial / 型号） | 系统 / 分辨率 / LAN | 主 App 3.5.131 (vc422) | 接收端 1.0.5 (vc6) | 安装/校验证据 |
|---|---|---|---|---|
| `2020ba9a` vivo V1921A | Android 10 / 1080x2340 / 192.168.0.144 | UI 模拟安装成功；`base.apk` SHA-256 `39f902a8…69a59e0c` 匹配 | 已装；SHA-256 `5e51ff61…27cfe` 匹配 | `2020ba9a/install-verify.txt` |
| `A3FEUN4104H03842` 荣耀 HEY2-W09 平板 | Android 14 / 2560x1600 / 192.168.0.142 | UI 模拟安装（风险勾选+继续安装+密码 `250601`）；SHA-256 匹配 | 已装；SHA-256 匹配 | `A3FEUN4104H03842/install-verify.txt` |
| `d803a8e7` vivo X21A | Android 9 / 1080x2280 / 192.168.0.19 | UI 模拟安装成功；SHA-256 匹配 | 已装；SHA-256 匹配 | `d803a8e7/install-verify.txt` |
| `192.168.0.141:5555` vivo V2055A（PD2055） | Android 14 / SDK34 / 1080x2400 / 192.168.0.141 | 已装（lastUpdateTime 19:20:54）；SHA-256 匹配 | 已装（19:27:42）；SHA-256 匹配 | `V2055A/install-verify.txt` |
| `emulator-5554` AVD | Android 15 x86_64 / 1080x2400 / 10.0.2.15 | 3.5.131(422) 已装；`am start -W` 热启 2217ms；无 ANR | 1.0.5(6) 已装 | 本轮 `adb shell dumpsys package` + 3.5.131 软件闭环 |
| `KBUSQGGE998HH6R4` vivo V1986A | ADB 离线；LAN 192.168.0.145:8098 在多机协同中显示 iqoo z1 在线 | **未安装/未测**（离线） | 未测 | 不纳入本轮通过统计；未触碰 X500 |

### 6.2 逐机结果

#### 6.2.1 `2020ba9a` — maccms 守卫卡片 / 运行态 / 3.5.127 / 3.5.129（27 项：22 PASS / 5 PARTIAL / 0 FAIL）
- **守卫体检报告卡片**：概览→「苹果CMS 影视站」8091 详情可达；初始「待修复 · 通过 10 项 · 待修复 1 项」（模板缓存 22 残留），一键修复后 **11 项全绿**（`guard-report-1.xml` / `guard-after-fix.xml`）。逐项：站点档案✓、守卫脚本✓、CSS/JS 版本戳✓、bottom-nav✓、会员入口清理✓、模板缓存修复后✓、会员路由 302✓（curl `/index.php/user/index`、`/user/login/index.html` 均 302→`/`）、`mac_group`✓（游客 group_id=1，共 3 组）、分类授权✓（24 类、64/1120 已授权）、PHP-FPM✓（9000 可连）、nginx✓（8091 可连）。
- **重新体检/修复/重启**：最近检查 19:33:44→19:35:02→19:36:16，快速连点无并发/闪退；一键修复修复项数 1、最近修复 19:37:08、中文记录与 `[manual] changed=1 ok=true` 日志可见；`am force-stop` 重启后报告由 startup-retry 重跑回显；全程 `lastanr` 无新 ANR、logcat 无 FATAL/Exception。
- **运行态**：停止后经详情「重新启动」拉起，8091/9000/3306 均 LISTEN；`/` 200、`/index.php` 200、`/admin.php` 200、`/admin8.php` 302→后台；详情/播放页 200。
- **3.5.127 播放页/投屏兜底（3.1/3.2 PASS）**：5 个 `/page127` 测试页在真机 SiteView 逐页验证——`fallback-ep1` 捕获 mp4 并投到 PC-Mock-DMR（代理 :8170，播放 00:02/01:20）；`parser-wrap` 解包真实 m3u8 投屏播放 00:04/01:20；`parser-only` 弹「无法投屏」中文提示、`no-media` 弹未检测到视频提示；`fallback-click-ep1` 点「下一集」后媒体变量更新可重新捕获（仅捕获验证）。设备弹窗发现 3 台在线（X21A/HEY2/PC-Mock），全程未投到其他真机。
- **3.5.129 历史/SiteView 弹窗（4.2 PASS，4.1 PARTIAL）**：两条 mock 投屏记录入历史，标题/「影视站」来源/设备/结果「已停止」/时间/时长/页面 URL 真机可见，`source=maccms`；「最近投屏」弹窗刷新/清空可用，清空后显示空占位。
- **5 项 PARTIAL（如实，不标通过）**：① 1.5 一键修复按钮为普通 TextView，未抓到 disabled 禁用态（防重入窗口未观测）；② 1.6 重启后 `[manual]` 日志在 3 条环形缓冲内被后续 startup-retry 挤出，未跨重启核对；③ 2.3 adb 无 root，日志仅终端截图留存、文件本体未导出；④ 2.5 播放页 HTML 仍有 1 行 VIP 文案/2 处分享锚点（首页/详情 0），与「会员入口清理」判定有出入，记为观察项；⑤ 4.1 测试页 URL 本身无 `token/sid`，脱敏剥离仅源码核对，未用带参页面做真机对照。
- **补充观察**：此前真机 SiteView 黑屏确认为服务刚恢复/加载窗口的瞬态；20:06 起 SiteView 正常渲染 maccms 首页（`2020ba9a/probe/siteview-now.png`），复测全部完成，非产品代码缺陷。未观察非标准/DASH 播完自动跳 ep2 的端到端导航（mock ep2 页面 200），SPA 页未实际投屏；遗留观察项。

#### 6.2.2 `A3FEUN4104H03842` 平板 — 性能/ANR/商店/LanPortal/接收端静检（60 项：50 PASS / 10 SKIP / 0 FAIL）
- 冷启动 Displayed **4178 / 4222 / 4220 ms**；PSS **147.1 / 147.8 / 132.3 MB**；热态 gfx 14313 帧 Janky **1.89%**（p90 13 / p95 21 / p99 29ms）；`AgentOSPerf` 三次冷启+翻页无 ≥300ms slow-render；概览/功能/任务/文件/我的/服务商店/多机协同各 3 轮全部 3/3 成功；`lastanr` 无新 ANR、crash buffer 空、无 logcat FATAL。
- 服务商店：77 模板、分类筛选「文件同步 12」正常、搜索 `git` 命中 Gitea/代理加速、模板详情面板可打开。**1.2s 开屏目标 SKIP（未判 FAIL）**：本机单轮 `uiautomator dump` 2462~2747ms、screencap 665~810ms，轮询无法分辨子秒级；截图 0.63s 仍在功能页、1.26s 卡片已可见。
- LanPortal 8086（Basic）：`/`、`/files/`、`/services/logs` 200；图片/音频/视频预览页 200；`/api/cast/history` 空；无凭据 401；文件页可进 `/root/share`；本机无 maccms 模板（已确认未装，不参与 maccms 项）。
- 接收端 1.0.5：主界面「就绪」、端点 `192.168.0.142:49152`、**SSDP 已绑定 1900（组播已加入）**、七张卡片齐全；网络诊断复制 toast/导出/关闭，导出 `cast-receiver-diag-20261229-193958.log`（1380B）含 `SSDP socket bound`；诊断日志弹窗复制/导出/清空/关闭，二次导出成功；FIT 切换入口存在（仅入口提示，未实机触发）。
- **SKIP（10 项）**：横屏侧栏/宽屏详情（传感器保持竖屏，adb 无法强制旋转）；服务详情页（无已装/登记服务）；接收端 FIT 实机切换（未投屏本地）；无同机 3.5.130 基线未做版本对比；其余商店子秒级项合并 SKIP。

#### 6.2.3 `d803a8e7` vivo X21A — 接收端 1.0.5 / LanPortal API / 3.5.128 / 3.5.129 / 3.5.120
- **接收端 1.0.5 真机：44/56 PASS**（失分 12 项均为 vivo X21A 上 `adb logcat` 读不到 app 日志，不能做日志断言，非功能失败）。实测 `photo.jpg`、`big-8000.jpg`、`panorama-12000x4000.jpg`、`animated.gif`（两帧截图 hash 不同）、`many-frames.gif`（静态首帧保护）、`big-header.gif`（静态首帧保护）、`bad.jpg` 回退 `STOPPED` 均正常；`demo-video.mp4`/`demo-audio.wav` PLAYING，`Stop`→STOPPED；协议方言 SetVolume 55/150→100、SetMute TRUE/off、Seek rel_time/plain/TRACK_NR、小写 pause/play、未知 action fault 401 均 PASS；GENA LastChange 别名/状态 NOTIFY PASS；接收端 UI 仪表盘「SSDP：已绑定」、快速检查、网络诊断弹窗、诊断日志弹窗、导出文件（`receiver105/exported-cast-receiver-diag-20261229-193759.log`，11190B，含采样/二次降采样/GIF 保护/legacy API26 提示自检）PASS；FIT_CENTER/CENTER_CROP 切换截图 hash `415e9fcc5a64` vs `72b665edb541` 不同，PASS。
- **LanPortal 设备/控制/历史 API：23/24 PASS**：SSDP 同屏发现 `AgentOS-X21A`、`AgentOS-HEY2`（真实平板接收端）、`PC-Mock-DMR`；手动添加 `192.168.0.63:49155`、重复 `duplicate:true`、别名「客厅 Mock 49155」、投视频+暂停/继续/音量 55/静音 1/0/Seek 5000/停止、改端口 49156 投图、lastUsed 置顶、排序 `lastUsed > online > latency`、历史 4 条字段正确均 PASS；唯一 FAIL：脚本硬断言 V2055A `192.168.0.141` 当时未在列表（当时其接收端未被 SSDP 发现），非产品失败。
- **3.5.128 跨目录轮播/音频队列：24/24 PASS**：q128/a、b、r 素材上传；跨目录轮播 2 张加入/去重/刷新保持 `sec=3/order=rev`、暂停恢复停第 2 张、继续 3s 切到跨目录 `q128/b/b1.jpg`、截图正常；音频队列从 a1.wav 起播→自动切 b1.wav→「音频队列播放结束」收起；图片/视频预览兼容。设备选择器列出 `AgentOS-X21A`/`AgentOS-HEY2`/`PC-Mock-DMR`。
- **3.5.129 历史 UI：8/8 PASS**：首页最近投屏 30 条（最新优先）、标签来源/设备/时间/时长、再投（AgentOS-HEY2 播放 ep1.mp4）、单删 30→29 提示「已删除 1 条投屏记录」、清空→空态「暂无投屏记录」、清空后新投 PC-Mock 停止写回 `已停止`（API 校验）。
- **3.5.120 视频列表自动连播/控制面板 UI：10/10 PASS**：3 个 6s 短片 ep1/ep2/ep3；顺序 ep1→ep2 自动切、列表循环 ep3→ep1、单曲模式播完不切下一集、播放模式 seq/list/one/shuffle 齐全、控制面板可见、UI 暂停→`PAUSED_PLAYBACK`、恢复。

#### 6.2.4 `192.168.0.141:5555` V2055A — 本机回归（5/5 PASS）+ 跨机
- 冷启动 Displayed **3014 / 3126 / 3037 ms**（均值 3059ms）；PSS **95.4 / 99.6 / 96.4 MB**（Activity 1、Views 739~740、WebView 0）；gfx 帧 26/20/18（janky 30.77%/20.00%/33.33%）；`AgentOSPerf` 无 >300ms slow-render；`lastanr` 前后无新 ANR、无 FATAL/崩溃。
- 多机协同扫描发现 4 台：HEY2-W09、iqoo z1（`192.168.0.145:8098`，已绑定）、V1921A、vivo X21A；已绑定 1 台 V1986A 离线/令牌失效；概览/功能(服务商店)/任务/文件/我的 两轮切换正常；文件页可进 `/root/share`。
- LanPortal 8086/HTTPS 8446：无鉴权 401、带鉴权 200；首页/文件页/HTTPS 入口 200；最近投屏空态；`/files/mkdir` 303、上传 303，3 个素材落在 `/root/share/v131-test` 核对仍在。
- 服务商店：77 模板·6 类·已装 3·在跑 3（Gitea:3000、苹果CMS:8091、Memos:5230 运行中）。**商店点开到模板卡片可见 3584/3526ms，未达 ≤1.2s 目标**；同平板基线及测量限制，如实记录为观察项/待埋点复核，不判失败。
- 接收端 1.0.5 已装且哈希匹配、49152 服务在监听；但本轮从 PC `GET http://192.168.0.141:49152/desc.xml` 返回 000（超时/不可达），其他门户 SSDP 列表也未列出 V2055A，故**未验证投到 V2055A 接收端的跨机投屏**（V2055A 作为发送门户已实测，见 6.3）。

#### 6.2.5 `emulator-5554` AVD
- 3.5.131(422) + 接收端 1.0.5(6) 已装；`am start -W` 热启动 2217ms；`lastanr` 无新 ANR；3.5.131 软件闭环 AVD `guard_check_131.py` 40/40、接收端 `receiver105_e2e.py` 56/56 沿用有效（见 `tools/3.5.131-test`/`castreceiver-1.0.5-test`）。

### 6.3 跨设备互投（真机，非同一设备回环）

| 发送端门户（共享文件/预览） | 接收端真机 | 内容 | 实测结果 | 证据 |
|---|---|---|---|---|
| X21A 8087 | 平板 `AgentOS-HEY2` 192.168.0.142:49152 | `q128/r/photo.jpg`；`q128/v/ep1.mp4` | 图片 PLAYING；视频 PLAYING 6s 后 completed；平板屏幕显示 ep1 播放画面，OSD「发送端: 192.168.0.19」00:01/00:06 | `cross/x21a-to-hey2-photo.png`、`x21a-to-hey2-video.png` |
| 平板 8086 | X21A `AgentOS-X21A` 192.168.0.19:49152 | `3.5.121-test/pic1.jpg` | PLAYING；X21A 屏幕显示 pic1，OSD「发送端: 192.168.0.142」 | `cross/hey2-to-x21a-photo.png` |
| V2055A 8086 | X21A `AgentOS-X21A` | `v131-test/a1.jpg`（8000×8000） | PLAYING；X21A 屏幕显示 BIG 8000x8000 图像 | `cross/v2055a-to-x21a-photo.png` |
| 2020ba9a 8089 | X21A `AgentOS-X21A` | `cross131/a1.jpg`（8000×8000） | PLAYING；X21A 屏幕显示 BIG 8000x8000，OSD「发送端: 192.168.0.144」 | `cross/2020ba9a-to-x21a-photo.png` |

- 四台物理设备均参与真实跨机互投（2020ba9a/V2055A/平板/X21A 作为发送门户，平板/X21A 作为接收端）；图片会话进行中再次 `start` 视频返回中文 `已有投屏会话进行中，请先停止当前投屏`，`stop` 后可正常起播（符合设计）。
- 未完成：投到 V2055A 接收端未验证（49152 从 PC 不可达/未被 SSDP 列出）；未投到 KBUS（离线）。

### 6.4 版本覆盖与遗留项（不把未测标通过）

| 项目 | 结果 | 说明/遗留 |
|---|---|---|
| 3.5.124 SSDP 固定窗口 | **PASS** | 四台门户均同时发现真实接收端 + PC-Mock-DMR；X21A 同屏发现 X21A + HEY2 + Mock |
| 3.5.125 手动添加/IP 直连 | **PASS** | X21A 手动 49155/49156 添加、重复、控制、删除 |
| 3.5.126 别名/编辑/排序/lastUsed | **PASS** | X21A API 23/24（唯一 FAIL 为 V2055A 当时未列出，非产品失败） |
| 3.5.127 播放页兜底 | **PASS（2020ba9a）** | 5 个测试页 + PC Mock 解包投屏通过；非标准/DASH 播完自动跳转端到端未观察、SPA 仅捕获未投 |
| 3.5.128 轮播/音频队列 | **PASS** | X21A 真机 24/24 + 接收端 1.0.5 真机功能全 PASS |
| 3.5.129 历史/再投/删除/清空/弹窗 | **PASS（X21A 8/8 + API；2020ba9a 4.2 PASS）** | 2020ba9a 4.1 PARTIAL：带 token/sid 真机脱敏对照未构造；X21A API 唯一 FAIL 为 V2055A 当时未列出 |
| 3.5.130 全页面性能/ANR | **PASS（真机无 ANR/慢渲染）** | 平板 1.2s 商店开屏 SKIP（uiautomator 轮询限制）；横屏侧栏 SKIP；V2055A 商店 3.5s 为慢基线观察项 |
| 3.5.131 maccms 守卫卡片 | **PASS（2020ba9a 11 项全绿）** | 5 项 PARTIAL 见 6.2.1（防重入禁用窗口/重启 manual 环形日志/日志本体导出/播放页 VIP 分享锚点/脱敏真机对照），不标通过 |
| 3.5.119/3.5.120 控制面板/连播 | **PASS** | X21A 3.5.120 UI 10/10；pause/volume/mute/seek API PASS |
| 接收端 1.0.5 | **PASS（真机功能）** | X21A 44/56（12 项日志断言因 vivo logcat 不可读，非功能失败）；平板诊断/SSDP 绑定 PASS；Android 8 以下仅自检日志，**无 API<28 真机，SKIP** |
| Android 8 以下 GIF 降级真机 | **SKIP** | 仅导出日志 `legacy-gif-api26=...` 自检证据，无硬件 |
| 3.5.111~3.5.118 旧累积项 | **部分未重跑** | 本轮按 3.5.124~3.5.131 重点执行；3.5.119 控制 API/3.5.120 连播已覆盖；其余见原清单与任务记录，不标通过 |
| X500 / KBUS | **未测** | X500 离线未触碰；KBUS ADB 离线未安装；LAN 多机发现中 iqoo z1 在线但未进行安装/回归 |

### 6.5 代码缺陷与后续
- 本轮未发现需要修复的代码缺陷，**未修改源码、未构建 3.5.132**；3.5.131 仍为当前发布版（`build-35131/app-debug.apk` SHA-256 `39f902a8…9e0c`）。
- 建议后续：① 真机加 on-device 埋点复核服务商店首屏 1.2s；② 有条件时补 Android 8/API<28 接收端 GIF 降级真机；③ 在 V2055A/平板横屏/带 token 的 maccms 页面补未覆盖项；④ 2020ba9a 播放页残留 VIP 文案/分享锚点与守卫「会员入口清理」口径统一（观察项，不影响守卫通过）；⑤ 3.5.127 非标准/DASH 播完自动跳 ep2 真机端到端导航补测。