# 3.5.56 共享文件夹分片上传断点续传与暂停/继续 · 实现规划

## 背景

3.5.55 的分片上传在遇到网络异常时通过 `POST /files/upload-abort` 取消旧会话并换新标识从头重传，1 GB 大文件在 Wi-Fi 抖动或响应丢失时会丢弃已传数百 MB；同时上传途中无法暂停。本轮补齐服务端断点查询与前端按断点续传/暂停继续。

## 方案

- **接口**：`GET /files/upload-status?upload=<标识>` → `handleUploadStatus`（需 Basic Auth，置于 `/files/` 通用 GET 路由之前）。标识不合法 400；临时目录/part/meta 缺失、只剩其一、元数据损坏或参数越界、received ≥ totalSize 时清理残留并返回 `{"ok":true,"exists":false,"received":0}`；正常返回 `exists=true, received, totalSize, total, name`；顺带 `pruneStaleUploads` 清理超过 24 小时临时文件。
- **前端断点续传**：`retryOrFail(reason)` 在最多 3 次连续失败内先查状态：`received>0 && received<f.size && received%CH===0` 时把 `idx` 对齐为 `received/CH`，提示已恢复百分比并继续下一片；`exists=true` 但为空/异常则 `abortSession` 后换新 `uid` 重开；`exists=false` 直接换新 `uid` 从第 1 片开始。成功传完一片后 `attempts=0`。确定性 4xx 继续直接失败提示。
- **暂停/继续**：表单新增 `chunkPause` 按钮（初始禁用，上传中可用）；点击暂停仅置 `paused=true`，等待在途分片完成（不 `abort` XHR，避免服务端半截请求），完成后 `showPaused()` 显示已上传百分比与大小并改按钮为「继续上传」；点击继续时若当前无在途请求则从下一片 `send()`，若仍在途则只恢复状态继续。完成/失败后按钮禁用。
- **版本与验证**：`versionCode 348` / `3.5.56`；clean 离线构建；五号机真机 + 接口/页面/`node --check` 28 项断言 + Node 模拟 DOM/XHR 对真机接口前端仿真（17 MB 5 片：暂停/继续 + 第 3 片响应丢失后跳过续传）+ Edge CDP 真实浏览器暂停、继续、完成录屏式截图；共享目录基线恢复。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3556.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.56/files-chunk-paused.png`、`files-chunk-resumed-done.png`
