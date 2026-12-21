# 3.5.43 发布记录

## 版本
- versionName：`3.5.43`
- versionCode：`335`
- 构建：`gradlew.bat clean assembleDebug -I artifacts/_build3543.gradle --offline`（JDK17，输出 `build-3543`）
- APK：191,009,350 B，sha256 `2c6c4dcdede926b2e97e21ddd3953bd862c9b9b6d358f17d1579cb1e4fc560dc`

## 功能
- 目录页新增当前目录文件名搜索：`q`（trim 后最长 80 字符，大小写不敏感包含匹配），摘要「搜索『kw』：显示 X / 共 N 项」，输入框保留关键字与「× 清除」，无匹配空状态与清除链接，关键字全部 HTML 转义。
- 新增排序胶囊「名称 / 大小 / 修改时间」：`sort=name|size|time`、`order=asc|desc`；当前项蓝底高亮并显示 ↑/↓；点击当前字段切换升降序，点击其他字段按默认方向排序并保留搜索关键字；非法参数回退名称升序；文件夹始终在文件之前；大小/时间同级按名称升序兜底。
- 搜索/排序后的列表保留复选框、全选、多选打包下载、单行下载/打包 ZIP、重命名、删除、新建文件夹；≤560px 时搜索表单与排序胶囊自动换行、输入框自适应。

## 真机与电脑端验证
- 五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）通过 `install-apk.ps1` 安装成功：versionName 3.5.43 / versionCode 335，lastUpdateTime 2026-12-21 13:47:00；桌面图标启动后前台运行。
- HTTPS 8446（Basic Auth）：`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.43 (335)`、`httpsPort=8446`、`httpsAvailable=true`；默认 `/files/` 200（响应 12,119 B，解析后 10,930 字符），顺序 `电脑文件`、`配置示例`、`测试文件 3.5.28.txt`，摘要「共 3 项 · 按名称排序（升序）」，高亮「名称 ↑」。
- 搜索：`?q=配置` 200（9,967 B），复选框仅 `配置示例`，摘要「搜索『配置』：显示 1 / 共 3 项」，显示「× 清除」；`?q=不存在` 200，0 项，空状态「没有匹配」+「清除搜索」；`?q=<b>x&y</b>` 200，转义为 `&lt;b&gt;x&amp;y&lt;/b&gt;`，无原始标签。
- 排序：`sort=name&order=desc` 顺序 `配置示例`、`电脑文件`、`测试文件 3.5.28.txt`，高亮「名称 ↓」；`sort=size&order=desc` 摘要「共 3 项 · 按大小排序（降序）」高亮「大小 ↓」；`sort=time&order=desc` 摘要按修改时间降序、高亮「修改时间 ↓」、顺序 `配置示例`、`电脑文件`、`测试文件 3.5.28.txt`；`sort=time&order=asc` 高亮「修改时间 ↑」、顺序 `电脑文件`、`配置示例`、`测试文件 3.5.28.txt`；`sort=bogus&order=bogus` 回退名称升序「名称 ↑」。
- 组合：`?q=配置&sort=name&order=desc` 搜索保留关键字，胶囊链接分别指向 `sort=name&order=asc&q=配置`、`sort=size&order=asc&q=配置`、`sort=time&order=desc&q=配置`；未认证 401；HTTP 8086 `?q=配置&sort=size&order=desc` 200（9,967 B）。
- 截图：`artifacts/3.5.43/files-sort.png`（1000x709）、`artifacts/3.5.43/files-search.png`（1000x605）。
- 其余手机：三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机按用户要求跳过，晚上统一回归；frp 保持暂停。

## 分卷
目录 `artifacts/apk-parts-3.5.43/`：
- `apk-manifest.json`：662 B，sha256 `9d83a2cbc82cb4c802467a4914ce24446245cd99f5467c5903859c3429f04218`
- `apk.part0`：83,886,080 B，sha256 `b096d918aeeafe9744c801fdf376ffed969c3cb53124c452e2600c94f81d032b`
- `apk.part1`：83,886,080 B，sha256 `6bef51ed961f11ef38ae1807e9e228051dc2a06b21e0d19e0967e051a6509f96`
- `apk.part2`：23,237,190 B，sha256 `2c70ed650ee1df21e9064c3423265b26e15c001eb7062e2e39e06644618b3226`
- 合并 sha256 与 APK 一致：`2c6c4dcdede926b2e97e21ddd3953bd862c9b9b6d358f17d1579cb1e4fc560dc`

## Gitee Release
- Release `v3.5.43`，id `1488002`，标题「v3.5.43 共享文件夹名称搜索与多字段排序」。
- 上传前删除旧版 v3.5.41 的 4 个 APK 附件（`4261417`/`4261422`/`4261430`/`4261431`），仓库仅保留最近两版 APK 附件（v3.5.42 / v3.5.43）。
- 新附件：`apk-manifest.json`（`4262840`）、`apk.part0`（`4262903`）、`apk.part1`（`4262991`）、`apk.part2`（`4263005`）。
- 匿名下载校验：4 个附件均 HTTP 200，大小与 sha256 与本地一致；manifest 标注 3.5.43/335 与 APK sha256。
- 发布时自动生成的 tag 指向旧 HEAD，提交后用 annotated tag `v3.5.43` 强制推送修正。

## 回填
- `README.md` 顶部进度表新增 P159、末尾新增 3.5.43 小节与两张截图。
- `tools/roadmap-remaining.md` 第 13 项标记已完成。
- `dist/app-update.json` 更新为 3.5.43 / 335。
- `artifacts/_split.py` 指向 `build-3543` / `apk-parts-3.5.43` / 3.5.43 / 335。