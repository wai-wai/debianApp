# 夜间回归与热修复真机证据 — 3.5.157/448（平板苹果CMS安装失败）

日期：2026-12-31 22:00–22:25（Asia/Shanghai）。基于 3.5.156/447 的正式发布；接收端保持 1.0.27/28。

## 1. 用户反馈：平板影视系统（苹果CMS 模板）安装失败

设备：HONOR HEY2-W09（192.168.0.142:5555，固定无线连接），App 3.5.156/447。

### 失败证据（`artifacts/3.5.157-real/pad-maccms-failure/`）
- `files/app.log`：21:46:36 `[maccms模板] 随包文件已放进 /opt/mycj.zip (2.7MB)`、`[maccms模板] 完整站点包 32.7MB`；随后安装脚本完成 PHP/nginx/MariaDB 准备与 step4，但最终 `__TPL_RC__=1`「安装器没跑完，安装页与启动日志：」打印的是 step4 的「数据库连接成功」。
- `files/rootfs/tmp/mac-step4.html`：`✓ 数据库连接成功`（使用 `application/database.php` 的 `mac/mac123`）。
- `files/rootfs/tmp/mac-step5.html`：`SQLSTATE[HY000] [1045] Access denied for user 'root'@'127.0.0.1' (using password: YES) in .../think/db/Connection.php:295`。
- `files/rootfs/tmp/mariadb-init.log`：`初始化数据库目录（第一次装）OK`；`/var/lib/mysql` 为本次全新初始化，root 走 `unix_socket`，TCP `root/root` 被拒绝。
- `maccms-extra-original.php`（`/opt/maccms10/application/extra/maccms.php`）：db 段仍残留上次安装/中断留下的 `'server' => '127.0.0.1', 'user' => 'root', 'pass' => 'root'`；`database.php`（step4 刚写）是 `mac/mac123`。
- 无 `install.lock`、数据库无表，故首页 8091 不监听；`agentos-tpl-maccms-after.log` 最终 `✘ 没装完`。
- 根因：**半途/旧站点目录残留的 `extra/maccms.php` db 段旧账号（root/root）与本次新初始化 MariaDB 的 mac/mac123 不一致；step4 只重写 `database.php`，step5 使用 `extra/maccms.php` 的 db 段，导致建表 step5 被 MariaDB 拒绝，重试也会每次同样失败。**

### 热修复（3.5.157/448）
1. `Templates.java` maccms 安装脚本：在 `[ ! -s install.lock ]` 分支开头，对已存在的 `extra/maccms.php` 的 `db` 段做 sed 规范化（server=127.0.0.1、port=3306、name=maccms10、user=mac、pass=mac123、tablepre=mac_），再启动安装器；step5 后立即检查 `install.lock`，缺失时打印 `mac-step5.html` 的 `<p class="error">` 并 `exit 1`，不再白跑后续步骤、不再误打印成功页。
2. `MainActivity.java` 服务详情自检：去掉 `selfCheckCmd()` 中 `fi; fi` 多余的一个 `fi`，消除 `sh: 1: Syntax error: "fi" unexpected`。
3. `MainActivity.java` 端口探活：由只用 `python3` socket 改为优先 `timeout 1 bash -c "echo >/dev/tcp/127.0.0.1/<port>"`，失败再退回 python3，解决平板/2020 基础 rootfs 无 python3 时服务实际运行却报「端口没通」。

### 修复后平板验证（正式 clean 包 3.5.157/448）
- 安装：`lastUpdateTime=2026-12-31 22:16:51`，`versionCode=448 / versionName=3.5.157`；`pm path` 后 `run-as com.agentos.vmprobe sha256sum base.apk` = `a81078a10c093caad78276b655d89c4ead703dc794853c6a4af0db69cbce65ad`，与完整 APK 一致。
- 苹果CMS安装（先在旧 3.5.156 上用同一修复思路手工对齐 `extra/maccms.php` 后点重试即成功，验证根因；随后升级 3.5.157 固化到代码）：
  - `install.lock` 存在；`agentos-tpl-maccms-after.log`：**82 张表**、采集插件 v10.7.6 且自建表 **5/5**、`__TPL_RC__=0`；app.log：`片库分页索引就绪`。
  - 服务商店队列：苹果CMS 影视站「已完成 · 服务已启动」；概览「我的服务」共 6 项全在跑。
  - `http://192.168.0.142:8091/` HTTP 200 len 43935；`/index.php/ajax/data?mid=1&limit=2` HTTP 200 `{"code":1,...,"list":[]}`（新库空）；`/index.php/vod/search.html?wd=test` HTTP 200；`/admin8.php` HTTP 200 len 10344。
- 服务详情「自检」：输出 `✓ 目录在`、`✓ 端口 8091 有人听（pid 8706，命令行里带着这个端口，就是这条服务）`，无 `fi` 语法错误；`artifacts/3.5.155-real/ui/PAD_157_maccms_selfcheck_final.png`。
- 守卫面板：`maccms 网站守卫 · 14 项体检`，`状态：待修复 · 通过 13 项 · 待修复 1 项 · 共 14 项体检`；唯一待修复项「守卫脚本：脚本齐全，但模板缓存残留 22 个文件（一键修复会清空）」；其余会员入口/路由 302/底部导航/PHP ajax 日期修复等均通过；`PAD_157_guard_panel.png`。
- 升级后 app.log：`===== 启动 3.5.157 (448) @ 2026-12-31 22:17:05 =====`，`site-guard[startup]: 网站会员入口已修复（1 项文件/缓存）...`；约 10 秒内服务自动拉起，8091 回到 HTTP 200。

## 2. 同轮其他已确认结果（3.5.156 基线上）
- 2020ba9a（V1921A）：3.5.156 从零安装 maccms 成功；守卫 14 项体检显示 13 过/1 待修复（模板缓存残留），点「一键修复」后 `changed=1 ok=true`（`SITE-GUARD-DB-OK / TABLE-OK / NGINX-OK / DONE`）；服务详情自检同样因多余 `fi` 报语法错误，已在 3.5.157 修复。LanPortal、连续后台自动连播、深色 UI 截图为待办。
- 平板 LanPortal：HTTP 8087 自启/杀进程恢复 PASS；HTTPS 8446 仍未启用且「开 HTTPS + SSL」toast 误报成功，列为待修问题（3.5.157 未包含，需后续版本处理）。
- 接收端 1.0.27：d803 86/86、字幕 16/16、API 20/20、轨道面板焦点 PASS；KBUS SOAP 核心 20/20 PASS。

## 3. 待办
- 其余在线机（KBUS、d803、平板已升、2020、V2055A）升级 3.5.157 后复测；2020/平板 守卫「一键修复」清模板缓存后应 14/14。
- 平板 LanPortal HTTPS 8446 误报/未启用；平板 maccms 安装队列重试失败原因已查明并修复（本次）。
- 接收端 86 项全量 E2E 在 1.0.27 上仅 d803 跑全；音频续播 startMs/队列编辑 UI/通知迷你条文案待补。
