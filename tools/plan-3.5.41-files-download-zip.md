# 3.5.41 共享文件夹单文件下载与目录 ZIP 打包下载

## 背景
- 3.5.28~3.5.33 的电脑端共享文件夹已支持浏览、批量上传、图片预览、重命名、删除、新建文件夹与在线编辑；点文件名虽然会以附件返回，但页面上没有明确的「下载」入口，文件夹更是只能逐个文件点开，无法整包带走。
- 本轮新增统一下载路由 `/files/download?path=<相对路径>`：文件直接下载，文件夹在手机端打包为 ZIP 后整包下载；目录页为每个文件增加「下载」、每个文件夹增加「打包 ZIP」，底部增加「打包下载当前目录（ZIP）」。

## 设计
- **路由与安全**：新增 `GET/HEAD /files/download`（Basic Auth 保护，路由在通用 `/files/` 之前）；`path` 缺失返回 400，经 `safeResolve` 拒绝 `..`、`.`、NUL 与越界规范路径（403），不存在返回 404；文件沿用 `sendFile(..., inline=false)` 输出 `attachment`，中文文件名使用 RFC 5987 `filename*`。
- **目录打包**：`handleDownload` 对目录创建临时 ZIP 文件（`File.createTempFile("agentos-zip-", ".zip")`，发送后 `finally` 删除），`zipAddDir` 递归写入：
  - ZIP 顶层目录使用文件夹原名（根目录为 `share/`），UTF-8 文件名（`ZipOutputStream` + `StandardCharsets.UTF_8`），保留目录与文件修改时间。
  - 用 `getCanonicalPath()` 校验每个子项仍在源目录下，跳过越界符号链接；用规范路径集合避免目录环。
  - 上限：总大小 512 MB、条目 5000 个，超出返回 413 并给出中文提示；空目录也会写入目录条目，保证可解压。
  - 响应 `Content-Type: application/zip`、`Content-Length`、`Content-Disposition: attachment; filename="download.zip"; filename*=UTF-8''<原名>.zip`、`X-Content-Type-Options: nosniff`、`Cache-Control: no-store`；HEAD 只返回响应头。
- **目录页入口**：文件行新增「下载」，文件夹行新增「打包 ZIP」，工具行新增「📦 打包下载当前目录（ZIP）」，页脚说明下载与打包上限；在线编辑、预览、上传、新建、重命名、删除保持不变。

## 验证计划
- 五号机 `2020ba9a` 安装 3.5.41 / 333，`/api/status` 返回 3.5.41 (333)。
- `/files/` 200，含 1 个「下载」、2 个「打包 ZIP」、1 个「打包下载当前目录（ZIP）」。
- 单文件 `测试文件 3.5.28.txt`：`/files/download` 200、40 B，sha256 与手机原文件一致，响应为 `application/octet-stream` + `attachment` + UTF-8 文件名。
- 目录 `配置示例`：200、`application/zip`，Python `zipfile` 校验条目 `配置示例/`、`配置示例/启动说明.txt`，内容可读、`testzip()` 为 None。
- 根目录 `path=`：200，ZIP 含 `share/` 及全部 3 个文件 / 子目录。
- HEAD 返回 200 且带 ZIP `Content-Length`；缺失 path 400、`../etc` 403、不存在 404、未认证 401、HTTP 8086 200。
- 截图：`artifacts/3.5.41/files-download.png`（桌面宽 1000）、`artifacts/3.5.41/files-download-mobile.png`（420 宽）。
- 发版：清理旧版 v3.5.39 APK 附件，保留最近两版 v3.5.40 / v3.5.41；分卷上传 Gitee `v3.5.41`，匿名下载校验，回填 README/roadmap/app-update/release。