# 3.5.60 共享文件夹视频同目录字幕自动匹配、SRT 转 WebVTT 与在线切换 · 实现规划

## 背景

3.5.57–3.5.59 已让共享文件夹的视频/音频支持在线播放、同目录播放列表、自动连播、倍速、续播与循环，但电影/课程视频常见的同名字幕文件（`.srt` / `.vtt`）还不能在播放器中显示。本轮为视频预览页补齐同目录字幕自动匹配、SRT 在线转 WebVTT、字幕开关与多字幕切换。

## 方案

- **字幕接口**：新增 `GET/HEAD /files/subtitle?path=<相对路径>`（Basic Auth，复用共享目录路径校验与回收站拦截）：仅接受 `.srt` / `.vtt`（大小写不敏感），其它 `.txt` 等返回 415；文件不存在 404；超过 5 MB 返回 413；空文件或无法解析返回 400。读取后按 BOM / 严格 UTF-8 / 回退 GBK 识别编码，兼容中文 GBK 字幕。
- **SRT → WebVTT**：已是 `WEBVTT` 的内容保留原有结构，仅给未指定 `line:` 的时间轴补 `line:80%` 避开底部控制条；SRT 按空行分块，去掉序号行，`HH:MM:SS,mmm --> HH:MM:SS,mmm` 转为点号毫秒格式（支持可选小时与 1–3 位毫秒补零），保留 `align:` 等附加设置并自动补 `line:80%`，输出标准 `WEBVTT\n\n...`。响应 `Content-Type: text/vtt; charset=utf-8`、`Content-Disposition: inline`、`X-Content-Type-Options: nosniff`、`Cache-Control: no-store`；HEAD 返回 200 无正文且 `Content-Length` 正确。
- **同目录字幕匹配**：视频预览页扫描视频所在目录，匹配 `视频同名.srt/.vtt` 以及 `视频同名.语言.srt/.vtt`（如 `movie.zh.srt`、`movie.en.vtt`）；跳过隐藏文件与非字幕扩展；排序为完全同名优先、`.vtt` 优先、名称升序。标签：完全同名显示「字幕」，带语言后缀显示「字幕 · en」；标签重名时追加扩展名区分。音频页不匹配字幕，字幕文件不进入同目录播放列表。
- **播放页字幕控件**：`<video>` 内按匹配结果输出 `<track kind="subtitles" label="..." srclang="zh" src="/files/subtitle?path=..." default>`（仅首条带 `default`）；工具行新增「字幕 `<select id="subSel">`」与「显示字幕」复选框（`id="subOn"`，默认勾选），提示区显示匹配到的字幕文件名；脚本 `applySub()` 按选中项与开关设置 `video.textTracks[i].mode` 为 `showing` 或 `disabled`；CSS 增加 `video::cue` 黑底白字加粗样式提升可读性；页面提示与目录页页脚补充字幕说明。
- **版本与验证**：`versionCode 352` / `3.5.60`；clean 离线构建；五号机真机安装启动；`_test60.py` 49 项接口/HTML/脚本断言；Edge 无头真实浏览器 CDP 验证双字幕轨道加载、中文字幕显示、关闭字幕、重新开启并切换英文字幕、媒体 206 与字幕 200 `text/vtt`；截图两张并裁剪，清理演示目录恢复基线。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3560.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.60/media-subtitles.png`、`media-subtitles-en.png`