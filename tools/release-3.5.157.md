# v3.5.157（versionCode 448）主 App 热修复：平板苹果CMS安装失败 + 服务自检脚本与端口探活

基于 3.5.156/447，针对平板上「苹果CMS 影视站」重试安装失败与服务详情「自检」报 `sh: Syntax error: "fi" unexpected` 两个真机问题做修复。

## 主 App 3.5.157 / 448

### 1. 修复平板苹果CMS 重装/失败重试一直失败（Access denied for user 'root'）
- **根因证据**：平板 `/opt/maccms10/application/extra/maccms.php` 的 db 段仍保留旧配置 `'user' => 'root'`、`'pass' => 'root'`；本次安装脚本重新初始化了空 `/var/lib/mysql`（root 走 unix_socket/无密码），step4 只重写了 `application/database.php` 为 `mac/mac123`，所以 step4 返回「数据库连接成功」，但 step5 走 `extra/maccms.php` 的 db 段连库，返回 `SQLSTATE[HY000] [1045] Access denied for user 'root'@'127.0.0.1' (using password: YES)`，建表失败、没有 `install.lock`，后续自检走到 `__TPL_RC__=1`，任务最终失败。
- **修复**：在没有 `install.lock`（尚未装成）时，先对 `extra/maccms.php` 的 `db` 段做一次规范化：`server=127.0.0.1`、`port=3306`、`name=maccms10`、`user=mac`、`pass=mac123`、`tablepre=mac_`，再启动安装器。
- **失败可见性**：step5 后立即检查 `install.lock`，缺失则打印 `/tmp/mac-step5.html` 的 `<p class="error">` 错误并 `exit 1`，不再白跑后续步骤、也不再只打印 step4 的成功页。

### 2. 修复服务详情「自检」语法错误
- `selfCheckCmd()` 生成的 shell 在 `if python3 ... elif ... else ...; fi` 后面多写了一个 `fi`，dash 报 `sh: 1: Syntax error: "fi" unexpected`；已去掉多余的 `fi`。

### 3. 修复无 python3 环境端口误报「没通」
- 端口探活改为优先 `timeout 1 bash -c "echo >/dev/tcp/127.0.0.1/<port>"`，失败再退回 `python3` socket 探测；基础 rootfs 未装 python3 时，运行中的服务不再被误判为端口没通。

## clean 构建与产物
- 主 App：`gradlew.bat --no-daemon -I artifacts/_build35157.gradle clean assembleDebug`（独立 `build-35157` 目录）**BUILD SUCCESSFUL**。
  - `artifacts/3.5.157-main/AgentOS-3.5.157-debug.apk`，**192,304,590 B**，SHA-256 `a81078a10c093caad78276b655d89c4ead703dc794853c6a4af0db69cbce65ad`，MD5 `3259f7a72149d19d7f4edd1fef813dd3`；aapt：`com.agentos.vmprobe` versionCode **448** / versionName **3.5.157**。
  - 分卷 `artifacts/apk-parts-3.5.157/`：manifest + `apk.part0..11`（12 卷 / 16MiB），重组大小与 SHA-256 一致。
- 接收端仍为 1.0.27/28，本轮无接收端改动。

## 平板真机验证（HONOR HEY2-W09，192.168.0.142:5555）
- 正式包 3.5.157/448 安装成功（lastUpdateTime `2026-12-31 22:16:51`，确认页按「继续 → 勾选风险复选框 → 继续安装 → 输入安装密码 250601」完成）。
- 失败原始日志/证据留存：`artifacts/3.5.157-real/pad-maccms-failure/`（`mac-step4.html` 数据库连接成功、`mac-step5.html` root Access denied、`mariadb-init.log`、`maccms-extra-original.php` 等）。
- 修复后苹果CMS安装结果：`install.lock` 生成、**82 张表**、采集插件 v10.7.6 且自建表 **5/5**、`__TPL_RC__=0`；首页 `http://192.168.0.142:8091/` HTTP 200、`/index.php/ajax/data?mid=1&limit=2` HTTP 200、搜索页 HTTP 200、后台 `/admin8.php` HTTP 200；服务商店队列显示「苹果CMS 影视站 已完成 · 服务已启动」；概览「我的服务」显示运行中。
- 服务详情「自检」修复后输出：`✓ 目录在`、`✓ 端口 8091 有人听（pid 8706，命令行里带着这个端口，就是这条服务）`，无语法错误。
- 守卫面板：`maccms 网站守卫 · 14 项体检` 显示 `状态：待修复 · 通过 13 项 · 待修复 1 项 · 共 14 项体检`（仅「守卫脚本：模板缓存残留」一项待一键修复清空）。
- 截图：`artifacts/3.5.155-real/ui/PAD_157_maccms_fail_state.png`、`PAD_157_maccms_done_store.png`、`PAD_157_maccms_detail_top.png`、`PAD_157_maccms_selfcheck_final.png`、`PAD_157_guard_panel.png`、`PAD_157_home_after_upgrade.png`。
