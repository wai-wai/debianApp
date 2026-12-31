# 3.5.146（vc 437）发布说明

> 构建：clean 离线 debug APK；配套接收端 **1.0.17（vc 18）**，独立仓 `smalleryuan/debian-app-cast-receiver`。
> 主包 SHA-256：`0a1aa312ed4bff38e22d50f6d31fdc6d260b1eb3e1d4335c416f83bccd8831ee`，大小 `192,179,821` 字节；分卷 13 附件（`apk-manifest.json` + `apk.part0..11`）。
> 说明：本轮开始 `adb devices` 全部离线，仅做纯软件改动、主机 fixture/harness/单测与 clean 构建；真机项全部保留夜间清单，不虚报真机通过。

## 一、maccms 网站守卫面板与后端补强

1. **14 项体检固定清单**：站点档案、守卫脚本（含模板缓存）、**PHP ajax 日期修复**（3.5.146 新增，检查 `common.php` / `Ajax.php` 是否已兼容字符串日期）、CSS/JS 版本戳、bottom-nav 导航、会员入口清理、VIP 文案清理、分享锚点清理、会员路由 302、mac_group 用户组、分类授权、PHP-FPM 状态、nginx 状态、**索引表健康**（共 14 项）；原「模板缓存」并入「守卫脚本」项，保持卡片标题 `maccms 网站守卫 · 14 项体检`。
2. **站点管理/服务详情卡片增强**：`maccmsSiteGuardCard()` 增加「**重建搜索索引**」按钮（调用 `MaccmsSiteGuard.rebuildSearchIndex` 后台执行，仅重建 `mac_agentos_search_*`，保留片库/配置），「导出体检日志」按钮（`DiagBundle.saveDownloads` 导出 txt）；中文状态显示 `状态：… · 共 N 项体检`，显示 `最近操作耗时：X ms`，修复/重建结果 toast 带耗时；体检/修复/重建期间按钮禁用防重复点击。
3. **后端复用并补强 `MaccmsSiteGuard`**：
   - 新增 `rebuildSearchIndex(Context, trigger)`（同步执行 init + step 分步倒排索引重建，原子防重入，写中文日志并返回 `Result{ok,changed,elapsedMs,message,status}`）。
   - 新增 `tcpOpen(port)` / `inspectAuto(c)` / `statusJson(st)` / `resultJson(r)` / `actionJson(c, action)`（heal / reindex / export / status），供 LanPortal API 与守护宿主复用。
   - `heal()` 幂等保留：写 `maccms-fix-ajax-date.php` → 清理会员入口/VIP/分享锚点/缓存 → guest 执行 `maccms-site-guard.sh`（PHP ajax date 幂等修补 + CHECK/REPAIR/安全重建 `mac_agentos_search_*` + 后台重排索引）→ 输出 `r.elapsedMs`。
4. **LanPortal 入口/API**：新增 `GET /api/maccms/guard`（状态 JSON）、`GET /api/maccms/guard/export`（下载体检日志 txt）、`POST /api/maccms/guard/action`（`action=heal|reindex|export|status`，返回中文 `message`/`elapsedMs`/`status`）；LanPortal 首页新增「maccms 网站守卫」卡片，显示 14 项摘要/中文状态并提供「一键修复」「重建搜索索引」「导出体检日志」按钮。
5. **本地 fixture**：`artifacts/3.5.146-integration/table-fixture/run-fixture.sh` **17/17 PASS**（`fixture.log`）：除原 all-ok/crashed/missing/repair/rebuild 场景外，新增 **crashed 表 → REPAIR + ajax date 幂等修补 → 假 curl `/index.php/ajax/data?mid=1&limit=2` 返回 `code:1,total:118763`**，并验证第二次 heal 输出 `AJAX-DATE-FIX:OK`、索引 ajax 仍 200（幂等可重复点）。

## 二、LanPortal 8086 重启/回收恢复闭环

