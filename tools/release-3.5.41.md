# 3.5.41 发布记录

## 版本
- versionName：`3.5.41`
- versionCode：`333`
- 构建：`gradlew.bat clean assembleDebug -I artifacts/_build3541.gradle --offline`（JDK17，输出 `build-3541`）
- APK：190,992,966 B，sha256 `ce3f0070ee0ea985a00a93d775ab917fcc801b8b9eb132d85b3c62a8b408eb3d`

## 功能
- 新增 `GET/HEAD /files/download?path=<相对路径>`（Basic Auth）：文件以附件下载；文件夹在手机端递归打包为 UTF-8 ZIP 后下载（根目录为 `share.zip`，子目录为 `<目录名>.zip`）；缺 path 400、越界路径 403、不存在 404；HEAD 支持；HTTP 8086 与 HTTPS 8446 均可。
- ZIP 打包安全与限制：规范路径校验防止越界符号链接，规范路径集合防目录环；总大小上限 512 MB、条目上限 5000，超限 413 中文提示；临时 ZIP 发送后立即删除；空目录也写入条目；中文条目/文件名正确编码。
- 共享文件夹目录页：每个文件新增「下载」按钮，每个文件夹新增「打包 ZIP」按钮，工具行新增「📦 打包下载当前目录（ZIP）」，页脚更新说明；原有上传/预览/编辑/重命名/删除/新建保持不变。

## 真机与电脑端验证
- 五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）通过 `install-apk.ps1` 安装成功：versionName 3.5.41 / versionCode 333，lastUpdateTime 2026-12-21 12:55:36；桌面图标启动后前台运行。
- HTTPS 8446（Basic Auth）：`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.41 (333)`、`httpsPort=8446`、`httpsAvailable=true`；`/files/` 200（6,518 字节），含 1 个「下载」、2 个「打包 ZIP」、1 个「打包下载当前目录（ZIP）」。
- 单文件下载：`/files/download?path=测试文件 3.5.28.txt` 200，40 B，sha256 `dbaaf403d661a636e2979b487eee2c21a819cb96e8c5c1ad0a69a4c7da47b13b`，与手机原文件一致；响应 `Content-Type: application/octet-stream`、`Content-Disposition: attachment; filename="download"; filename*=UTF-8''%E6%B5%8B...`。
- 目录 ZIP：`path=配置示例` 200，410 B，`Content-Type: application/zip`、`Content-Length: 410`、`filename*=UTF-8''%E9%85%8D%E7%BD%AE%E7%A4%BA%E4%BE%8B.zip`；Python `zipfile` 条目 `['配置示例/', '配置示例/启动说明.txt']`，内容正常，`testzip()` 为 None。
- 根目录 ZIP：`path=` 200，1,034 B，条目 `['share/', 'share/测试文件 3.5.28.txt', 'share/电脑文件/', 'share/电脑文件/readme.txt', 'share/配置示例/', 'share/配置示例/启动说明.txt']`，`testzip()` 为 None。
- HEAD 目录 ZIP 200 且带 `Content-Type: application/zip`、`Content-Length: 410`；缺失 path 400、`path=../etc` 403、`path=nope` 404、未认证 401、HTTP 8086 目录 ZIP 200。
- 截图：`artifacts/3.5.41/files-download.png`（1000x556 桌面布局）、`artifacts/3.5.41/files-download-mobile.png`（420x663 窄屏布局）。
- 其余手机：三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机按用户要求跳过，晚上统一回归；frp 保持暂停。

## 分卷
目录 `artifacts/apk-parts-3.5.41/`：
- `apk-manifest.json`：662 B，sha256 `09c4d0fb83f5bbaeb764972b6ed9f1b5335eb01707336145c0748f517761810e`
- `apk.part0`：83,886,080 B，sha256 `7d94e383f3a89f412294793da76b493cf8bc0bc7cf74fe238ad863034c31896b`
- `apk.part1`：83,886,080 B，sha256 `75045e601cd4e316aa6ed340bd3d8fd22f1c897a80db89fa9cdf6b825a754dfa`
- `apk.part2`：23,220,806 B，sha256 `bbde76e984a59914a7ee386d01cd5d10af574c42c9640b2cab0931e0e4a69d4a`
- 合并 sha256 与 APK 一致：`ce3f0070ee0ea985a00a93d775ab917fcc801b8b9eb132d85b3c62a8b408eb3d`

## Gitee Release
- Release `v3.5.41`，id `1487720`，标题「v3.5.41 共享文件夹单文件下载与目录 ZIP 打包下载」。
- 上传前删除旧版 v3.5.39 的 4 个 APK 附件（`4260564`/`4260568`/`4260571`/`4260572`），仓库仅保留最近两版 APK 附件（v3.5.40 / v3.5.41）。
- 新附件：`apk-manifest.json`（`4261417`）、`apk.part0`（`4261422`）、`apk.part1`（`4261430`）、`apk.part2`（`4261431`）。
- 匿名下载校验：4 个附件均 HTTP 200，大小与 sha256 与本地一致；manifest 标注 3.5.41/333 与 APK sha256。
- 发布时自动生成的 tag 指向旧 HEAD，提交后用 annotated tag `v3.5.41` 强制推送修正。

## 回填
- `README.md` 顶部进度表新增 P157、末尾新增 3.5.41 小节与两张截图。
- `tools/roadmap-remaining.md` 第 11 项标记已完成。
- `dist/app-update.json` 更新为 3.5.41 / 333。
- `artifacts/_split.py` 指向 `build-3541` / `apk-parts-3.5.41` / 3.5.41 / 333。