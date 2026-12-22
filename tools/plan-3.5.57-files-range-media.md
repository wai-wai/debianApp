# 3.5.57 共享文件夹下载 HTTP Range 断点续传与音视频在线播放预览 · 实现规划

## 背景

3.5.41 起 `/files/download` 与 `/files/...` 只支持整文件 200 传输，浏览器对音视频拖动进度需要 HTTP Range 206；3.5.33 的 `/files/preview` 仅支持图片，mp4 / wav 等音视频只能下载后用外部播放器打开。本轮把下载链路升级为支持 Range 分段读取，并扩展预览页支持浏览器内在线播放。

## 方案

- **统一 `sendFile` 支持 Range**：`/files/...`（`sendFile(out, method, f, rel, inline, range)`）与 `/files/download` 共用。所有响应带 `Accept-Ranges: bytes`；解析单段 `bytes=`：`start-end`（end 超界截到 size-1）、`start-`（到末尾）、`-suffix`（末尾 suffix 字节，超过 size 则全量）；成功返回 `206 Partial Content` + `Content-Range: bytes start-end/size` + 精确 `Content-Length`，用 `RandomAccessFile.seek(start)` 流式读取区间；越界起点、end<start、非法数字、空区间等返回 `416 Range Not Satisfiable` + `Content-Range: bytes */size` + 空正文；多段（含逗号）或非 bytes 单位忽略 Range 返回 200 全量；HEAD 对 200/206 只发头不写正文。
- **MIME 与内联**：`mediaMime` 映射 mp4/m4v→video/mp4、webm→video/webm、ogv→video/ogg、mp3→audio/mpeg、m4a→audio/mp4、wav→audio/wav、ogg/oga→audio/ogg、flac→audio/flac、aac→audio/aac；`inlineMime` 合并 imageMime 与 mediaMime；`?inline=1` 时图片/音视频均 `Content-Disposition: inline` 并返回正确 MIME，默认下载仍为 `application/octet-stream` + `attachment`。
- **预览页**：`handlePreview` 判断 imageMime / mediaMime：图片走原 `previewHtml`；视频输出 `<video id="mediaPlayer" class="pv" controls preload="metadata" playsinline src="...?inline=1">`；音频输出 `<audio id="mediaPlayer" class="aud" controls preload="metadata" src="...?inline=1">`；页面显示「视频预览/音频预览」标题、手机内路径、返回所在目录/内网服务台链接、文件名/大小/MIME、「下载原文件」按钮与 Range 分段加载说明；不支持的返回 415 并提示图片+音视频扩展名。
- **目录页入口**：目录列表检测 `mediaMime(name)`，音视频行显示 🎬/🎵 前缀与「播放」按钮（链接 `/files/preview?path=...`），图片保留缩略图与「预览」，其他仍 📄；页脚长说明补充音视频类型与 HTTP Range 206 说明。
- **版本与验证**：`versionCode 349` / `3.5.57`；clean 离线构建；五号机真机安装启动；Python `http.client` 对 HTTPS 8446 / HTTP 8086 写 89 项断言覆盖 HEAD/全量/7 种合法 Range/7 种 416/2 种忽略 Range/HEAD+Range/download/8086/mp4 与 wav inline 与 Range/预览页 HTML/415/目录页入口/清理基线；Edge 无头 CDP 真实浏览器打开真机 mp4 预览页，验证 metadata 加载、实际播放、seek 与网络 206；截图两张并裁剪；共享目录恢复基线。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3557.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.57/files-media-list.png`、`files-media-preview.png`