- **根因排查（对照 3.5.145 平板/V2055A 8086 未起）**：
  1. 旧 `MainActivity.onDestroy()` 无条件 `LanPortal.stop()`，界面被销毁/进程回收时监听被收掉；
  2. `BootReceiver` 在 `AutoStart.autoCount(c) <= 0` 时直接 return，没有标自启 guest 服务的设备开机不会恢复 LanPortal；
  3. `lan_portal.enabled` 缺省为 `true`（默认强制开启），失败时切换逻辑会把启用标记改回 false，重开 App 无法按用户意愿恢复；
  4. 只有 App 前台 onCreate 调 `lanPortalBoot()`，没有独立前台保活服务。
- **3.5.146 修复**：
  - 新增纯 JVM `LanPortalPolicy`：`defaultEnabled()=false`（**不强制默认开启**）、`shouldRun(enabled, lowBatteryActive, preferPort)`、`statusText` / `keepAliveText` / `portLine` 统一中文状态。
  - `MainActivity.lanPortalEnabled()` 改为 `getBoolean("enabled", LanPortalPolicy.defaultEnabled())`；`lanPortalBoot()` 在用户启用且非低电时启动/复用监听并拉起守护服务。
  - **onDestroy 不再停已启用监听**：启用时 `LanPortalKeepAliveService.start(this)`；关闭时才 stop 守护与 LanPortal。
  - 新增 `LanPortalKeepAliveService`（Manifest 声明，前台服务 `START_STICKY`，`IMPORTANCE_DEFAULT` 静音频道；`BootstrapHost` 实现 LanPortal Host 全部回调，含文件共享/日志/投屏/历史/maccms 守卫；优先复用已运行监听，所以打开 App 后 `LanPortal.start` 无感换回 MainActivity 全功能 Host）。开机恢复用轻量 Host 拉 8086/8446，App 回收后由系统按 START_STICKY 重建。
  - `BootReceiver`：在 `AutoStart.autoCount` 判断之前按 `LanPortalPolicy.shouldRun` 恢复守护；低电保护中不拉起；`MY_PACKAGE_REPLACED`/解锁/开机均触发。
  - 低电恢复两条路径调用 `lanPortalBoot()`，低电期间不拉起，恢复后按持久化开关自动恢复。
  - 手动开启失败不再偷偷重置 enabled=false（保留开启状态，重开 App/重启自动重试）；关闭时持久化 false 并停止守护/监听。
  - 中文运行状态与端口：App 概览/弹层显示 `运行中 · HTTP :8086 · HTTPS :8446 · 端口监听正常` 或 `未开启（默认关闭 · 点这里开启）` / `已启用但未监听（…）· 点这里重试`，并附局域网 HTTP/HTTPS 地址；LanPortal 首页 hero 显示 `运行状态：运行中 · HTTP 端口 8086 · HTTPS 端口 8446`。
- **主机 harness**：`artifacts/3.5.146-integration/hostmatch/Fix35146Harness.java` **29/29 PASS**（`hostmatch.log`），覆盖 `LanPortalPolicy` 纯 JVM 单测 + `MainActivity`/`BootReceiver`/`LanPortalKeepAliveService`/`LanPortal`/`MaccmsSiteGuard`/Manifest 接线断言；旧 `Fix35144Harness` 在新编译 classes 上重跑 **39/39 PASS**。

## 三、接收端 1.0.17（vc 18）

