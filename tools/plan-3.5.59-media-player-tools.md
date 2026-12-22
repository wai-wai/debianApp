# 3.5.59 共享文件夹音视频播放器增强：倍速、续播、循环与从头播放 · 实现规划

## 背景

3.5.58 已在内网服务台共享文件夹的音视频预览页加入同目录播放列表、上一个/下一个与自动连播。本轮在播放器上继续补齐浏览器播放的常用能力：倍速、按文件记忆进度续播、单个循环与从头播放，同时保持 3.5.57 的 HTTP Range 分段加载与 3.5.58 的播放列表/自动连播不回归。

## 方案

- **倍速播放**：预览页操作栏新增 `<select id="playRate">` 六档选项（0.5× / 0.75× / 1× / 1.25× / 1.5× / 2×，默认 1×）；`change` 时同时设置 `media.defaultPlaybackRate` 与 `media.playbackRate`，并写入 `localStorage['agentos.play.rate']`；页面初始化时读取并应用，视频与音频页共用同一套逻辑。
- **按文件记忆进度与续播**：视频/音频元素增加 `data-rel="<相对路径>"`；进度键 `agentos.play.pos:<encodeURIComponent(rel)>`。`timeupdate` 每 1 秒最多保存一次，`pause` 与 `pagehide` 也保存；仅 `currentTime > 0.5` 且 `currentTime < duration - 0.5` 时保存；`loadedmetadata` 时若保存值 `>= 1` 且 `< duration - 0.8` 则定位到保存秒数，显示绿色提示条「已从上次播放位置 m:ss 继续」与「从头播放」按钮；回到 0 秒、自然播完或点击从头播放时删除进度键。
- **单个循环与从头播放**：操作栏新增复选框 `id="loopOne"`「单个循环」，状态写入 `localStorage['agentos.play.loop']`（`1`/`0`）并设置 `media.loop`；新增操作栏按钮 `id="replayBtn"` 与提示条按钮 `id="startOverBtn"`，点击后 `currentTime = 0`、删除进度键并隐藏提示条。`ended` 时先清除当前文件进度，再判断 `loop` 或自动连播复选框：开启单个循环则停留并从头重播；否则自动连播开启且存在 `nextLink` 时跳转下一项。
- **样式与文案**：补充 `.btn` 按钮、`select`、`.tools`、`.tip`/`.tip.show` 样式；操作栏分为两行（第一行保留上一个/下一个/下载原文件/自动连播，第二行放倍速、单个循环、从头播放）；页脚说明补充倍速、按文件续播、单个循环与从头播放。
- **版本与验证**：`versionCode 351` / `3.5.59`；clean 离线构建；五号机真机安装启动；`_test59.py` 24 项接口/HTML/脚本断言 + 提取内联脚本 `node --check`；Edge 无头真实浏览器 CDP 端到端验证倍速、进度保存、刷新续播提示、从头播放、单个循环不跳转、关闭循环自动跳到第二集、旧进度清除与三段媒体 206；截图两张并裁剪，清理 `演示59` 恢复共享目录基线。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3559.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.59/media-player-tools.png`、`media-resume-tip.png`