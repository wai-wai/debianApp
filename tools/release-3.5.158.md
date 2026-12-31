# v3.5.158（versionCode 449）主 App 热修复：LanPortal HTTPS 8446 真实探测与误报修复

基于 3.5.157/448，修复平板 LanPortal HTTPS 8446 未真正启用、toast/卡片误报成功（P1），并顺手修复真机复测发现的 maccms 服务自检误报（nginx 命令行不带端口导致 pid 文件过期）。

## 主 App 3.5.158 / 449

### 1. P1：LanPortal HTTPS 8446 未启用 + toast 误报「已开启」
- **根因**：旧 `runPortalOnAndWait()` 轮询 `securityHttpsNeeded()`，而它首行 `if (!caddyInstalled()) return false`——平板未装 Caddy 时会在 `https-toggle.sh` 还没生成证书、8443 还没重听前就提前返回成功，toast 误报「HTTPS 与 SSL 已开启」。证书后来就绪后也没有自动重挂 LanPortal 的 8446 HTTPS。
- **修复**：
  - 新增纯 JVM `PortalHttpsPolicy`：`ready()` 要求「证书就绪 + 入口配置写入 + 该入口实际 HTTPS 探测通过」，`failReason()` 给出中文原因（证书未生成 / 配置未写入 / 8443 未监听（nginx 可能没重载或端口被占用）等）。
  - `MainActivity` 新增 `httpsProbe(port)` 真实 TLS+HTTP 探测（401 也算通）；`runPortalOnAndWait()` 改为轮询 `httpsRunning()`，通过后再等 300ms 复测，超时返回失败；`runHttpsToggle()` toast/日志仅在真实探测通过后报成功，失败带中文原因，成功后若 LanPortal 已启用则 `lanPortalStart()` 重挂 8446。
  - **主线程不碰网络**：3.5.158 首版在 UI 线程直接探测会被 Android `NetworkOnMainThreadException` 吞成 false；最终版改为后台 `https-warm` 线程探测 8443/8446/8448 写入缓存，UI 只读缓存并在探测完成后重画（概览卡 / 我的卡 / HTTPS 弹窗 / LanPortal 弹窗）；`runHttpsToggle` 完成后再探测一次再重画/弹 toast。
  - HTTPS 面板：实际可用显示「HTTPS 与 SSL 已开启（已探测 HTTPS 入口可用）· 门户 8443 / 影视站 8444」，未开但已有配置显示「重试开启 HTTPS + SSL ›」；LanPortal 弹窗状态/证书行/toast 全部依 `httpsProbe` 结果，失败显示「HTTPS 未启动：…」。
- 25 项主机 harness（`artifacts/3.5.158-integration/hostmatch/HttpsPortalHarness.java`）全部 PASS（PortalHttpsPolicy 真值表 + MainActivity HTTPS 接线断言）。

### 2. 真机复测发现：服务详情「自检」/内存 CPU 误报 pid 不匹配
- **现象**：平板升级后重启 App，maccms 的 nginx 实际在跑（8091/8443/8444 都 200），但 `/tmp/agentos-svc-8091.pid` 写的是 setsid 包装进程号，已退出；nginx 命令行不带 8091，旧 `syncSvcPid`/自检/`Templates.startCmd` 兜底都只按「命令行带端口」找，导致自检误报「端口 8091 有人听，但不是登记的进程」、内存 CPU 显示「进程已经不在」。
- **修复**：
  - `syncSvcPid()` 支持按服务 `cwd` 落在 `/rootfs<服务目录>` 找回实际进程，写回 pid 文件；
  - 服务详情「自检」在 pid 文件为空/进程不在/对不上时扫描 `/proc`：先按命令行带端口、再按 `cwd` 落在服务目录找实际 pid，写回 pid 文件并输出 ✓；仍保留无 python3 时 bash `/dev/tcp` 兜底、已去掉多余 `fi`；
  - `Templates.startCmd()` 的 pid 兜底同样加入 `cwd` 匹配（新装/新生成命令的 nginx 类服务也能记准 pid）。