- **开机自启开关**：自检卡新增「开机自启」（默认开启、可关闭并持久化）；`BootReceiver` 按开关在 `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` / 厂商 quick-boot 时启动前台接收服务（Android 8+ `startForegroundService`），异常捕获写诊断日志不崩溃；复用既有 `RECEIVE_BOOT_COMPLETED`，未新增危险权限。
- **复制 / 分享诊断**：自检对话框新增「复制诊断」（ClipboardManager）与「分享」（FileProvider 生成 `content://` 走 `ACTION_SEND`，失败回退纯文本）；诊断 header 在权限/电池/通知/错误历史之外追加开机自启、当前重试、待处理 Seek 与最近 8 条重试历史。
- **断网重试 / 待处理 Seek 可观测**：`CastBus` 暴露 `重试 n/3` 与 `待处理 Seek: mm:ss`，首页状态区/自检对话框/播放页缓冲浮层可见，首页与自检卡提供手动「重试」按钮（重准备当前源、重置计数）；DLNA 动作名/返回格式/E2E 协议未变。
- **字幕编码单测**：新增 Big5（hint/cp950）与 UTF-16 LE/BE（含 BOM、无 BOM hint/自动探测）7 例，`SubtitleTextCodec` 增加 UTF-16 候选链并过滤误解码 NUL；保留 1.0.16 引导卡/FSI/日志轮转/自检/诊断导出。
- **主机验证**：`:domain:test --offline` **90 tests / 0 failures**（`SubtitleTextCodecTest` 18 例），日志 `artifacts/castreceiver-1.0.17/domain-test.log`；`:app:assembleDebug --offline` BUILD SUCCESSFUL，日志 `app-assemble-debug.log`；aapt 复核 `com.agentos.castreceiver` versionCode 18 / versionName 1.0.17，权限无新增危险权限。
- **本次无真机在线**：开机自启实际拉起、FileProvider 分享、手动重试/待处理 Seek UI、E2E 86 项/字幕 16 项真机复测均列入 `tools/night-regression-3.5.146.md`。

## 四、主机验证与产物

- 主 App clean 离线构建：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35146.gradle --console=plain --no-daemon`，日志 `artifacts/3.5.146-main/clean-build.log`（BUILD SUCCESSFUL，exit 0）。
  - APK：`artifacts/3.5.146-main/AgentOS-3.5.146-debug.apk`，**192,179,821 B**，SHA-256 `0a1aa312ed4bff38e22d50f6d31fdc6d260b1eb3e1d4335c416f83bccd8831ee`，MD5 `2693B368ABDEA11B2FC733579271B3B5`，aapt 复核 `com.agentos.vmprobe` versionCode **437** / versionName **3.5.146**，`assets/tpl/maccms-fix-ajax-date.php` 存在。
  - 分卷：`artifacts/apk-parts-3.5.146/`（manifest + `apk.part0..11`，12 卷/16MiB），重组 `192,179,821 B` 与整包 SHA 一致，见 `split.log`。
- 接收端 1.0.17：`:domain:test --offline` 与 `:app:assembleDebug --offline` 全绿；APK `artifacts/castreceiver-1.0.17/AgentOS-CastReceiver-1.0.17.apk`，**7,175,339 B**，SHA-256 `6e946dc709f91766e24d0769b256a6853284d2c090daac6d39c6f1e7eda33d95`，MD5 `43FEC7F3734D13651C94169165C1A167`，aapt 复核 `com.agentos.castreceiver` 18 / 1.0.17。
- 发布校验：主仓 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.146`（13 附件匿名逐卷下载校验）；接收端 `https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.17`（APK + SHA256SUMS 匿名校验）；旧 `v3.5.145` 13 附件清理为 0。

## 五、未完成真机项（保留夜间清单，不谎报）

全部设备 08:44 时 `adb devices` 为空，以下未执行：2020ba9a 待装 3.5.145/3.5.146 自动 heal/体检页/3.5.141 后台下一集；平板最终包重装、队列 4 模板完成与商店不闪烁、授权后后台显示；d803 面板焦点/网络重试/Big5；主 App 3.5.139/140/142 WebView UI 与四机跨机矩阵；接收端 1.0.17 开机自启/复制分享诊断/重试 UI 真机；LanPortal 8086/8446 重启/回收恢复真机。详见 `tools/night-regression-3.5.146.md`。

