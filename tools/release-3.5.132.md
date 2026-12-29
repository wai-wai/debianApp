# 3.5.132 发版说明 — 模板安装任务队列、网站守卫收口与商店性能优化

- 日期：2026-12-29
- 版本：ersionCode 423 / versionName 3.5.132
- 平台：Android 8+ / arm64（主线）
- 真机状态：**2026-12-29 夜四台物理机（2020ba9a / 平板 HEY2-W09 / d803a8e7 / V2055A 无线）已安装 3.5.132 vc423 并完成本版重点真机回归**；AVD emulator-5554（Android 15 x86_64）完成队列/取消/重启恢复验证。

## 本版重点
- **模板安装持久化任务列表 + 串行执行队列（修复多模板安装任务丢失）**：移除单槽 `tplRun`，改为唯一运行任务 `tplRun` + 持久化列表 `tplTasks`（SharedPreferences `tpltasks_v1`，最多 30 条，活跃任务优先）；状态 `QUEUED / RUNNING / DONE / FAILED / STOPPED`，每任务独立 id、状态、进度、中文详情、独立日志（`/var/log/agentos-tpl-<key>-apt.log`、`/tmp/agentos-tpl-<key>-after.log`、`/tmp/agentos-tpl-<key>.log`）、取消/重试。rootfs 同一时刻只跑一个 apt/模板任务，其余排队；「放后台」即入队并收起弹窗，可连续点多个模板全部进列表；任务行显示「安装中 x% / 排队中（前面 N 项）/ 已完成 / 失败 / 已停止」+ 独立取消/重试 + 清除已结束。Activity 重建/重启恢复任务，旧线程 `finally` 只清理自身任务，不再清掉新任务/持久化记录；启动时遗留 running/queued 转失败并写中文中断原因（可重试）；旧单槽 `tplrun` 自动迁移为失败任务。重复点同一模板防重入，已装/安装中给中文提示；失败任务保留并展示中文原因。
- **商店/概览任务列表与去闪烁**：`renderStore` 插入任务列表卡，概览顶部展示任务列表卡；`storeTick` 改为固定 6s 且仅状态指纹变化才重绘，状态不变不刷新，不再每 1.3s 整页重绘商店；其他 busy 判断统一用 `tplQueueBusy()`，多线程不再互踩 apt/rootfs/端口。
- **maccms 网站守卫收口（13 项）**：清理播放页 VIP 文案与分享/邀请锚点；新增第 12、13 项检查「VIP 文案清理」「分享锚点清理」；持久化体检报告/日志；新增完整日志弹窗、复制、导出入口；修复进行中按钮禁用态与防重入；`MaccmsSiteGuard.redactSensitive` 对 `token/sid/access_token/password/passwd/pwd` 参数及 `Authorization: Bearer/Basic` 脱敏，覆盖日志写入、读取、报告快照与导出。
- **服务商店模板详情性能**：`Templates.ALL_CACHE` 缓存减少重复构建；`PagePerf` 新增私有文件落盘 `files/agentos-perf.log`（仍保留 `AgentOSPerf` logcat），V2055A 实测 `store_render ms=43/29/33/36`、`template_detail key=gitea view=phone ms=128`（均 ≤1.5s）。
- **2020ba9a 3.5.127 非标准/DASH 自动下一集端到端**：真实源页 fallback-ep1 投 PC-Mock-DMR (49170)，模拟播完后 App 自动跳 `127 兜底自动下一集 EP2 DASH` 并向 DMR 投第二次 `SetAVTransportURI`；`dash_ep2_2020ba9a.py` **6/6 PASS**。
- **未改接收端**：本版仅主 App 代码与 asset。

