# 3.5.58 共享文件夹音视频同目录播放列表与自动连播 · 实现规划

## 背景

3.5.57 已让 `/files/preview` 支持单个视频/音频在线播放与 HTTP Range 拖动，但一个目录里有多个音视频时只能返回目录逐个打开；本轮在预览页内加入同目录播放列表、上一个/下一个切换与播完自动连播。

## 方案

- **同目录扫描**：`mediaPreviewHtml` 通过 `f.getParentFile().listFiles()` 收集直属普通文件，仅保留 `mediaMime(name) != null` 的音视频，跳过 `.` 开头隐藏文件、图片、文本与子目录；按 `String.compareToIgnoreCase` 升序排序；`curIdx` 定位当前文件名；列表最多 100 项，超过时以当前项为中心截取并提示「仅显示第 x–y 项，同目录共 N 个音视频」。
- **链接与按钮**：新增 `mediaPreviewUrl(rel, autoplay)` → `/files/preview?path=<urlEnc>&autoplay=1`；首项禁用「← 上一个」（`prevDisabled`），末项禁用「下一个 →」（`nextDisabled`），否则输出带 `id="prevLink"`/`id="nextLink"` 的链接；同时保留「下载原文件」。
- **播放列表 UI**：卡片头部「同目录播放列表」+「共 N 个音视频 · 当前第 x / N 个」；当前项为 `<div class="pl-item current" data-media="current">` 带「正在播放」徽标，其余项为带 🎬/🎵 图标、文件名、大小与 `autoplay=1` 的链接；页面自适应宽度。
- **自动连播**：复选框 `id="autoNext"` 默认勾选；`change` 与初始化读写 `localStorage['agentos.play.autoNext']`（`1`/`0`）；`mediaPlayer` 的 `ended` 事件在开关开启且 `nextLink` 存在时执行 `location.href = n.getAttribute('href')`，关闭时停留在当前页；页面地址含 `autoplay=1` 时加载后调用 `p.play()` 并吞掉浏览器自动播放限制异常。
- **版本与验证**：`versionCode 350` / `3.5.58`；clean 离线构建；五号机真机安装启动；`_test58.py` 48 项接口/HTML/脚本断言 + Edge 无头真实浏览器 CDP 验证：关闭连播播完不跳、开启后自动跳到第二集并实际自动播放、点击播放列表切到 wav 音频页、网络事件确认 206；截图两张并裁剪；清理演示目录恢复基线。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3558.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.58/media-playlist.png`、`media-autoplay-next.png`