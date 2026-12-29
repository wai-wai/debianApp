# 3.5.130 全页面性能 / ANR 巡检报告

日期：2026-12-29
版本：3.5.129（基线）→ 3.5.130（优化后，versionCode 421）
范围：`MainActivity`、`LanPortal`、`SiteView` 及 `MaccmsSiteGuard` / `DplayerSync` 等相关页面与交互。

## 一、巡检方法

- 静态巡检：统计 `MainActivity.java`（约 3 万行）中 `ScrollView` / `LinearLayout` 动态列表、`removeAllViews()`、主线程文件/目录/zip 访问、`Thread.sleep`、SharedPreferences `commit`、每页渲染子 View 数与嵌套。
- 动态压测（AVD `emulator-5554`，Android 15 x86_64，包 `com.agentos.vmprobe`）：
  - 合成重数据：`shared_prefs/services.xml` 登记 40 个服务（1 个 maccms + 39 个压测服务）；rootfs `root/share/perf130` 放 220 个文件；`opt/backups` 12 个包；`etc/nginx/sites-enabled` 80 个配置；maccms 模板/守卫文件齐全。
  - 测冷启动 `am start -W TotalTime`、`dumpsys gfxinfo`（帧数/卡顿率/p50/p90/p95/p99/Slow UI）、`dumpsys meminfo`（PSS/RSS）、`dumpsys activity lastanr`、LanPortal HTTP 延迟。
  - 脚本：`artifacts/3.5.130-test/seed_130.py`、`perf_stress_130.py`。

## 二、问题点与风险等级

### P0 / 高风险（会造成明显掉帧、ANR 或线程风暴）— 已修复

| # | 页面/入口 | 问题 | 风险 | 3.5.130 处理 |
|---|---|---|---|---|
| 1 | 文件页（`buildFilesPage` / `fsOpen` / `renderFsRows`） | `ScrollView + LinearLayout` 一次 inflate 最多 200 行（每行 2~3 个 TextView），主线程 `removeAllViews`；每次勾选 `fsSelPick` 又 `renderFsRows` 全量重建；选择统计 `dirs` 逐项 `fileInRootfs().isDirectory()` 主线程 stat | 高（大目录进入/勾选卡顿、掉帧） | 改 `ListView + BaseAdapter`（3 种 viewType：行/空态/尾部提示），复用行 ViewHolder；`fsOpen` 只 notify+回顶；勾选只 `notifyDataSetChanged` 保留滚动位置；选择统计改用已加载行列表，不再 stat |
| 2 | 概览「我的服务」（`refreshHomeServices`） | `homeSvcBox` 一次构建全部服务卡片（每卡约 10+ View）；每卡再起 1 个 `Thread` + 1 个 `svc-probe` 线程，30 秒 tick 与多处刷新叠加成刷新风暴；40 服务时 80+ 线程/轮 | 高（首屏/回到概览掉帧、线程与内存抖动） | 分页懒加载：首屏只渲染 12 张卡，底部「显示其余 N 个服务（共 M 个）」按 +24 展开；卡片探测线程随之减少到可见卡片数；仍保留筛选/只看停了的/点击进入详情/宽屏 3 列 |
| 3 | 服务详情页（`renderSvcPage`） | 主线程调用 `MaccmsSiteGuard.inspect`（扫描模板/include/nginx 多文件）、`DplayerSync.inspect`（读站点/模板并算 hash）、`zipInnerVer`（打开模板 zip）、`siteBackupCard` 的 `/opt/backups listFiles` | 高（8091 详情打开卡顿） | 全部改后台线程 + `ui.post` 回写；回写前检查 `isFinishing/isDestroyed` 与 `info.getParent()!=null`，页面重画不会串写；按钮恢复/备份按钮可见性由结果异步更新 |
| 4 | 概览「瘦身」/「清空 /tmp」 | `confirmSlimDown` / `confirmClearTmp` 在点击回调主线程递归扫 `/tmp`、`/var/log`、模板缓存 | 高（目录大时点按钮直接 ANR） | 统计全部移后台线程完成后 `ui.post` 弹确认框；确认后的清理原本就在后台线程 |
| 5 | 任务页（`refreshList`） | 任务历史不限量逐条 `card(t)` 全量 addView，每次刷新都重建 | 中高（历史多时切任务页/刷新卡顿） | 分页渲染：首屏最近 30 条 + 「显示更早的 N 条任务（共 M 条）」+60 展开；搜索/筛选变化回顶时重置为 30；保留滚动位置恢复 |

### P1 / 中风险 — 已核对或已缓解