## 实现位置
- `app/src/main/java/com/agentos/vmprobe/MainActivity.java`：持久化 `tplTasks` 队列、`installTemplateGo(t,startInBackground)`/`startNextTplTask`/`activeTplTask`/任务列表卡/独立取消与重试、`storeTick` 6s+指纹去重、`PagePerf.bindFile` 与 `PagePerf.log`。
- `app/src/main/java/com/agentos/vmprobe/MaccmsSiteGuard.java`：`redactSensitive` 脱敏接入日志/报告/导出；新增 VIP 文案与分享锚点检查（共 13 项）及持久化/完整日志/复制/导出。
- `app/src/main/assets/tpl/maccms-site-guard.js/.css/.sh/-check.sh`：守卫版本 `2026122902`，VIP/分享锚点隐藏与文本兜底。
- `app/src/main/java/com/agentos/vmprobe/PagePerf.java`：`bindFile(File)` 与持久文件日志（>256KB 保留尾部 1500 行）。
- `app/src/main/java/com/agentos/vmprobe/Templates.java`：`ALL_CACHE`。
- `app/build.gradle.kts`：`versionCode = 423 / versionName = "3.5.132"`；构建配置 `artifacts/_build35132.gradle` 指向 `build-35132`。

## 验证
- **AVD emulator-5554（Android 15 x86_64，3.5.132 同源码）队列验证**：OpenList「安装→放后台」任务列表显示「安装中 4%」；FileBrowser 弹「已加入安装队列 · FileBrowser 文件管理 / 排队中（前面还有 1 项）」且列表「安装中 1 · 排队 1」；取消 FileBrowser 确认后显示「已停止 / 重试」；返回销毁 Activity 后任务恢复；`am force-stop` 重启后恢复为「失败 1 · 已停止 1」，OpenList 显示中文中断原因可重试。证据 `artifacts/3.5.132-real/avd*.xml`、`avd-cancel.xml`、`avd-relaunch.xml`、`avd-restart3.xml`。
- **2020ba9a 守卫真机**：最终「状态：已通过 · 通过 13 项」；VIP/分享两项检查 ✓；PHP-FPM/nginx 运行中、`mac_group` 3 用户组、`mac_type` 24 分类、会员路由 302 实测；完整日志弹窗/复制/导出均通过（导出 `agentos-site-guard-20261229-223523.txt` 16,644 B、11284 字符，`token/sid/passwd` 参数命中 0）；`heal busy` 禁用态/「正在修复网站…」在较早一轮运行捕获截图 `guard-healing.png`；`TestRedact.java` 脱敏单测 PASS（token/sid/access_token/password/pwd 与 Bearer/Basic 均替换为 `***`）。证据 `artifacts/3.5.132-real/2020ba9a/guard132-results.json`、`guard-export-35132-final.txt`、`home-guard.html`、`detail-guard.html`、`play-guard.html`、`redact-test.log`。
- **V2055A 性能实测**：新 build 落盘 `files/agentos-perf.log` 成功读取：`store_render ms=43 / 29 / 33 / 36`，`template_detail key=gitea view=phone ms=128`，均 ≤1.5s；证据 `artifacts/3.5.132-real/v2055-agentos-perf.log`、`v2055-store-new.xml`、`v2055-detail-new.xml`。
- **DASH 自动跳 ep2（2020ba9a 真机）**：`fallback-ep1.html` 页面加载 PASS，PC-Mock-DMR 可见，EP1 开始投屏，`/debug/finish` 后自动显示 `127 兜底自动下一集 EP2 DASH`、`自动连播下一集 · 00:12 / 01:20`，mock DMR 收到第二次 `SetAVTransportURI`；`SUMMARY total=6 passed=6 failed=0`。证据 `artifacts/3.5.132-real/2020ba9a/dash-*`、脚本 `dash_ep2_2020ba9a.py`。
- **四台物理机安装**：`2020ba9a`（22:14:54）、`d803a8e7`（22:15:54）、`192.168.0.141:5555`（V2055A，22:16:48）、`A3FEUN4104H03842`（平板，22:18:27）均安装 `versionCode=423 / versionName=3.5.132`；平板需荣耀风险页/锁屏密码 `250601` 确认安装。`emulator-5554` 使用同源码 pre-clean 3.5.132 验证。

