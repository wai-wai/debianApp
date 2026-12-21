# 3.4.90 发版说明

- 版本：versionCode 282 / versionName 3.4.90
- APK：app-debug.apk，154,524,926 B，sha256 022616cb33b0122e6aa4b40d75f859fe52126d40ae232253c57e9b7e6c53c7e4（双机已装 + 分卷上传的同一份）
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.90/apk.part0（83886080 B，sha256 65c024934d2caba8e78b1908f67e5bead793f9f04cc1eecd11dae8aed9dd89fd）、apk.part1（70638846 B，sha256 b85e899df7c8e3d80691dc4554460a633b5f3079a8e2b7b581de8181ff163b99）、apk-manifest.json
- 构建：`.\gradlew.bat -I artifacts\_build390.gradle assembleDebug --offline -q`（buildDirectory 输出到 `build-390`）。

## 变更（服务与任务选型调研 P82 / P83 / P85 / P86 / P87）

1. **P82 收端口失败文案说清楚**（`MainActivity.java`）：`promptFreePort`、`restartSvcCmd`、`killPortCmd`、`whoOnPortCmd` 统一说明「端口 X 还占着：这是 nginx 这类把端口写配置里的服务，App 认不出也收不掉，只能换个端口再装 / 去详情页点『改端口』」；不再让用户误以为重启或一键收端口能解决配置写死端口的服务。
2. **P83 换端口同步改模板配置**（`MainActivity.java`）：
   - 新增 `tplOfService(...)`：按配置文件路径、安装目录匹配模板，最后回退 `tplOfPort`；换了端口仍保留模板身份（`myServices`、详情页 `formTpl/cacheTpl`、`writeCaddyPortal` 统一改用它），避免换端口后丢模板入口。
   - 新增 `lastPortSyncNote`、`syncTemplateConfigPort`、`rootFileOf`、`replacePortInFile`：`rewriteServicePort` 先改服务登记，再按模板改配置文件中的端口，失败直接 toast 并中止（不改登记）；成功后刷新 Caddy 统一导航页。覆盖：OpenList `config.json` 的 `http_port`；Caddy `Caddyfile` 的 `:旧端口 {`（保留 TLS `:8448` 块）；Syncthing `config.xml` address；Gitea `app.ini` HTTP_PORT/ROOT_URL；maccms nginx `listen`；aria2 `serve.sh`；AdGuard `AdGuardHome.yaml` address；Memos `serve.sh --port`；frp `frpc.toml webServer.port`；mihomo `config.yaml mixed-port`；Navidrome `serve.sh ND_PORT=`；Gotify `serve.sh GOTIFY_SERVER_PORT=`；qBittorrent `qBittorrent.conf WebUI\Port=`；端口在启动命令里的由原逻辑替换。
   - `moveSvcToPort` 换端口前捕获旧签名 `oldSig`，换完先用 `svcKillCmd(was, oldSig)` 清掉旧服务再 `restartSvcCmd`，避免 Caddy/nginx 这类命令行不带端口的旧进程残留；`promptSvcCfg` 优先回填已有 `s[6]`。
   - 顺手修服务自检误报：`selfCheckCmd` 的「是不是这条服务」判定除命令行带端口外，还认 `/proc/<pid>/cwd` 落在该服务目录（`exec ./navidrome` 后命令行只有 `navidrome`，按旧逻辑会误报「pid 是别的程序」）。
   - 真机验证：二号机 Caddy 8088→8188 后 `Caddyfile` 为 `:8188 {` 且 TLS `:8448` 保留，新日志监听 8188/8448，HTTP 8188=200、旧 8088 不通；改回 8088 后配置与 HTTP 均恢复。一号机 Navidrome 4533→8093 后 `serve.sh` 的 `ND_PORT=8093` 同步，旧 4533 pid 消失；改回 4533 后 `ND_PORT=4533`，自检通过不再误报。