## clean 构建与产物
- 主 App：`gradlew.bat --no-daemon -I artifacts/_build35158.gradle clean assembleDebug`（独立 `build-35158` 目录）**BUILD SUCCESSFUL**。
  - `artifacts/3.5.158-main/AgentOS-3.5.158-debug.apk`，**192,304,594 B**，SHA-256 `f7c7126fa85cecd93dadc3d0f6d42cb8d300a7a44da77edb9535869ebc1cad54`，MD5 `7469881f83faaa9c47a1d08d24a6d621`；aapt：`com.agentos.vmprobe` versionCode **449** / versionName **3.5.158**。
  - 分卷 `artifacts/apk-parts-3.5.158/`：manifest + `apk.part0..11`（12 卷 / 16MiB），重组大小与 SHA-256 一致。
- 接收端保持 1.0.27/28，本轮无接收端改动。

## 平板真机验证（HONOR HEY2-W09，192.168.0.142:5555）
- 正式包 3.5.158/449 安装成功（lastUpdateTime `2026-12-31 22:56:09`，确认页按「继续 → 勾选风险复选框 → 继续安装 → 输入安装密码 250601」完成）；安装包与 `base.apk` SHA-256 核对一致；重启后 app.log 记录 `===== 启动 3.5.158 (449) @ ... =====`。
- **HTTPS 状态实测**：`我的` 页卡显示「已开启（已探测）· 影视站 8444 · 证书有效」；HTTPS 弹窗显示「HTTPS 与 SSL 已开启（已探测 HTTPS 入口可用）· 门户 8443 / 影视站 8444」及证书有效期/指纹；首页「电脑访问」卡显示「运行中 · HTTP :8087 · HTTPS :8446 · 端口监听正常」。
- **端口与认证**：HTTP 8087 → 401、HTTPS 8446 → 401（Basic auth `agentos:64G8QarM6F8p` 下 8087=200、8446=200）；HTTPS 8443=200、8444=200、HTTP 8090=200、8091=200。用 8443 下载的 CA 证书做 `openssl s_client -CAfile ca.crt -verify_return_error`：8443 与 8446 均 `Verification: OK`（CN=agentos-site，由 `agentos-ca.crt` 签发）。
- **关闭→重开 HTTPS 真机演练**：在 HTTPS 弹窗点「关掉 HTTPS 与 SSL ›」确认后，8443/8444/8090 停听（8091 仍 200、LanPortal 8087/8446 仍 401）；面板变为「HTTPS 与 SSL 未开启…」并出现「开 HTTPS + SSL（自签证书）›」。再点开启，约 8 秒内回显「已开启（已探测 HTTPS 入口可用）」；重签后 8443=200、8444=200、8091=200、8090=200、LanPortal 8087=401、8446=401；app.log 记录 `HTTPS 手动开关：已开启成功（已实际探测 HTTPS 入口）`。再次 `force-stop` 后重新启动，8087=401、8446=401、8443=200、8091=200 全部自动恢复。
- **服务自检修复**：苹果CMS 详情显示 `端口 8091 · 运行中`、`内存 124.1 MB · CPU 2% · 10 个进程 · pid 18416`；自检输出 `✓ 目录在`、`✓ 端口 8091 有人听（pid 18416…就是这条服务）`、`· 有 pid 文件：18416（进程还在，命令行对得上）`，无 `sh: Syntax error "fi"`、无端口误报。
- **守卫 14 项**：升级启动时守卫自动修复（`22:56:35 [startup] changed=1 ok=true :: … SITE-GUARD-DB-OK | SITE-GUARD-TABLE-OK | SITE-GUARD-NGINX-OK | SITE-GUARD-DONE`）；点「重新体检」23:01:08 通过；点「一键修复」23:01:24 再次 `[manual] changed=1 ok=true` 全链路通过；列表 ✓ 守卫脚本（模板缓存已清空）/✓ PHP ajax 日期修复/✓ CSS/JS 版本戳/✓ bottom-nav/✓ 会员入口/✓ VIP 文案/✓ 分享锚点/✓ 会员路由 302/✓ 用户组/✓ 分类授权/✓ PHP-FPM/✓ nginx/✓ 索引表均通过。
- **截图**：`artifacts/3.5.155-real/ui/PAD_158_me_https_probe_ok.png`、`PAD_158_https_dialog_probe_ok.png`、`PAD_158_home_ok_cards2.png`、`PAD_158_lanportal_dialog_https_ok.png`、`PAD_158_https_after_off.png`、`PAD_158_https_after_on.png`、`PAD_158_maccms_selfcheck_fixed.png`、`PAD_158_guard_repair_done.png`。

