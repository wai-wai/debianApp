# 3.5.52 共享文件夹批量解压选中的 .zip · 实现规划

## 背景

3.5.51 已支持单个 `.zip` 行内解压到同名文件夹；当一次上传多个压缩包（如分卷资料、多项目压缩包）时仍需逐个点击。本轮在工具行新增「批量解压选中项」，复用目录页复选框一次解压多个 `.zip`，并保证整批预检、失败整批回滚。

## 方案

- **接口**：`POST /files/unzip-batch` → `handleUnzipBatch`，字段 `dir`（当前目录）、`items`（勾选的当前目录直属 `.zip`，按行拆分、兼容 `\r\n`、空行忽略、规范路径去重）。
- **校验**：当前目录回收站/越界 403、不存在 404；空选 400「请先勾选要解压的 .zip 压缩包」；条目回收站 403、不存在 404、非当前目录直属 403「只能解压当前目录内的压缩包」、非 `.zip` 或文件夹伪装 `.zip` 400「只能批量解压 .zip 压缩包：…」、压缩包名无法生成合法文件夹 400；最多 50 个，第 51 个 413「一次最多批量解压 50 个压缩包」。
- **整批预检冲突 409**：任一目标文件夹（同名压缩包去掉 `.zip`）已在当前目录存在，或同批多个压缩包解压目标同名（如 `同名.zip` 与 `同名.ZIP`），整批 409「目标文件夹已存在或冲突，无法批量解压：…」（最多列 5 项 + 总数），不解压任何一项。
- **复用与回滚**：抽取 `unzipOne(baseDir, zf)` 返回 `UnzipOutcome`（单包预检/防 Zip Slip/重复条目/路径冲突/2000 条目 / 512 MB 上限/失败删除自身新建目录），单项 `/files/unzip` 与批量接口共用；批量逐项调用并记录已创建文件夹，任一项失败倒序 `deleteRec` 本批已创建目录后返回对应状态码与「<压缩包名>：<原因>」；成功 303 回当前目录并带 `?unzippedmany=1&n=<压缩包数>&files=<总文件数>`，横幅「✓ 已批量解压 Z 个压缩包（共 M 个文件）到各自同名文件夹」。
- **页面**：工具行「打包下载选中项（ZIP）」右侧新增青色「批量解压选中项」表单/按钮（`unzipBatchForm` / `unzipBatchBtn` / `unzipItems`），JS `submitUnzipBatch()` 校验勾选、confirm 说明任一项失败整批回滚、按钮禁用 3 秒恢复；页脚同步补充。
- **版本与验证**：`versionCode 344` / `3.5.52`；五号机安装真机验证 + 端到端 47 项断言（成功批量/重复项空行、已存在目标整批 409、同批同名冲突 409、坏包与恶意包整批回滚、单项回归、50/51 上限、未认证/越界/非 zip 等）。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3552.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.52/files-unzip-batch-select.png`、`files-unzip-batch-done.png`