3. **P85 体检换源按钮**（`MainActivity.java`）：`aptMirrorMenu(String preferBase)` 改为单选列表 +「用这个源」，命中推荐源时自动勾选并标「· 推荐」；新增 `openSoftwareMirror(preferBase)` 切到软件页、回顶并弹出源选择。`renderDiag` 的 `isCheck` 纳入「测一下网 / 测网」；`checkFixes` 在「sources.list / 你现在的源连不上」行生成「换到国内源」按钮（`mirror` + 清华推荐源），并扫描全文补同款按钮。真机验证（二号机）：临时把 `sources.list` 改为不可达域名并备份，点「测一下网」输出「✗ 你现在的源连不上… / 结论：你的源连不上，但国内镜像能连」，任务页出现「换到国内源 ›」→ 点击进入软件页弹「apt 源 · 建议 清华」（阿里云·当前 / 清华·推荐 / 中科大 / 官方）→「用这个源」→ toast「源已切换到 清华，索引更新已提交」，`sources.list` 变为清华 https 源；测试备份已删除。
4. **P86 每日自动体检**（`MainActivity.java`）：新增 `maybeDailyHealthCheck()`：仅 rootfs 存在时运行；用本地日期 `yyyy-MM-dd` 存 `lastcheck` 偏好 `autoDay`，同一天只触发一次；`lastcheck.ts` 已是今天则只记 `autoDay` 跳过；否则写 `autoDay` 并提交 `runner.submit(healthCheckCmd(), "每日体检")`。`onResume` 延时 5.5 秒调用，`svcBeatTick()`（30 秒心跳）也调用；`refreshLastCheck` 对含「每日」label 显示「上次自动体检」。真机验证（双机）：一号机 `lastcheck.xml` 有 `autoDay=2026-12-19`、`label=每日体检`、`ts=1797666845367`、`bad=0`；二号机有 `autoDay=2026-12-19`、`id=220`、`label=每日体检`、`ts=1797666869250`，概览显示「上次自动体检 6 分钟前 · 没毛病 / 网络：国际不通·国内通（换国内源即可）」。
5. **P87 全部修掉纳入 port 类并逐条确认**（`MainActivity.java`）：`checkFixes` 中「收掉占端口的再重启」kind 改为 `portkill`，`renderDiag` 单独处理；`renderDiag` 收集 `portMoves`（按端口去重，仅 `kind=portmove` 且 `svcByPort` 命中），`allCount = batch.size() + portMoves.size()`，≥2 时显示「省事点：一次跑完这 N 项（换端口会逐条问）/ 全部修掉」；点它进入 `runAllFixes` → `askPortMovesSequentially`：逐个弹窗问「端口 X 被别的程序占着 / 跳过 / 换到空端口」，只有选换才 `findFreePortLater + rewriteServicePort + restartSvcCmd`，不静默换；单行 `portmove` 点击仍直接换。换过端口后自动复查用新 `healthCheckCmd()` 重算（修掉旧命令仍查老端口导致误报「没通」的 bug）。
   - 真机验证（一号机）：临时向任务 27 输出注入 Gotify 5255 未通、Navidrome 4533 pid 对不上两条测试行（原件备份，验后已恢复）；任务详情显示「体检的 ✗ 都能点着修（3 项）」「省事点：一次跑完这 2 项（换端口会逐条问）」「全部修掉 ›」；点击后弹窗「端口 4533 被别的程序占着」（跳过 / 换到空端口）；点「换到空端口」任务 29 执行：Gotify 重启 5255 成功，Navidrome 换到 8093 且 `serve.sh` 同步为 8093；自动复查按新端口检查全部 ✓，末尾「修好了 1 项：✗ 从 1 项变成 0 项」。测试后已把 Navidrome 改回 4533（`ND_PORT=4533`）并恢复任务 27 原始输出、删除备份。
6. **双机装包**：
   - 一号机 `2020ba9a`（vivo V1921A，Android 10）：`lastUpdateTime` 16:17:00，安装后确认 `versionName=3.4.90 / versionCode=282`；9 个服务全部运行中，概览显示「上次『体检修复 · 全部修掉』· 没毛病 / 网络：国际通 · 国内通」，Navidrome 详情自检通过。
   - 二号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12）：`lastUpdateTime` 16:18:00，`versionName=3.4.90 / versionCode=282`；启动概览正常，拉起后 Caddy 8088 / qBittorrent 8085 / 苹果CMS 8091 均 HTTP 200。

## Gitee

- 新建 Release v3.4.90，上传 apk-manifest.json / apk.part0 / apk.part1。
- 删除 v3.4.88（id 1478123）的三个 APK 附件（4232592 / 4232597 / 4232601），只留最近两版 APK：v3.4.89 与 v3.4.90。
- `dist/app-update.json` 更新为 3.4.90 / 282（apkUrl 指向 v3.4.90 发布页）。