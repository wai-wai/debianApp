# 3.5.130 发版说明 — 全页面性能 / ANR 巡检与优化

- 日期：2026-12-29
- 版本：`versionCode 421 / versionName 3.5.130`
- 平台：Android 8+ / arm64（主线）
- 真机状态：**本轮真机测试留晚上，未触碰在线 X500**；软件闭环基于 AVD 3.5.130（Android 15 x86_64）完成巡检、优化、压测对比与功能回归（`ui_check_130.py` 17/17、`task_check_130.py` 5/5），未改接收端。

## 本版重点
- **全页面性能 / ANR 巡检**：系统排查 `MainActivity` 文件页、概览「我的服务」、任务页、服务详情、瘦身/清 tmp、服务商店、LanPortal、SiteView 等页面与入口，形成 `tools/perf-audit-3.5.130.md`（P0/P1/P2 问题表与修复方式）。
- **文件页虚拟化（P0）**：`fsList` 从 `ScrollView + LinearLayout` 全量 inflate（最多 200 行）改为 `ListView + BaseAdapter`（3 种 viewType：目录/文件行、空态、尾部提示），`FsRowHolder` 复用行视图；打开目录只 `notifyDataSetChanged` + 回顶；选择模式勾选只 notify 并保留滚动位置；目录统计改用已加载行数据，不再逐项 `isDirectory()` 主线程 stat。
- **概览「我的服务」分页懒加载（P0）**：`HOME_SVC_PAGE=12`，先过滤匹配列表，首屏只渲染 `min(匹配数, max(12, homeSvcLimit))` 张卡片；底部「显示其余 N 个服务（共 M 个）」按钮点击 `homeSvcLimit += 24` 展开；保留筛选/只看停了的/卡片点击/宽屏 3 列；每轮仅对可见卡片起探测线程，避免 40 服务时 80+ 线程/轮风暴。
- **任务历史分页（P0）**：`TASK_PAGE=30`，首屏仅渲染最近 30 条，底部「显示更早的 N 条任务（共 M 条）」按钮点击 `taskShowLimit += 60` 展开；搜索/筛选变化回顶时重置为 30；保留滚动位置恢复。83 条任务验证 5/5 PASS。
- **服务详情主线程 I/O 异步化（P0）**：`maccmsSiteGuardCard()` 的 `MaccmsSiteGuard.inspect`、`maccmsCastScriptCard()` 的 `DplayerSync.inspect`、`siteBackupCard()` 的 `/opt/backups` 扫描、maccms 模板缓存 `zipInnerVer(cf)` 全部移到后台线程，UI 先显示「正在检测… / 正在清点…」，完成后 `ui.post` 回写并检查 `isFinishing/isDestroyed/info.getParent()!=null`；`confirmClearTmp()` / `confirmSlimDown()` 的 `/tmp`、`/var/log`、模板缓存递归统计移后台线程，完成后弹确认框。
- **轻量慢渲染日志**：新增 `PagePerf.java`（tag `AgentOSPerf`），`selectTab`、`renderSvcPage`、`refreshHomeServices` 单次渲染 ≥300ms 输出 `slow-render page=<页面> ms=<耗时> views=<递归子 View 数>`，便于真机回归定位。
- **核对未改动项**：服务商店已为 `ListView + BaseAdapter`；LanPortal accept/serve 走后台线程池、无 WebView；SiteView 无 Java 大 HTML 拼接；多机/模板/日志/扫描列表条目受限不做过度改造；SharedPreferences `commit` 仅保留 `CastHistoryStore`（后台）与 `saveTplRun`（防划掉丢安装态），其余均 `apply()`。