## 其他在线机升级与补测（2026-12-31 23:11–23:20）
- **2020ba9a（vivo V1921A）**：3.5.158 / 449 安装成功（lastUpdateTime `2026-12-31 23:11:15`）。苹果CMS 详情显示 `内存 193.2 MB · CPU 5% · 14 个进程 · pid 5964`；自检输出 `✓ 目录在`、`✓ 端口 8091 有人听（pid 5964…）`、`日志最后 15 行（0 字节）`，无 `sh: Syntax error "fi"`、无端口误报；守卫面板点「一键修复」成功（toast「网站会员入口已是最新；用户组/分类授权已恢复，路由已重载，缓存已清（耗时 4034 ms）」，日志 `23:14:59 [manual] changed=0 ok=true … SITE-GUARD-DB-OK | SITE-GUARD-TABLE-OK | SITE-GUARD-NGINX-OK | SITE-GUARD-DONE`），点「导出体检日志」成功提示「已导出到 下载/agentos-site-guard-20261231-231554.txt」。maccms 首页 200、`/index.php/ajax/data?mid=1&limit=2` 200（`total:51`，历史 500 已自愈）、搜索页 200、`/admin8.php` 302；同页 HTTPS 卡显示「HTTPS 与 SSL 已开启（已探测 HTTPS 入口可用）· 门户 8443 / 影视站 8444」。截图：`V2020_158_maccms_selfcheck_fixed.png`、`V2020_158_guard_found.png`、`V2020_158_guard_repaired.png`、`V2020_158_guard_14_after.png`、`V2020_158_guard_export_log.png`。
- **KBUSQGGE998HH6R4（vivo V1986A）**：3.5.158 / 449 安装成功（lastUpdateTime `2026-12-31 23:17:28`）。
- **d803a8e7（vivo X21A）**：3.5.158 / 449 安装成功（lastUpdateTime `2026-12-31 23:19:17`）。
- **192.168.0.141:5555（V2055A）**：仍处于 `com.pdfreader.lite` PDF 阅读器前台，不打断，未升级。

## 追加验证（2026-12-31 23:20–23:35）
- **KBUSQGGE998HH6R4 接收端 1.0.27/28**：全量 86 项 E2E `86 PASS / 0 FAIL / 0 WARN`；字幕 `16/16 matched`；API 20 项 `pass=20 fail=0`（远程音量 35、静音/音量 0、Seek 2s、Pause/Play、AutoNext ep2、Previous/Next、SetNextAVTransportURI ep3、NextURI 清理、Stop、队列预载）。日志目录 `artifacts/3.5.158-real/receiver-kbus/`。
- **主机 harness 复跑**：`BackgroundNextChainHarness` 116/0 PASS、`BackgroundNextHarness` PASS、`AudioResumeHarness` 75/0 PASS；`CastQueueHarness` 94/1（唯一失败为旧版本号断言 3.5.156/446，功能项全过）。
- **2020ba9a 深浅主题 UI**：深色/浅色切换正常（`ui_theme` → `recreate()`）；截图 `V2020_158_dark_home/me/store/more_sheet/service_detail/settings/cast_panel.png` 与 `V2020_158_light_home/me_light/store/more_sheet/service_detail.png`（均位于 `artifacts/3.5.155-real/ui/`）；服务详情深色显示 `端口 8091 · 运行中`。
- **低电保护**：d803a8e7 电量 21% 充电中，保持息屏暂停一切操作直至 ≥50%。

## 已知说明
- 平板 LanPortal HTTP 实际端口为 8087（偏好设置 port=8087），HTTPS 固定 8446；本版按实际端口验证与展示。
- 历史日志（升级前旧命令重复拉起 nginx 留下的 `bind() Address already in use`）仍在 `/tmp/agentos-svc-8091.log` 中，自检日志尾巴会显示该历史片段；服务实际运行与本次检测已正常。

