# 3.5.42 发布记录

## 版本
- versionName：`3.5.42`
- versionCode：`334`
- 构建：`gradlew.bat clean assembleDebug -I artifacts/_build3542.gradle --offline`（JDK17，输出 `build-3542`）
- APK：190,992,966 B，sha256 `4e429148cd01d7d7a05eff6b1362ad3841bdb84a6f2c184b934781cc8a3852fa`

## 功能
- 新增 `POST /files/download-batch`（Basic Auth）：勾选当前目录多个文件/文件夹后一次打包为 ZIP 下载；空选择 400、越界/跨目录 403、不存在 404；最多 200 项、512 MB / 5000 条目上限（413 中文提示）；ZIP 顶层为所选项原名、目录递归保留结构与修改时间、UTF-8 中文名；临时 ZIP 发送后删除。
- 共享文件夹目录页：表头全选 `ckAll`、每行复选框 `ck`、工具行「打包下载选中项（ZIP）」按钮（隐藏 iframe 提交，按钮「正在打包…」状态，3 秒恢复）；全选/半选状态同步、无选择提示。
- 窄屏（≤560px）共享文件夹适配：上传区纵向排布，目录项改为两行卡片布局（名称/大小 + 操作按钮整行），工具行与页脚自动换行，修复右侧溢出截断。

## 真机与电脑端验证
- 五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）通过 `install-apk.ps1` 安装成功：versionName 3.5.42 / versionCode 334，lastUpdateTime 2026-12-21 13:11:28；桌面图标启动后前台运行。
- HTTPS 8446（Basic Auth）：`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.42 (334)`、`httpsPort=8446`、`httpsAvailable=true`；`/files/` 200（10,090 字节），含 3 个行复选框、1 个全选、`/files/download-batch` 表单与 `toggleAll` / `syncAll` / `submitZip`。
- 混合选择 `dir=&items=测试文件 3.5.28.txt\n配置示例`：200，591 B，`Content-Type: application/zip`、`filename*=UTF-8''share-%E9%80%89%E4%B8%AD%E9%A1%B9.zip`；条目 `['测试文件 3.5.28.txt', '配置示例/', '配置示例/启动说明.txt']`，`testzip()` 为 None；`测试文件 3.5.28.txt` sha256 `dbaaf403d661…`、`启动说明.txt` `523cc382f836…`。
- 仅选目录 `电脑文件`：200，299 B，条目 `['电脑文件/', '电脑文件/readme.txt']`，内容正常；子目录 `dir=配置示例` 选 `配置示例/启动说明.txt`：200，264 B，条目 `['启动说明.txt']`，文件名 `配置示例-选中项.zip`。
- 空选择 400、`items=../etc` 403、不存在 404、跨目录选择（`dir=配置示例` 选根目录文件）403、未认证 401、HTTP 8086 200。
- 截图：`artifacts/3.5.42/files-batch.png`（1000x637，桌面复选框/全选/批量下载按钮）。
- 其余手机：三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机按用户要求跳过，晚上统一回归；frp 保持暂停。

## 分卷
目录 `artifacts/apk-parts-3.5.42/`：
- `apk-manifest.json`：662 B，sha256 `714ef8227a0df529a644c86d6ea53ce917b6f57f5598fe997a6c3c3b777095e9`
- `apk.part0`：83,886,080 B，sha256 `7e1f8eda5e1a5d1381598481a0df7c100720b81e9e3acd0576112ad6025cb286`
- `apk.part1`：83,886,080 B，sha256 `75045e601cd4e316aa6ed340bd3d8fd22f1c897a80db89fa9cdf6b825a754dfa`
- `apk.part2`：23,220,806 B，sha256 `cab284be11352745905551935b541aac1ec7321369b071726827371847c6f828`
- 合并 sha256 与 APK 一致：`4e429148cd01d7d7a05eff6b1362ad3841bdb84a6f2c184b934781cc8a3852fa`

## Gitee Release
- Release `v3.5.42`，id `1487862`，标题「v3.5.42 共享文件夹多选打包下载」。
- 上传前删除旧版 v3.5.40 的 4 个 APK 附件（`4261058`/`4261065`/`4261072`/`4261077`），仓库仅保留最近两版 APK 附件（v3.5.41 / v3.5.42）。
- 新附件：`apk-manifest.json`（`4261867`）、`apk.part0`（`4261876`）、`apk.part1`（`4261880`）、`apk.part2`（`4261882`）。
- 匿名下载校验：4 个附件均 HTTP 200，大小与 sha256 与本地一致；manifest 标注 3.5.42/334 与 APK sha256。
- 发布时自动生成的 tag 指向旧 HEAD，提交后用 annotated tag `v3.5.42` 强制推送修正。

## 回填
- `README.md` 顶部进度表新增 P158、末尾新增 3.5.42 小节与截图。
- `tools/roadmap-remaining.md` 第 12 项标记已完成。
- `dist/app-update.json` 更新为 3.5.42 / 334。
- `artifacts/_split.py` 指向 `build-3542` / `apk-parts-3.5.42` / 3.5.42 / 334。