## 实现位置
- 新增 `app/src/main/java/com/agentos/vmprobe/PagePerf.java`：慢渲染检测与递归 View 计数。
- `app/src/main/java/com/agentos/vmprobe/MainActivity.java`：文件页 `ListView + BaseAdapter` 与 `FsRowHolder`；概览分页 `HOME_SVC_PAGE/homeSvcLimit`；任务分页 `TASK_PAGE/taskShowLimit`；服务详情/备份/守卫/投屏脚本/zip 版本异步化；瘦身/清 tmp 后台统计；`selectTab` 与 `renderSvcPage` 接入 `PagePerf`。
- `tools/perf-audit-3.5.130.md`：巡检报告（P0/P1/P2、修复方式、AVD 压测前后对比）。
- `app/build.gradle.kts`：`versionCode = 421 / versionName = "3.5.130"`；构建配置 `artifacts/_build35130.gradle` 指向 `build-35130`。

## 验证（AVD emulator-5554，Android 15 x86_64，3.5.130 vc421）
- 合成重数据：`shared_prefs/services.xml` 40 个服务（1 个 maccms + 39 个压测服务）；`root/share/perf130` 220 个文件；`opt/backups` 12 个包；`etc/nginx/sites-enabled` 80 个配置；83 条任务历史。
- **冷启动**：基线 3.5.129 稳定约 12.06s（+12s827ms / +11s288ms）；优化后安装首启一次性 +16s364ms，后续稳定 +9s203ms / +10s079ms / +10s183ms / +9s230ms，均值约 9.67s（约 -19.8%）。
- **帧统计（dumpsys gfxinfo p50/p90，前→后）**：概览冷启首帧 1250/4950 → 500/4950ms；概览回切 400/1400 → 350/800ms；概览滚动 150/300 → 133/200ms；服务商店 550/1500 → 117/750ms（wall 7767→4557ms）；服务详情 89/133 → 113/250ms（差异在噪声范围，异步文本已加载成功）；文件页 220 项进入 109/300 → 81/105ms（wall 4308→3903ms）；文件页滚动 77/150 → 89/150ms；任务页（原 3 条）69/97 → 101/300ms。
- **内存与 ANR**：压测后 PSS 91,490 KB → 76,783 KB（约 -16%），RSS 15,052 → 15,000 KB；基线/优化后 `dumpsys activity lastanr` 均为 `no ANR has occurred since boot`，压测全程无新 ANR。
- **慢渲染日志证据**：`AgentOSPerf` 记录 `slow-render page=home_services ms=302~1383 views=128`（12 卡固定约 128 View，40 服务不再全量构建）。
- **LanPortal HTTP**（本机 forward）：`/` 1478/1104/1101 → 1320/1034/996ms；220 文件目录页 55/45/48 → 47/41/47ms；`/api/cast/history?limit=30` 34/21/15 → 45/25/18ms；均为后台线程处理，未见 UI 阻塞。
- **功能回归 `ui_check_130.py`：17/17 PASS**：概览分页按钮「显示其余 N 个服务（共 40 个）」展开；maccms 详情异步卡片文本加载完成（守卫/备份/投屏脚本均无「正在检测/正在清点」）；文件页 200 项加载/深度滚动/选择模式勾选不丢数据；任务页、服务商店打开、无 ANR。
- **任务分页专项 `task_check_130.py`：5/5 PASS**：首屏仅 30 条、滚到底显示「显示更早的 53 条任务（共 83 条）」、点击一次展开到全部 83 条且按钮消失、最旧「压测任务80」可见。
- 截图证据：`artifacts/3.5.130-test/130-after-home-services.png`、`130-after-home-expanded.png`、`130-after-svc-async.png`、`130-after-files.png`、`130-after-files-list.png`、`130-after-files-select.png`、`130-after-tasks.png`、`130-after-store.png`、`130-after-tasks-83.png`、`130-after-tasks-all.png`。
- 真机测试留晚上统一执行（见 `tools/night-regression-3.5.130.md`），未触碰在线 X500；未用 AVD 冒充实测。

