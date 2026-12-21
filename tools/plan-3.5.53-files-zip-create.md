# 3.5.53 共享文件夹选中项打包为 ZIP 保存在当前目录 · 实现规划

## 背景

3.5.41/3.5.42 支持单文件「打包 ZIP」与多选「打包下载选中项（ZIP）」，但均以浏览器下载结束；3.5.51/3.5.52 已补齐单包与批量在线解压。缺少与解压对称的一步：把共享目录内勾选的文件/文件夹直接在当前目录生成一个 ZIP 文件，留在手机上继续在线解压、下载或通过其他设备访问。本轮新增该能力。

## 方案

- **接口**：`POST /files/zip-create` → `handleZipCreate`，字段 `dir`（当前目录）、`items`（勾选的当前目录直属项，按行拆分、兼容 `\r\n`、空行忽略、规范路径去重）、`name`（压缩包名称，可选）。
- **当前目录与名称校验**：当前目录回收站/越界 403、不存在 404「当前目录不存在」。`name` trim 后为空默认 `打包.zip`；未以 `.zip`（不区分大小写）结尾自动补 `.zip`；原始名或补全后超过 100 字符 400「压缩包名称过长（最多 100 个字符）」；以 `.` 开头、等于 `.agentos-trash`、`validAffix` 不通过或长度 ≤ 4 返回 400「压缩包名称包含非法字符或不合法」。
- **条目录校验**：空选 400「请先勾选要打包为 ZIP 的文件或文件夹」；条目回收站 403、不存在 404「选中的文件或文件夹不存在：…」、父目录 canonical 不等于当前目录 403「只能打包当前目录内的项目」；规范路径去重；最多 200 项，超出 413「一次最多选择 200 项打包为 ZIP」。
- **重名冲突**：目标归档已在当前目录存在（文件或文件夹同名）返回 409「当前目录已存在同名文件或文件夹，无法打包：<名称>」，不覆盖已有内容。
- **打包实现**：在当前目录创建 `.agentos-zip-*.tmp` 临时文件，写入 `ZipOutputStream`，复用 `zipAddDir` / `zipAddFile`（目录递归、排序、防越界与环、保留修改时间、UTF-8 文件名），沿用 512 MB / 5000 条目上限（`ZipLimitException` 413 且提示改为「打包为 ZIP」）；写完后 `renameTo` 为最终归档名，任意异常或限制触发在 finally 删除临时文件、不留半成品；成功 303 回当前目录并带 `?zipped=1&n=<项数>&name=<归档名>`，横幅「✓ 已将 N 项打包为 ZIP：xxx.zip（可在列表中解压或下载）」。
- **页面**：CSS 新增绿色按钮 `button.zipc` 与名称输入框 `input.zn`；工具行在「批量解压选中项」右侧新增 `zipCreateForm`（隐藏 `dir`、`items id="zcItems"`、`input.zn id="zipCreateName"` 占位「压缩包名（默认 打包.zip）」maxlength 100、`button.zipc id="zipCreateBtn"`「打包为 ZIP」）；JS `submitZipCreate()` 校验勾选、空名默认 `打包.zip`、confirm「确定将选中的 N 项打包为 ZIP「xxx.zip」并保存在当前目录？」，提交时禁用按钮 3 秒显示「正在打包…」；页脚同步补充说明。
- **版本与验证**：`versionCode 345` / `3.5.53`；clean 离线构建；五号机安装真机验证 + HTTPS/HTTP 端到端 59 项断言（未认证、页面入口/HTTP 8086、空选/名称/越界/回收站/不存在校验、成功打包含空目录/嵌套内容可解压、重复项空行、重名 409 不改已有内容、默认名称与大写 `.ZIP`、子目录内打包、200/201 上限、清理后恢复基线）。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3553.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.53/files-zip-create-select.png`、`files-zip-create-done.png`