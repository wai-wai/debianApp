# 3.4.88 发版说明

- 版本：versionCode 280 / versionName 3.4.88
- APK：app-debug.apk，152,732,435 B，sha256 05d374ddb624c78aa0325393495c5fb6a32e8545c18cb5809e5d0fb7bb58aca8（clean 构建，双机已装 + 分卷上传的同一份）
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.88/apk.part0（83886080 B，sha256 f16bb29bbc79b3f9e0a82de7e9ee1c552f3ca8153c0e020f4be66251a462a0ca）、apk.part1（68846355 B，sha256 df4e278aac4746b413f8132ff8bb056f9d1b8154e74887f5b37c3b982541dd4c）、apk-manifest.json
- 构建说明：旧 `app\build\outputs\apk\debug\app-debug.apk` 被本机进程占用无法删除，本轮用 Gradle init 脚本 `artifacts\_build388.gradle` 把 buildDirectory 改到 `D:\work\virtual\build-388\<project>` 做 clean 构建：`.\gradlew.bat -I artifacts\_build388.gradle clean assembleDebug --offline -q`。

## 变更

1. **服务资源统计纳入子进程树**（`MainActivity.java`）：
   - 新增 `procSnapshot()` / `procStatInfo(pid)` / `procTreeSample(pid)`（插在 `procRssKb()` 后）：扫描 `/proc` 所有数字目录，解析 `/proc/<pid>/stat` 得 ppid 与 utime+stime，读 `statm` 得 RSS，按 uid 可读的进程建 `ppid -> children` 映射，再从服务主 pid 做 BFS 求和并去重，返回 `{ticks 合计, RSS 合计 KB, 进程数}`；快照结果缓存 700ms（`PROC_LOCK` + `procSnapAt` + `procSnap`），概览多张卡片共用一次扫描。
   - 原因：首版用 `/proc/<pid>/task/<tid>/children`，一号机 Android 10 内核不存在该文件，只能读到主进程；改为全量扫描 `/proc` 建树后跨内核可用。
   - `homeSvcRes()` 与 `probeSvcRes()` 改用 `procTreeSample(pid)`；文本在进程数 >1 时追加「· N 个进程」；详情仍带「· pid X（点一下重测）」。
2. **守夜即时巡检**（`MainActivity.java`）：
   - `svcWatchTick()` 拆为：`svcWatchTick()` 重新排期并调用 `svcWatchScan()`；`svcWatchScan()` 带 `watchScanBusy` 并发保护与 `lastWatchScanAt` 时间戳，扫描线程 `try/finally` 在 `ui.post` 里复位占用标记；原有 portAlive / failCount / WATCH_PAUSED / TRIP_AT / 拉起逻辑保持不变。
   - 新增 `watchNudge()`：页面结束中或扫描进行中直接返回；rootfs 未安装不巡检；距上次扫描 <20 秒不重复；否则立即 `svcWatchScan()`。
   - `onResume()` 在原有 `>60000` 才 `autoStartServices()` 的逻辑后追加 `ui.postDelayed(this::watchNudge, 6000)`，覆盖回到前台 / 解锁场景。
   - 新增动态 `BroadcastReceiver watchNetR` 监听 `android.net.conn.CONNECTIVITY_CHANGE`，收到后延迟 2.5 秒 `watchNudge()`；`onCreate()` 在 `setContentView` 后注册，`onDestroy()` 开头注销（均 try/catch）。
3. **真机验证（一号机 2020ba9a，Android 10，3.4.88 / 280）**：
   - 子进程统计：概览苹果CMS 卡显示「内存 213.7 MB · CPU 1% · 14 个进程」（旧版单 pid 只有 6.3 MB）；详情显示「内存 196.7 MB · CPU 闲着 · 14 个进程 · pid 8962」；其他单进程服务（FileBrowser 8080、qBittorrent 8085、Caddy 8088、mihomo 7890、Memos 5230、AdGuard 5060）不显示进程数后缀（`overview-proctree.png` / `detail-proctree.png`）。
   - 回前台回归：按 Home 退后台再点桌面图标回到 App，等待 9 秒显示仍为 v3.4.88，概览/详情正常，logcat 无 FATAL。注：本机服务进程受应用侧监管（run-as kill 返回 Permission denied），未能用杀进程方式独立复现「约 6 秒拉起」，拉起路径复用原有 svcWatchScan 逻辑。
4. **二号机（KBUSQGGE998HH6R4，Android 12，3.4.88 / 280）**：
   - 安装 `lastUpdateTime` 14:37:42，启动概览正常；三个服务均运行中，苹果CMS 显示「内存 363.5 MB · CPU 闲着 · 17 个进程」，Caddy「41.6 MB · CPU 1%」、qBittorrent「31.5 MB · CPU 闲着」（`phone2-overview.png`）。

## Gitee

- 新建 Release v3.4.88（id 1478123），上传 apk-manifest.json（附件 4232592）/ apk.part0（4232597）/ apk.part1（4232601）。
- 删除 v3.4.86（id 1477887）的 APK 附件（4231935 / 4231937 / 4231938），保持只留最近两版 APK：v3.4.87 与 v3.4.88。
- `dist/app-update.json` 现为 3.4.88 / 280（apkUrl 指向 v3.4.88 发布页）。