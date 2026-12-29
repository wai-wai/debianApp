# 3.5.131 发版说明 — maccms 网站守卫体检报告卡片

- 日期：2026-12-29
- 版本：`versionCode 422 / versionName 3.5.131`
- 平台：Android 8+ / arm64（主线）
- 真机状态：**本轮真机测试留晚上，未触碰在线 X500**；软件闭环基于 AVD 3.5.131（Android 15 x86_64）模拟 rootfs 完成体检/修复/重检/重启持久化验证（`guard_check_131.py` 40/40）；未改接收端。

## 本版重点
- **网站守卫体检模型（10 项）**：`MaccmsSiteGuard.Status` 扩展 `Check`（`ok/skip/name/detail`）与 `checks/okCount/failCount/skipCount/lastCheckTime/lastChanges/lastLog`，新增 `inspect`（文件级）与 `inspectDeep`（运行态）；体检项：站点档案（`/opt/maccms10`、`install.lock`、`database.php`）、守卫脚本（JS/CSS/SQL/SH 标记）、CSS/JS 版本戳（include/foot_nav）、bottom-nav 导航（是否残留会员 tab）、会员入口清理（share/recharge/gate/bell/head）、会员路由 302（nginx `agentos-no-member` + `return 302`）、模板缓存（`runtime/temp`+`runtime/cache` 计数）、`mac_group` 用户组、分类授权、PHP-FPM 与 nginx 运行态；状态汇总「未安装 / 待修复 / 部分待验 / 已通过」。
- **运行态深检脚本**：新增 `app/src/main/assets/tpl/maccms-site-guard-check.sh`（`AGENTOS-SITE-GUARD-CHECK 2026122901`）；deep 时写入 rootfs `/tmp/agentos-site-guard-check.sh`，在 nginx 或 3306 可用时 chroot 执行：查找 `mysql/mariadb` 查询 `mac_group`/`mac_type` 输出 `SITE-GUARD-CHECK-DB <guard组> <分类总数> <授权数> <len_type> <len_popedom>`，用 `curl` 实测 `http://127.0.0.1:8091/index.php/user/index` 输出 `SITE-GUARD-CHECK-ROUTE <code>`，末尾 `SITE-GUARD-CHECK-DONE`；Java 解析结果填充用户组/分类授权/302 实测项；deep 完成后写 `last_check_time`，`heal` 写 `last_changes`，卡片读取日志尾部 3 行。
- **bottom-nav 修复兼容增强**：`patchBottomNavFile` 由固定匹配 `}),i}` 改为括号配对/字符串感知的 `removeBottomNavUserCalls()`，可移除 `i.push({role:"user",...})` 的独立语句（分号）、数组/逗号表达式与压缩 `}),i}` 等形式；修复 3.5.131 AVD 模拟 rootfs 中 `var i=[];i.push({role:"user",name:"会员"});i.push({role:"home"});` 无法清除会员 tab 的问题（修复项数 13→14）。
- **8091 服务详情「网站守卫体检报告」卡片**：标题 + 状态行（失败红/待验黄/通过绿，展示通过/待修复/未运行未验计数）+ 10 项逐行 `✓/✗/○ 名称：详情` + 最近检查/最近修复时间 + 修复项数 + 最近修复记录 + 最近日志 + 按钮「重新体检 ›」「一键修复网站 ›」。所有检测/修复在后台线程执行，`ui.post` 回写前检查 `isFinishing/isDestroyed/页面存活/seq` 防串写；busy 防重入并禁用按钮；一键修复后自动重新体检并 toast 中文结果。
- **未改接收端**：本版仅主 App 代码与 asset。

## 实现位置
- `app/src/main/java/com/agentos/vmprobe/MaccmsSiteGuard.java`：`Status.Check`/计数/时间/日志；`inspectInternal/inspect/inspectDeep`、`addCheck/finishStatus`、`readTailText/countFiles`、`removeBottomNavUserCalls/patchBottomNavFile`、`heal` 记录 `last_changes`。
- `app/src/main/assets/tpl/maccms-site-guard-check.sh`：运行态深检脚本。
- `app/src/main/java/com/agentos/vmprobe/MainActivity.java`：`maccmsGuardTime`、`bindMaccmsGuardReport`、`maccmsSiteGuardCard`。
- `app/build.gradle.kts`：`versionCode = 422 / versionName = "3.5.131"`；构建配置 `artifacts/_build35131.gradle` 指向 `build-35131`。

