# 3.5.38 发布记录

## 版本
- versionName：`3.5.38`
- versionCode：`330`
- 构建：`gradlew.bat assembleDebug -I artifacts/_build3538.gradle --offline`（clean 后离线构建，输出 `build-3538`）
- APK：190,992,966 B，sha256 `ae525d58b2c0c26aa65221d48f4eddff1a85f7a2146290af7395f0e143e0bf83`

## 功能
- 新增只读 `GET/HEAD /services/logs`：遍历 `h.services()` 全部已登记服务，汇总日志大小、最后更新时间、错误/异常与警告计数（对应日志最后 64 KB 的最后 300 行）、最近一行（最多 150 字符）；存在错误行时卡片红框淡红底。
- 首页「服务控制（电脑端直接启停）」标题行右侧新增「查看日志总览 →」入口；总览页工具栏「刷新总览」「← 返回内网服务台」，每个服务提供「查看日志」「下载日志」。
- 页面头部汇总服务总数、有日志数、错误/异常总数与警告总数，所有动态内容 HTML 转义；Basic Auth 保护不变。

## 真机与电脑端验证
- 五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）通过 `install-apk.ps1` 安装成功：versionName 3.5.38 / versionCode 330，lastUpdateTime 2026-12-21 11:38:07；桌面图标启动后前台运行。
- HTTPS 8446（Basic Auth）：`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.38 (330)`、`httpsPort=8446`、`httpsAvailable=true`；`/services/logs` 200（13,723 字节），17 张日志卡（8 张 `logcard bad`）、34 个 `/services/log?port=` 链接、17 个下载链接；含「服务日志总览」「17 个服务」、汇总「错误/异常 10」「警告 7」与各服务最近一行；首页 200（24,508 字节）包含 `/services/logs` 与「查看日志总览」；未认证 401、HEAD 200；HTTP 8086 `/services/logs` 200。
- 日志分级统计（最后 300 行）：Gitea 错误 2 / 警告 2、Gatus 1/0、Syncthing 1/1、Caddy 0/4、qBittorrent 1/0、Navidrome 1/0、代理加速 mihomo 2/0、Memos 1/0、FileBrowser 1/0，其余 0。
- 截图：`artifacts/3.5.38/logs-overview.png`（1000x2100 整页）、`artifacts/3.5.38/home-logs-link.png`（1000x198，首页服务控制标题 + 入口 + 首行卡片）。
- 其余手机：三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机按用户要求跳过，晚上统一回归；frp 保持暂停。

## 分卷
目录 `artifacts/apk-parts-3.5.38/`：
- `apk-manifest.json`：662 B，sha256 `f5aa7a95f899ec99bef786260ea2469aabe81cd5326de2ff30f913a9199c6cc5`
- `apk.part0`：83,886,080 B，sha256 `0abf878e35a08238ea8de7bb8362e40289ae0c711aad2999ffdcea4a78103a46`
- `apk.part1`：83,886,080 B，sha256 `75045e601cd4e316aa6ed340bd3d8fd22f1c897a80db89fa9cdf6b825a754dfa`
- `apk.part2`：23,220,806 B，sha256 `e10fabeb2d02ac2da3068900cc2753543df5dae20966699a562588790c92f802`
- 三个分卷合并 sha256 与 APK 一致：`ae525d58b2c0c26aa65221d48f4eddff1a85f7a2146290af7395f0e143e0bf83`

## Gitee Release
- Release `v3.5.38`，id `1487355`，标题「v3.5.38 内网服务台服务日志总览」。
- 上传前删除旧版 v3.5.36 的 4 个附件（`4259584`/`4259593`/`4259606`/`4259607`），仓库仅保留最近两版 APK 附件（v3.5.37 / v3.5.38）。
- 新附件：`apk-manifest.json`（`4260374`）、`apk.part0`（`4260379`）、`apk.part1`（`4260385`）、`apk.part2`（`4260388`）。
- 匿名下载校验：4 个附件均 HTTP 200，大小与 sha256 与本地一致；manifest 标注 3.5.38/330 与 APK sha256。
- 发布时自动生成的 tag 指向旧 HEAD，提交后用 annotated tag `v3.5.38` 强制推送修正。

## 回填
- `README.md` 顶部进度表新增 P154、末尾新增 3.5.38 小节与两张截图。
- `tools/roadmap-remaining.md` 第 8 项标记已完成。
- `dist/app-update.json` 更新为 3.5.38 / 330。
- `artifacts/_split.py` 指向 `build-3538` / `apk-parts-3.5.38` / 3.5.38 / 330。