## 构建
- clean 离线构建：`artifacts/3.5.130-test/clean-build.log`（`BUILD SUCCESSFUL in 59s`，`assembleDebug --offline`）；APK `build-35130/app/outputs/apk/debug/app-debug.apk`，`192,094,341 B`，SHA-256 `4d685a24d97e7b120c431081da6168e3a095a60934fb96347bd3d864b6bd39fa`；AVD `dumpsys package` 核对 `versionCode=421 versionName=3.5.130`，已 `adb install -r` 并压测。
- 分卷：`artifacts/apk-parts-3.5.130/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷 + 尾部），本地重组校验 `recombine 192094341 True`。

| 分卷 | 大小(B) | SHA-256 |
| --- | ---: | --- |
| apk.part0 | 16,777,216 | `865e5b9e9226ec325e6342fdd423fe3afb78c4a519cca1672dcfa8853f4e3502` |
| apk.part1 | 16,777,216 | `14d28cc8f8a67ffa42013e5256a9c2305b7527832c9efe5d1e066adbbcfbf3f1` |
| apk.part2 | 16,777,216 | `c9d4f99cd83adbfb26bd7c9029dbaea1f82a3303bcbb2c56eaab2f4fd3345302` |
| apk.part3 | 16,777,216 | `698f5b16ad98a3970094a6c13a2dcc797521f8ea417e422425cf60d5c5d1a294` |
| apk.part4 | 16,777,216 | `8fe5e9241435284f83bb838c51284b75e7a7d27d5e1e0e4ca45af108b1ff7e90` |
| apk.part5 | 16,777,216 | `1a2eea039b9a73078b58ba2c42ed38142f07f2cdeef2b0654404301ca54a0969` |
| apk.part6 | 16,777,216 | `18f7b11594247c7ad67c6484ec0486860ce10ab18a6469cb6792bd508122feec` |
| apk.part7 | 16,777,216 | `f494473b54568f30f85f091fced1757d5cdcafd7b1ce458fed3871be62ac281f` |
| apk.part8 | 16,777,216 | `294626a3bd696d86157a5e6e0c76924c89d9728126949be3ddca47a3a14587ac` |
| apk.part9 | 16,777,216 | `d2e431cb089cac942e064d172f34f7d84810748dbfd8dc9fc209542c29a8dfdc` |
| apk.part10 | 16,777,216 | `78a12f1f108fb609fcf966a8741be74075b204cf1ffcb82bc7e29135bf8eedbe` |
| apk.part11 | 7,544,965 | `c8e392a55c0566e6437bfa78dc13c09eb32507697fb1bb339050c268d5eb1ccd` |

## 发版
- Gitee Release `v3.5.130`（id `1537972`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.130
- 附件 13 个（`apk-manifest.json` + `apk.part0`~`apk.part11`，附件 id `4430925/4430980/4430990/4430995/4431000/4431008/4431013/4431019/4431025/4431031/4431036/4431037/4431040`）；匿名逐卷下载与整包重组校验 `total 192094341 full_sha_ok True all_ok True`（日志 `artifacts/3.5.130-test/release-verify.log`）。
- 旧版清理：已清理 `v3.5.129` 的 13 个旧 APK 分卷附件（日志 `artifacts/_del_35129_attachments.log`，编辑页附件数 13 → 0，Release 说明/tag/本地备份保留）；受 Gitee 1GB 附件配额限制，先清理旧附件再上传并校验通过。

## 真机待补（晚上统一执行）
- 见 `tools/night-regression-3.5.130.md`：四机/平板安装 3.5.130（vc421）并复测冷启动（logcat `Displayed`）、`adb logcat -s AgentOSPerf` 慢渲染、文件大目录滚动/勾选、概览 40+ 服务分页、任务 80+ 分页、8091 服务详情异步加载与快速返回不串写、LanPortal 文件页/预览 HTTP、`dumpsys gfxinfo`/`lastanr`/`meminfo`；同时累积 3.5.129/3.5.128/接收端 1.0.5/3.5.131 夜间清单。