## 验证（AVD emulator-5554，Android 15 x86_64，3.5.131 vc422，模拟 rootfs）
- `artifacts/3.5.131-test/seed_bad_131.sh` 构造完整待修复站点（`install.lock`/`database.php` 就绪；旧占位守卫 JS/CSS；include/foot_nav 无版本戳；`bottom-nav.js` 含 `role:"user"`；share/recharge/gate/bell/head 会员入口；runtime/temp+cache 各 1 文件；nginx 规则无 302；缺 SQL/SH）。
- **修复前**：状态「待修复 · 通过 1 项 · 待修复 6 项 · 未运行/未验 4 项」；站点档案 ✓；守卫脚本/版本戳/bottom-nav/会员入口清理/会员路由 302/模板缓存均 ✗ 并列出具体缺失/残留；`mac_group`/分类授权/PHP-FPM/nginx 为 ○（3306/9000/8091 未监听）。
- **一键修复后**：状态「部分待验 · 通过 7 项 · 未运行/未验 4 项」；守卫脚本/版本戳/bottom-nav/会员入口清理/会员路由/模板缓存全部 ✓；文件断言通过（JS/CSS/SQL/SH 标记、版本戳 `v2026122802`、`bottom-nav.js` 保留 `role:"home"` 且无 user、share/head/bell/recharge/gate 已清、nginx `agentos-no-member` + `return 302 /`、runtime 两目录清空）；`最近修复` 时间 + `修复项数 14` + 中文修复记录 + `最近日志` `[manual] changed=14 ok=true` 可见。
- **重新体检**：点击「重新体检 ›」后报告刷新且 `last_check_time` 更新为晚于修复前的新时间（prefs `<long name="last_check_time" value="..."/>`，主机/模拟器时钟存在 <1s 偏差）；**重启持久化**：`am force-stop` 重新启动后最近检查/修复/修复项数 14/日志仍保留；`dumpsys activity lastanr` 为 `no ANR has occurred since boot`。
- **APK/脚本**：APK 内含 `assets/tpl/maccms-site-guard-check.sh`；本地 `sh -n` 通过。测试 `guard_check_131.py` **40/40 PASS**。
- 截图：`artifacts/3.5.131-test/131-guard-before-fix.png`、`131-guard-healing.png`、`131-guard-after-fix.png`、`131-guard-rechecked.png`、`131-guard-persisted.png`。
- 真机运行态（真实 nginx/PHP-FPM/mariadb、`mac_group`/分类授权、302 实测、一键修复后站点仍可访问）留晚上按 `tools/night-regression-3.5.131.md` 补测；未用 AVD 冒充真机。

## 构建
- clean 离线构建：`artifacts/3.5.131-test/clean-build.log`（`BUILD SUCCESSFUL in 52s`，`assembleDebug --offline`）；APK `build-35131/app/outputs/apk/debug/app-debug.apk`，`192,111,548 B`，SHA-256 `39f902a82e70d2051529931dd3c5ddd95096a3a9360f72ff108349bb69a59e0c`；AVD `dumpsys package` 核对 `versionCode=422 versionName=3.5.131`，已 `adb install -r` 并测试。
- 分卷：`artifacts/apk-parts-3.5.131/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷 + 尾部），本地重组校验 `recombine 192111548 True`。

| 分卷 | 大小(B) | SHA-256 |
| --- | ---: | --- |
| apk.part0 | 16,777,216 | `99bf781a0da3dd1c54e98d64bc351fdfc76da9ec368fa37eb8390aac300c620f` |
| apk.part1 | 16,777,216 | `b01f4b4195d3b85e3eb94d73ef0f30b484a0874bc54a3d80366fa7b09a95538b` |
| apk.part2 | 16,777,216 | `bf170e6962892b5bcaf1c5594121e040f853493214adec78ef2838be09ec5b2c` |
| apk.part3 | 16,777,216 | `f504773144f83351c72139900b59e9d734f834d3df3f46b49700dc14a777e81f` |
| apk.part4 | 16,777,216 | `5402faededbf3f22bdeb7a778d394d2ceeda43af9e74c096653ab27bb766f82a` |
| apk.part5 | 16,777,216 | `94810abca52d877f398c64f5e532b764e94365db2498eab2931f29d27ffb1249` |
| apk.part6 | 16,777,216 | `4ae578c80dede80c942aefd13bf3f705be920bb21d6e51cf31033d113ca8b02b` |
| apk.part7 | 16,777,216 | `4e2ead935ac735ec535b207bd97c4a3491d38b6b6e12858c6de7b64ed54ee528` |
| apk.part8 | 16,777,216 | `2951043c5a4c5dbaefa8dab91081114ffb931d967718f3e3196e24f0ac7f76c0` |
| apk.part9 | 16,777,216 | `d8a82ef00e2182fead3ffd29661a34c709138eb53e01f01f29e92ed695f841ad` |
| apk.part10 | 16,777,216 | `cb5bd6f765537ae2af34c7f33420ea2e87efb2f62a4c4885da57f6503e59fb54` |
| apk.part11 | 7,562,172 | `9a63da7bb92097de4b390ce6d2fbc55a425b5c8127276d746852ccecdf5b3f6a` |

## 发版
- Gitee Release `v3.5.131`（id `1538382`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.131
- 附件 13 个（`apk-manifest.json` + `apk.part0`~`apk.part11`，附件 id `4432088/4432090/4432091/4432092/4432094/4432095/4432096/4432098/4432102/4432105/4432108/4432111/4432112`）；匿名逐卷下载与整包重组校验 `total 192111548 full_sha_ok True all_ok True`（日志 `artifacts/3.5.131-test/release-verify.log`）。
- 旧版清理：已清理 `v3.5.130` 的 13 个旧 APK 分卷附件（日志 `artifacts/_del_35130_attachments.log`，编辑页附件数 13 → 0，Release 说明/tag/本地备份保留）；受 Gitee 1GB 附件配额限制，先清理旧附件再上传并校验通过。

## 真机待补（晚上统一执行）
- 见 `tools/night-regression-3.5.131.md`：真实 maccms 站点运行态体检/一键修复/重新体检/重启持久化、`mac_group`/分类授权/302 实测、站点首页与后台可访问性；同时累积 3.5.130（性能/ANR）、3.5.129、3.5.128、接收端 1.0.5 夜间清单。