## 构建
- clean 离线构建：`artifacts/3.5.132-clean-build.log`（`BUILD SUCCESSFUL in 1m 31s`，`assembleDebug --offline`）；APK `build-35132/app/outputs/apk/debug/app-debug.apk`，`192,128,316 B`，SHA-256 `3bc88223fdb67cd31f151a9aa66b4a1ff06361439b1c4ae8ef8e0ba6f83388e3`，MD5 `16c2983b16bacbd7d660b7586ba3d11a`。
- 分卷：`artifacts/apk-parts-3.5.132/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷 + 尾部），本地重组校验 `recombine 192128316 True`。

| 分卷 | 大小(B) | SHA-256 |
| --- | ---: | --- |
| apk.part0 | 16,777,216 | a23ff523e302311008e11ad7a24dd35dcf38c0ea5cb60de9a58380875277dd6e |
| apk.part1 | 16,777,216 | 1e4467817ac15aab2deaec91be6bf30b68d1ed1c014d6e51ed0e51f64c339b51 |
| apk.part2 | 16,777,216 | f90c45f7f83380f1b6295a3142ee1232527204b3841fcac34db04f0f5e1a72a0 |
| apk.part3 | 16,777,216 | b27b86701632836a19a812a8bf21de5f44f4c40c92e476d2d33cdac1d538b425 |
| apk.part4 | 16,777,216 | ffde3275a00f84d355c7ebdffbe77251119e153805c92f61a52ab4bc4722be99 |
| apk.part5 | 16,777,216 | ca91f43d72445d6e23ecc7e9a0f5ab59eeb7ebb39a9990fa46babfc61210cb0f |
| apk.part6 | 16,777,216 | 9ae495371ec52dce2b996504fd20e53c18e23ee787dbc2a06a7e784278e745a0 |
| apk.part7 | 16,777,216 | ff78dd731e0b59a9eaf9ea53f6d12cf720b8a08ce85fdab36e591b0411f90335 |
| apk.part8 | 16,777,216 | e96c27b48f0d05373614df74b8e64d0207d37ededbfb19f8c9f1c77c4adcfe98 |
| apk.part9 | 16,777,216 | d97982626161a5e89a7a3fc3984ac90eaab12aa7bd8d83b478f91fbb46d59406 |
| apk.part10 | 16,777,216 | c12f8be2e328b1211f34145d3e154c961e68e5d09ee1c5dcb58ec1584ed3007d |
| apk.part11 | 7,578,940 | b9714b4c1907cf4b0f2913ae4825d4ce5f92057aa69f227ad8c56c795c431489 |

## 发版
- Gitee Release `v3.5.132`（id `1539873`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.132
- 附件 13 个（`apk-manifest.json` + `apk.part0`~`apk.part11`，附件 id `4437102/4437104/4437110/4437111/4437115/4437117/4437122/4437126/4437129/4437131/4437133/4437134/4437135`）；匿名逐卷下载与整包重组校验 `total 192128316 full_sha_ok True all_ok True`（日志 `artifacts/3.5.132-real/release-verify.log`）。
- 旧版清理：已清理 `v3.5.131` 的 13 个旧 APK 分卷附件（日志 `artifacts/3.5.132-real/cleanup-35131.log`，编辑页附件数 13 → 0；API 确认仅余源码包 2 项，Release 说明/tag/本地备份保留）；受 Gitee 1GB 附件配额限制，先清理旧附件再上传并校验通过。

## 限制与待补
- V2055A 之前误装 OpenList（端口 5244，于商店已有记录）仍保留，不作为本版缺陷；V2055A 接收端互投未验。
- 平板 USB 安装完成后短暂离线，平板连续 3~4 模板放后台队列真机复测与横屏任务列表未执行（AVD 队列/取消/重启恢复已验证）。
- Android 8/API<28 接收端 GIF 降级、KBUSQGGE998HH6R4 离线未测、3.5.111~3.5.118 旧累积项仍按夜间清单跟踪。