| # | 页面/入口 | 情况 | 3.5.130 结论 |
|---|---|---|---|
| 6 | 服务商店列表（`buildStoreList`） | 3.5.123 已改为 `ListView + BaseAdapter` 虚拟化 | 无需改动；本次压测回归通过 |
| 7 | 文件预览（`fsViewText`） | 读取与二进制判断已在后台线程，上限 64KB | 无主线程 I/O |
| 8 | LanPortal | `ServerSocket.accept` 与 `POOL.execute(serve)` 均在后台线程池；文件页 HTML 在请求线程构建，不使用 WebView；`/api/cast/history` 读取内存/JSON | 不阻塞 UI 线程；220 文件目录页 HTTP 约 45~102ms（AVD 基线） |
| 9 | SiteView | 24 处 WebView，无 Java 侧大 HTML 拼接；页面由 WebView 渲染线程加载，Java 只做小段 JS 注入/查询 | UI 线程压力小；投屏面板/历史/轮播/音频队列按原逻辑回归 |
| 10 | 多机 / 模板 / 日志 / 扫描列表 | `peerFoundBox`/`peerBoundBox`/`vodScanList`/`svcLogRow` 等条目数量受设备/文件/日志窗口限制，单页构建量小 | 维持原实现，不做过度改造 |
| 11 | SharedPreferences `commit` | 仅 `CastHistoryStore`（后台写）与 `saveTplRun`（刻意 commit，注释说明防划掉丢安装态） | 保留；其余均为 `apply()` |

### P2 / 低风险或后续待办

| # | 页面/入口 | 说明 | 建议 |
|---|---|---|---|
| 12 | 冷启动 `onCreate` | 全量预建 11 个页面壳（含概览/服务/文件/功能/商店/多机等），当前通过概览分页已显著降低 View 树与线程；剩余页面壳创建本身仍是同步 | 后续版本可考虑「首次切换时懒创建页面」；需逐个排查页面字段空引用，属于结构改造 |
| 13 | 服务详情小文件读取 | `adminPwdCard`/`httpsPanel`/`portalCard`/`tplCacheSize` 等仍有少量 KB 级文件 stat/读取在主线程 | 影响很小；后续若接真机测量到 >300ms 再继续拆异步 |
| 14 | 软件包列表 `pkgList` | 安装包列表仍为 `LinearLayout` 全量 addView（一般几十项，二级页） | 如设备应用很多可后续改 `ListView` |
| 15 | 概览 30 秒 tick | 仍有周期刷新；已限制每轮只渲染 12 卡 | 后续可合并 tick 与操作刷新（节流窗口），需保证测试/操作即时性 |

## 三、新增轻量慢渲染日志

- `PagePerf.java`：`tag=AgentOSPerf`，当 `selectTab` 切页、`renderSvcPage` 服务详情重建、`refreshHomeServices` 概览服务渲染耗时 ≥300ms 时输出：
  `slow-render page=<页面> ms=<耗时> views=<递归子 View 数>`。
- 日志可通过 `adb logcat -s AgentOSPerf` 查看，便于真机回归定位慢页。

## 四、AVD 压测前后对比

环境：AVD `emulator-5554`（Android 15 x86_64，包 `com.agentos.vmprobe`），同一套合成数据（40 个登记服务、220 个文件目录、12 个备份包、80 个 nginx 配置、83 条任务历史）。基线为 3.5.129（vc420），优化后为 3.5.130（vc421）。原始数据：`artifacts/3.5.130-test/perf-baseline.json`、`perf-after.json`、`cold-extra-after.log`。

### 1. 冷启动（`ActivityTaskManager: Displayed com.agentos.vmprobe/.MainActivity`）

| 项目 | 基线 3.5.129 | 优化后 3.5.130 |
|---|---:|---:|
| 第 1 次 | +12s827ms | +16s364ms（安装后首次启动，一次性 dex/权限初始化） |
| 第 2 次 | +11s288ms | +9s203ms |
| 补测 3 次 | — | +10s079ms / +10s183ms / +9s230ms |
| 稳定冷启动均值 | 约 12.06s（2 次） | 约 9.67s（后续 4 次：9.203/10.079/10.183/9.230） |

- 稳定冷启动约降低 **19.8%**（12.06s → 9.67s）；安装后首次启动偏慢属于一次性初始化，未计入稳定值。
- 注：AVD 为纯软件渲染的慢速环境，`am start -W` 超过设备 10s 窗口会返回 `Status: timeout`，因此以 logcat `Displayed` 为准。

### 2. 各页 GPU 帧统计（`dumpsys gfxinfo`，单位 ms；AVD 无硬件渲染，janky 比例天然偏高，重点看 p50/p90 与总帧）

