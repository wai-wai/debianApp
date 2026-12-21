# 3.5.44 发布记录

## 版本
- versionName：`3.5.44`
- versionCode：`336`
- 构建：`gradlew.bat clean assembleDebug -I artifacts/_build3544.gradle --offline`（JDK17，输出 `build-3544`）
- APK：191,009,350 B，sha256 `3241bb0f9a8845814d0ea6d666d34add5a6b82a5c800ecbecb79990b7e13482d`

## 功能
- 共享文件夹删除改为移入隐藏回收站 `/root/share/.agentos-trash`（槽位目录内含 `item` 与 `meta.txt` 原相对路径），不再直接永久删除；移入失败自动回滚并返回 500。
- 目录页删除确认改为「移入回收站，可恢复」，删除成功后回到原目录并显示「✓ 已移入回收站，可恢复或永久删除 · 打开回收站」横幅，工具行新增「🗑 回收站（N）」入口；回收站目录不出现在文件列表。
- 新增 `GET/HEAD /files/trash` 回收站页面：列出原路径、类型/大小、删除时间，支持单项「恢复」、单项「永久删除」、顶部「清空回收站」；空状态、操作结果横幅、≤560px 卡片式响应式布局，动态内容全部转义。
- 新增 `POST /files/trash/restore`、`POST /files/trash/delete`、`POST /files/trash/empty`：恢复按原相对路径放回（自动创建缺失父目录，原位置同名返回 409 冲突提示，成功后回原目录并显示「✓ 已从回收站恢复到原路径」）；永久删除与清空不可恢复；槽位 id 经正则与规范路径校验，非法或越界返回 404。
- 回收站路径受保护：直接访问 `/files/.agentos-trash` 或子路径 303 到回收站页；下载返回 404、批量打包返回 403、在线编辑/保存/预览/重命名/删除拒绝操作；目录页与工具行更新说明。

## 真机与电脑端验证
- 五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）通过 `install-apk.ps1` 安装成功：versionName 3.5.44 / versionCode 336，lastUpdateTime 2026-12-21 14:12:37；桌面图标启动后前台运行。
- HTTPS 8446（Basic Auth）：`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.44 (336)`、`httpsPort=8446`、`httpsAvailable=true`、`sharePath=/root/share`。
- 端到端全部通过（33 项断言）：初始回收站为空、目录页显示「回收站（0）」；新建测试目录并上传嵌套文件后根目录列表显示测试目录且不含 `.agentos-trash`；删除目录 303 `/files/?trash=1`，目录页显示横幅与「回收站（1）」且原路径 404；回收站页「共 1 项」含恢复/永久删除表单；恢复 303 `/files/?restored=1`，目录页显示「已从回收站恢复」与「回收站（0）」，嵌套文件内容完整；同名冲突恢复返回 409 且含「同名」提示，删除新目录后再恢复成功且原文件完整；永久删除 303 带消息，回收站变空；清空回收站 303 带「回收站已清空（共 1 项）」，回收站变空；直接访问 `.agentos-trash` 或子路径 303 到 `/files/trash`；下载回收站路径 404；批量打包回收站项 403；msg `<b>x</b>` 转义为 `&lt;b&gt;x&lt;/b&gt;`；HEAD 200 空 body；未认证 401；非法 id 恢复 404；前导点名称被 `sanitizeName` 清洗，不会覆盖隐藏目录。
- 清理：测试目录与演示用的 `周报草稿.txt`、`配置备份.txt` 均已移入回收站并清空；最终根目录仍为原有 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`）、`回收站（0）`、无残留演示文件。
- HTTP 8086：`/files/trash` 200。
- 截图：`artifacts/3.5.44/files-trash-banner.png`（1000x760，删除后横幅与回收站入口）、`artifacts/3.5.44/trash-list.png`（1000x407，回收站两项条目、恢复/永久删除/清空按钮）。
- 其余手机：三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机按用户要求跳过，晚上统一回归；frp 保持暂停。

## 分卷
目录 `artifacts/apk-parts-3.5.44/`：
- `apk-manifest.json`：662 B，sha256 `2e1a75ec8c4fcab7ce2dad65e0eeb73d134fc607988363a72acf30ba14a5e827`
- `apk.part0`：83,886,080 B，sha256 `17362526bc4c59a43f976c1574ac09de8d8cdc0bd9d32411cf883595fee54018`
- `apk.part1`：83,886,080 B，sha256 `6bef51ed961f11ef38ae1807e9e228051dc2a06b21e0d19e0967e051a6509f96`
- `apk.part2`：23,237,190 B，sha256 `db30ec8e289a5fb87cfc03708cb775acfdfcde9b0ca92df770339e7fa73cecf7`
- 合并 sha256 与 APK 一致：`3241bb0f9a8845814d0ea6d666d34add5a6b82a5c800ecbecb79990b7e13482d`

## Gitee Release
- Release `v3.5.44`，id `1488227`，标题「v3.5.44 共享文件夹回收站」，创建于 2026-12-21 14:19:43。
- 上传前删除旧版 v3.5.42 的 4 个 APK 附件（`4261867`/`4261876`/`4261880`/`4261882`，接口均返回「删除附件成功」），仓库仅保留最近两版 APK 附件（v3.5.43 / v3.5.44）。
- 新附件：`apk-manifest.json`（`4264694`）、`apk.part0`（`4264702`）、`apk.part1`（`4264705`）、`apk.part2`（`4264707`）。
- 匿名下载校验（无登录 Cookie）：4 个附件 `releases/download/v3.5.44/<name>` 均 HTTP 200，大小与 sha256 与本地一致；manifest 标注 3.5.44/336 与 APK sha256。
- 发布时自动生成的 tag 指向旧 HEAD，提交后用 annotated tag `v3.5.44` 强制推送修正。

## 回填
- `README.md` 顶部进度表新增 P160、末尾新增 3.5.44 小节与两张截图。
- `tools/roadmap-remaining.md` 第 14 项标记已完成。
- `dist/app-update.json` 更新为 3.5.44 / 336。
- `artifacts/_split.py` 指向 `build-3544` / `apk-parts-3.5.44` / 3.5.44 / 336。