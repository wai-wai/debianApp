# 夜间真机回归清单（3.5.131 网站守卫体检 + 3.5.130 / 3.5.129 / 3.5.128 / 接收端 1.0.5 累积项）

> 适用时间：2026-12-29 晚上物理手机/平板上线后。
> 当前状态：3.5.131 已完成软件闭环（AVD 3.5.131 模拟 rootfs `guard_check_131.py` **40/40**、clean 构建 422/3.5.131、分卷、Gitee Release）。**3.5.131、3.5.130、3.5.129、3.5.128 与接收端 1.0.5 的真机/TV 盒子验证尚未执行**；晚上按本清单累积补测并如实回填，不得用 AVD 结果代替真机。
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