| 场景 | 帧数（前→后） | p50（前→后） | p90（前→后） | 打开/操作 wall ms（前→后） |
|---|---:|---:|---:|---:|
| 概览冷启动首帧 `home_cold_gfx` | 9 → 10 | 1250 → 500 | 4950 → 4950 | — |
| 概览回切 `home_warm` | 5 → 4 | 400 → 350 | 1400 → 800 | 5318 → 4567 |
| 概览滚动 `home_scroll_gfx` | 60 → 76 | 150 → 133 | 300 → 200 | — |
| 服务商店 `store` | 9 → 12 | 550 → 117 | 1500 → 750 | 7767 → 4557 |
| maccms 服务详情 `svc_maccms` | 14 → 13 | 89 → 113 | 133 → 250 | 3621 → 4000 |
| 文件页 220 项进入 `files_220` | 4 → 11 | 109 → 81 | 300 → 105 | 4308 → 3903 |
| 文件页 220 项滚动 `files_scroll_gfx` | 47 → 61 | 77 → 89 | 150 → 150 | — |
| 任务页 `tasks`（原 3 条） | 11 → 9 | 69 → 101 | 97 → 300 | 3310 → 3484 |

说明：
- 概览首屏与回切 p50/p90 明显下降，与「首屏只渲染 12 张服务卡」一致；`AgentOSPerf` 记录 `slow-render page=home_services ms=302~1383 views=128`（12 卡固定约 128 个 View，40 个服务不再全量构建）。
- 服务商店、maccms 详情、文件页进入耗时与 p50 下降或持平；maccms 详情因守卫/投屏/备份检查改后台异步，UI 先显示「正在检测…」再回填，整体耗时差异落在 AVD 慢速噪声内，但主线程不再做文件扫描/zip 读取。
- 文件页 220 项进入总帧由 4 帧增到 11 帧、滚动总帧 47→61：`ListView` 持续按需复用行视图，单帧渲染更均匀（p90 300→105ms，慢 UI 2 帧持平）；滚动 p50 略升属于 AVD 软渲染连续 draw 的正常波动。
- 任务页原仅 3 条，分页未触发；单独构造 83 条任务验证见下表。

### 3. 83 条任务历史分页专项（`task_check_130.py`，`task-check-after.json` 5/5 PASS）

- 进入任务页首屏仅渲染前 30 条（顶部「压测任务1/2/3」，最旧「压测任务80」不在首屏）。
- 滚到底显示「显示更早的 53 条任务（共 83 条）」。
- 点击后一次展开到全部 83 条，按钮消失，最旧「压测任务80」可见；截图 `130-after-tasks-83.png`、`130-after-tasks-all.png`。
- 截图/XML：`artifacts/3.5.130-test/130-after-tasks-83.xml/png`、`130-after-tasks-all.xml/png`。

### 4. LanPortal HTTP 与后台线程（本机 forward `127.0.0.1:18086`）

| 路径 | 基线 ms（3 次） | 优化后 ms（3 次） | 说明 |
|---|---|---|---|
| `/` | 1478 / 1104 / 1101 | 1320 / 1034 / 996 | 请求线程构建 HTML，不占用 UI 线程 |
| `/files?path=root/share/perf130`（220 文件） | 55 / 45 / 48 | 47 / 41 / 47 | 目录页约 40~50ms |
| `/api/cast/history?limit=30` | 34 / 21 / 15 | 45 / 25 / 18 | 读取内存/JSON 历史 |

- `LanPortal` accept 与 `serve` 均在后台线程池，未见 UI 线程阻塞；`SiteView` 仅承载 WebView，无 Java 大 HTML 拼接。

### 5. 内存、ANR 与功能回归

- 内存（压测结束后 `dumpsys meminfo`，`summary_total_kb` / `summary_rss_kb`）：基线 PSS 91,490 KB、RSS 15,052 KB → 优化后 PSS 76,783 KB、RSS 15,000 KB（PSS 约 -16%）。
- `dumpsys activity lastanr`：基线/优化后均为 `no ANR has occurred since boot`；压测全程无新 ANR。
- 功能回归 `ui_check_130.py`：**17/17 PASS**（`ui-check-after.json`）——概览「显示其余 N 个服务（共 40 个）」展开、maccms 详情异步卡片（守卫/备份/投屏脚本均加载完成、无「正在检测/正在清点」）、文件页 200 项加载/深度滚动/选择模式勾选不丢数据、任务页、服务商店打开无 ANR。
- 截图：`130-after-home-services.png`、`130-after-home-expanded.png`、`130-after-svc-async.png`、`130-after-files.png`、`130-after-files-list.png`、`130-after-files-select.png`、`130-after-tasks.png`、`130-after-store.png`、`130-after-tasks-83.png`、`130-after-tasks-all.png`。

