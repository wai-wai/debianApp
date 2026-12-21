# 3.5.40 发布记录

## 版本
- versionName：`3.5.40`
- versionCode：`332`
- 构建：`gradlew.bat clean assembleDebug -I artifacts/_build3540.gradle --offline`（JDK17，输出 `build-3540`）
- APK：190,992,966 B，sha256 `a4defccdc07d5671dc6044ce456b3e731a465de8f26369826296945ac40abb46`

## 功能
- `/services/logs` 新增状态筛选 `f=all|err|warn|stop|up`：筛选胶囊显示实时数量，高亮当前项；非法值回退全部。
- 新增关键字搜索 `q=`：服务名、端口、最近一行大小写不敏感匹配，trim 后最多 80 字符，所有输出 HTML 转义；无匹配显示空状态与「清除筛选」；筛选/搜索同时生效时 meta 显示「显示 X / 共 N」。
- 新增 `auto=1` 自动刷新：每 5 秒刷新总览，保留筛选与搜索词，用 `sessionStorage.logsOvScroll` 保存并恢复滚动位置；工具栏绿色「自动刷新：开（5 秒）」。
- 3.5.39 卡片直接启停、结果横幅、3.5.36/3.5.37 单日志页、Basic Auth、HTTP 8086 / HTTPS 8446 均不回归。

## 真机与电脑端验证
- 五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）通过 `install-apk.ps1` 安装成功：versionName 3.5.40 / versionCode 332，lastUpdateTime 2026-12-21 12:28:42；桌面图标启动后前台运行。
- HTTPS 8446（Basic Auth）：`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.40 (332)`、`httpsPort=8446`、`httpsAvailable=true`。
- 筛选与搜索：默认 200（20,036 字节），17 张卡片，筛选胶囊「全部 17 / 有错误 11 / 有警告 3 / 未运行 6 / 运行中 11」；`f=err` 11 张卡、显示 11 / 17、有错误胶囊高亮；`f=stop` 6 张卡；`f=up` 11 张卡；`q=gitea` 1 张卡；`q=<b>x&y</b>` 输入值转义为 `&lt;b&gt;x&amp;y&lt;/b&gt;`、无原始标签、显示空状态；`f=bogus` 回退 17 张卡。
- 自动刷新：`f=err&q=a&auto=1` 返回 200（12,931 字节），含绿色「自动刷新：开（5 秒）」、`location.reload()`、`logsOvScroll` 滚动保存恢复脚本、筛选保留链接 `f=err&amp;q=a&amp;auto=1`；搜索表单含隐藏 `f=err` 与 `auto=1`。
- 回归：未认证 401、HEAD 200、HTTP 8086 `f=err` 200。
- 截图：`artifacts/3.5.40/overview-filter.png`（1000x1558 整页，有错误筛选 11 卡）、`artifacts/3.5.40/overview-auto.png`（1000x662 顶部特写，自动刷新开启 + 筛选胶囊 + 首行卡片）。
- 其余手机：三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机按用户要求跳过，晚上统一回归；frp 保持暂停。

## 分卷
目录 `artifacts/apk-parts-3.5.40/`：
- `apk-manifest.json`：662 B，sha256 `1ea34cf1ecf5c6a4562b68cc580311d5802ccdd580c91dba196a9f87fb53ada8`
- `apk.part0`：83,886,080 B，sha256 `ec9de24510dd3c66c6247042c21bc51def27cc4ebacc5efb1238c7efe1b72509`
- `apk.part1`：83,886,080 B，sha256 `75045e601cd4e316aa6ed340bd3d8fd22f1c897a80db89fa9cdf6b825a754dfa`
- `apk.part2`：23,220,806 B，sha256 `52941b6a82d13a82e11ed042bd425053bead57704e9a3d4a678c71c9d6c1c458`
- 合并 sha256 与 APK 一致：`a4defccdc07d5671dc6044ce456b3e731a465de8f26369826296945ac40abb46`

## Gitee Release
- Release `v3.5.40`，id `1487624`，标题「v3.5.40 日志总览状态筛选、搜索与自动刷新」。
- 上传前删除旧版 v3.5.38 的 4 个 APK 附件（`4260374`/`4260379`/`4260385`/`4260388`），仓库仅保留最近两版 APK 附件（v3.5.39 / v3.5.40）。
- 新附件：`apk-manifest.json`（`4261058`）、`apk.part0`（`4261065`）、`apk.part1`（`4261072`）、`apk.part2`（`4261077`）。
- 匿名下载校验：4 个附件均 HTTP 200，大小与 sha256 与本地一致；manifest 标注 3.5.40/332 与 APK sha256。
- 发布时自动生成的 tag 指向旧 HEAD，提交后用 annotated tag `v3.5.40` 强制推送修正。

## 回填
- `README.md` 顶部进度表新增 P156、末尾新增 3.5.40 小节与两张截图。
- `tools/roadmap-remaining.md` 第 10 项标记已完成。
- `dist/app-update.json` 更新为 3.5.40 / 332。
- `artifacts/_split.py` 指向 `build-3540` / `apk-parts-3.5.40` / 3.5.40 / 332。