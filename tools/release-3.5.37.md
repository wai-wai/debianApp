# 3.5.37 发版记录

- **版本**：versionCode 329 / versionName 3.5.37
- **APK**：`build-3537/app/outputs/apk/debug/app-debug.apk`，190,992,966 B，sha256 `00ab8a6383466ae35f885192c7089e354523a0f54f18f888a208947ae70af2a5`
- **分卷**（`artifacts/apk-parts-3.5.37/`）：
  - `apk-manifest.json` 662 B
  - `apk.part0` 83,886,080 B，sha256 `9bf68c6ac6875a32ab0b0c3c3308eafe1a090a8c0b719526fc1a753a70d99b6e`
  - `apk.part1` 83,886,080 B，sha256 `75045e601cd4e316aa6ed340bd3d8fd22f1c897a80db89fa9cdf6b825a754dfa`
  - `apk.part2` 23,220,806 B，sha256 `e68cc5909e7e916475990e9abe883ee9cc7ae6ef3e79e70325c8a7145d84f96c`

## 内容
- `LanPortal.java`：
  - 日志页工具栏新增关键字搜索表单，提交 `GET /services/log?port=<端口>&q=<关键字>`；关键字 trim 后最多 80 字符，在最后 300 行内做大小写不敏感筛选，只展示匹配行；meta 显示「匹配「关键字」N 行」；无匹配展示友好空状态并提供清除筛选 / 下载说明。
  - 匹配行使用 `<mark>` 高亮命中片段；`highlightLine()` 按原始字符串下标切分并逐段 `esc()` 转义，避免 HTML 注入。
  - `logLevel()` 判断错误/警告级别：错误包含 `error`/`fatal`/`panic`/`exception`/`[E]`/`failed`/「失败」，警告包含 `warn`/`[W]`/「警告」；日志每行用独立 `span.ll` 渲染并加 `e` / `w` 样式，meta 显示「错误/异常 N」「警告 M」胶囊。
  - 新增 `auto=1` 自动刷新：工具栏「自动刷新：关 / 开（3 秒）」切换按钮保留当前 `q`；开启后每 3 秒 `location.reload()`，刷新前保存 `window.scrollY` 到 `sessionStorage`，加载后恢复；`logUrl()` 统一生成保留 `q`/`auto` 的链接。
  - `download=1` 忽略 `q` / `auto`，仍返回最后 512 KB 原始日志；首页 footer 说明同步补充筛选、高亮与自动刷新。
- `versionCode 329` / `versionName 3.5.37`；规划与实施见 `tools/plan-3.5.37-lanportal-log-filter.md`，路线图新增第 7 项已完成。

## 验证结果
- 构建：`.\gradlew.bat -I artifacts\_build3537.gradle assembleDebug --offline -q` 成功，APK 190,992,966 B，sha256 `00ab8a6383466ae35f885192c7089e354523a0f54f18f888a208947ae70af2a5`。
- 五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.37 / 329（`RESULT: OK`，lastUpdateTime 2026-12-21 11:26:12）；App 启动后 `/api/status` 返回 `vivo V1921A · Debian 环境 3.5.37 (329)`、`httpsPort=8446`、`httpsAvailable=true`。
- 电脑端实测（HTTPS 8446，Basic Auth）：
  - 默认日志页 `/services/log?port=3000` 200（9,350 字节），包含搜索框、`自动刷新：关`、`class="ll e"` 2 行、`class="ll w"` 2 行。
  - `q=gitea` 200（6,762 字节），显示 16 行 / 17 处 `<mark>` 高亮，meta 含「匹配「gitea」16 行」与错误/异常 2、警告 2；`q=error` 200 显示空状态（日志里是 `[E]` 标记，不含 error 字样），无 `<pre>`；`q=zzz_no_such_log_word` 同样显示空状态。
  - `q=<b>x&y</b>` 200，输入与提示中的关键字均被转义为 `&lt;b&gt;x&amp;y&lt;/b&gt;`，页面中不存在原始 `<b>x&y</b>`。
  - `q=gitea&auto=1` 200（7,147 字节），包含绿色「自动刷新：开（3 秒）」、「自动刷新 3 秒」胶囊、隐藏字段 `name="auto" value="1"`、保留筛选的链接 `q=gitea&amp;auto=1` 与 `location.reload()` 脚本。
  - `q=error&download=1` 200（4,480 字节），下载文件 sha256 `4b5b8b735f04ad3dca69b6a8205698da29c6443ecf34413e3b5a78434ad9eb71` 与手机 `files/rootfs/tmp/agentos-svc-3000.log` 完全一致。
- 截图：`artifacts/3.5.37/filtered.png`（关键字 `gitea` 筛选、黄色命中高亮、错误/警告计数）、`artifacts/3.5.37/auto-refresh.png`（自动刷新开启、绿色按钮与已保留的筛选）。
- 本轮五号机在线验证；三号机 `d803a8e7` 仍为数字密码锁屏（保持 3.5.27 / 319，未装），四号机离线、WiFi 机按用户说明跳过；其余手机晚上统一回归；frp 保持暂停。

## Gitee Release
- Release `v3.5.37`：id `1487263`，tag `v3.5.37`，名称「v3.5.37 内网服务台日志筛选高亮与自动刷新」。
- 附件：`apk-manifest.json`（id `4260184`，662 B）、`apk.part0`（id `4260190`，83,886,080 B）、`apk.part1`（id `4260194`，83,886,080 B）、`apk.part2`（id `4260196`，23,220,806 B）。
- 配额清理：上传前删除旧版 v3.5.35（id `1487006`）的 4 个 APK 附件（`4259339`、`4259350`、`4259353`、`4259355`，均返回删除成功）；仓库保留最近两版 APK（v3.5.36 / v3.5.37）与 rootfs / tpl / lib 资源附件。
- 匿名校验：4 个 `releases/download/v3.5.37/...` 附件最终均返回 HTTP 200，大小与本地一致；`apk-manifest.json` sha256 与本地一致（versionName 3.5.37 / versionCode 329 / APK sha256 `00ab8a63…af2a5`）。