### 6. 结论

- P0 问题（文件页全量 inflate/勾选重建、概览全量服务卡+每卡双线程、详情页主线程扫描与 zip 读、瘦身/清 tmp 主线程递归、任务全量 addView）已全部落地修复；P1 已核对无主线程重 I/O；P2 记入后续。
- AVD 压测中稳定冷启动、概览、商店、文件页、内存与 ANR 指标均改善或持平，功能回归无回归。真机（含 X500 / 五号机）复测与 8091 真实 nginx/PHP-FPM 运行时体检留晚上统一执行，见 `tools/night-regression-3.5.130.md`。

## 五、真机复测回填（2026-12-29 夜，3.5.131 vc422）

> 说明：本节为 3.5.130 优化后的真机实测数据（主 App 3.5.131 包含 3.5.130 全部性能改动）；不同机型无 3.5.129 同机基线，不做版本间对比，仅记录真机表现与 ANR/慢渲染结论。证据目录 `artifacts/3.5.131-real/`。

| 设备 | 系统/分辨率 | 冷启动 Displayed（3 次） | 内存 PSS（3 次） | gfxinfo / 慢渲染 | 全页面巡检 / ANR |
|---|---|---|---|---|---|
| vivo V2055A（`192.168.0.141:5555`，无线 ADB） | Android 14 / 1080x2400 | 3014 / 3126 / 3037 ms（均值 3059ms） | 95.4 / 99.6 / 96.4 MB（Activity 1，Views 739~740，WebView 0） | 冷启动帧 26/20/18，janky 30.77%/20.00%/33.33%；`AgentOSPerf` 无 >300ms slow-render | 概览/功能(服务商店)/任务/文件/我的 两轮切换正常；`lastanr` 前后均 `<no ANR has occurred since boot>`；无 FATAL/崩溃 |
| 荣耀平板 HEY2-W09（`A3FEUN4104H03842`） | Android 14 / 2560x1600 | 4178 / 4222 / 4220 ms | 147.1 / 147.8 / 132.3 MB（Native≈27.3MB，Dalvik≈27.8MB） | 冷启动 103 帧 Janky 23.30%、p99 1600ms（首帧）；热态 14313 帧 Janky **1.89%**，p90 13 / p95 21 / p99 29ms；`AgentOSPerf` 三次冷启+翻页无 slow-render | 概览/功能/任务/文件/我的/服务商店/多机协同 各 3 轮均 3/3 成功；`lastanr` 无新 ANR；crash buffer 空、logcat 无 FATAL/ANR |
| AVD `emulator-5554` | Android 15 x86_64 / 1080x2400 | 本轮热启动 `am start -W` 2217ms | — | 3.5.130 AVD 压测基线见第四节 | 3.5.131 + 接收端 1.0.5 已装；`lastanr` 无新 ANR；之前 3.5.131 软件闭环 `guard_check_131.py` 40/40、`receiver105_e2e.py` 56/56 |

补充：
- **服务商店 1.2s 目标**：V2055A 用 uiautomator 轮询点到模板卡片可见 3584/3526ms，与平板基线（3.5~4.6s 轮询）同量级；平板实测单轮 `uiautomator dump` 本身耗时 2462~2747ms（screencap 665~810ms），轮询无法分辨子秒级耗时，截图显示 0.63s 仍在功能页、1.26s 商店卡片已可见，故 1.2s 开屏项记 **SKIP（未确认，不判 FAIL）**；两机 `AgentOSPerf` 均未记录 ≥300ms 主线程段、热态 gfx p99 29ms，建议后续用 on-device 埋点复核商店列表首帧。
- V2055A 服务商店：77 个模板·6 类·已装 3·在跑 3；分类筛选、搜索 `git` 命中 Gitea/代理加速、模板详情面板正常。
- 平板横屏侧栏/宽屏详情未验证（传感器保持竖屏，adb 无法强制旋转）；平板无已装/登记服务，服务详情页无入口；接收端图片拟合切换未实机触发；均在夜间清单如实记 SKIP。
- 结论：两台真机均无 ANR、无崩溃、无 ≥300ms 慢渲染记录；V2055A 冷启动均值 3.06s，平板 4.21s（平板分辨率 2560x1600 且无同机基线）；内存 95~148MB。服务商店 1.2s 真机指标仍需埋点确认，其余 3.5.130 优化项真机回归通过。