# 3.5.55 共享文件夹大文件分片上传 · 实现规划

## 背景

普通批量上传受整批请求体限制（单文件 32 MB / 整批 64 MB），大文件（视频、备份包、镜像）无法通过内网服务台上传到手机共享文件夹。本轮新增分片上传：每片 4 MB、单文件最大 1 GB、最多 512 片，逐片上传并显示进度，失败自动清理/重试，上传完成后原子落盘到目标目录。

## 方案

- **接口**：`POST /files/upload-chunk`（原始 `application/octet-stream` 分片，query：`dir/upload/index/total/offset/totalSize/name`）返回 JSON `{"ok":true,...}`；`POST /files/upload-abort`（表单 `upload`）幂等取消上传会话。
- **校验**：未认证 401；`Content-Length` ≤0 411、>8 MB 413（先按上限排空请求体避免 RST）；`upload` 匹配 `[a-z0-9]{12,48}`；`dir` 回收站/越界 403、不存在或非目录 404；空名 400 并做安全净化；`total` 1..512、`totalSize` >0 且 ≤1 GB、`index` 0..total-1、`offset` ≥0；首片 `offset=0`，已有会话 409；后续分片要求会话存在、元数据完整、参数一致、`offset` 等于已接收长度，否则对应 409/400 并清理。末片累计必须等于 `totalSize`；超过声明大小立即取消。
- **落盘与隐藏目录**：临时文件位于共享目录下 `.agentos-uploads/<upload>.part` + `.meta`（四行：目录 Base64URL、净化文件名、总片数、总大小）；成功 `renameTo` 到目标目录，重名编号 `base-i.ext`（i=1..999），失败清理临时文件；`pruneStaleUploads` 清理超过 24 小时的遗留临时文件。`.agentos-uploads` 在目录列表、收集目录下拉中排除；`handleFiles`/`handleDownload`/`handleDelete`/`handleZipInfo` 等对其中路径统一 403「路径不允许」。
- **页面**：上传卡片普通上传下方新增 `.chunkup` 区块：`chunkForm`、`chunkFile`、隐藏 `chunkDir`、绿色按钮「分片上传大文件」、说明「单文件最大 1 GB · 每片 4 MB · 逐片上传并显示进度 · 保存在 …」；进度条 `chunkBar` 与文字 `chunkMsg`。`submitChunked()` 切片逐个上传，展示「正在上传 文件名（大小）· 百分比 · 分片 x / y」，完成后显示「✓ 上传完成：最终文件名，正在刷新目录…」并跳回目录 `?up=1`；网络异常/超时/5xx/409 自动 abort 旧会话后换新标识从头重传，最多 2 次；400/403/404/411/413 直接提示服务端错误。
- **版本与验证**：`versionCode 347` / `3.5.55`；clean 离线构建；五号机真机验证 + HTTPS/HTTP 72 项断言（页面元素、权限与参数校验、分片 >8 MB 413、会话冲突与偏移、真实 8.9 MB 三片上传下载 sha256 一致、重名编号、危险文件名净化、末片不一致/超大小取消、abort 幂等与标识复用、1 GB 与 512 片边界、隐藏目录防护、HTTP 8086、基线恢复）。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3555.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.55/files-chunk-entry.png`、`files-chunk-done.png`
