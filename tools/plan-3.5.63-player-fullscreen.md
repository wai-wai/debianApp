# 3.5.63 共享文件夹视频播放器网页全屏与键盘快捷键 · 实现规划

## 背景

LanPortal 共享文件夹视频预览已具备播放列表、自动连播、倍速/续播/循环、HTTP Range 与多格式字幕（SRT/VTT/ASS/SSA）及字号/偏移。桌面浏览器下还缺少沉浸式全屏和常用播放器键盘操作，本轮补齐网页全屏（CSS 铺满视口，不依赖浏览器原生全屏 API）与空格/方向键/F/Esc 快捷键。

## 方案

- **结构**：视频页首个卡片加 `id="playerCard"`（与 `.card.playlist` 区分）；`<video>` 与 `#fsExit` 包在 `div#playerBox.pbox`；工具行在「从头播放」后增加 `#fsBtn`「网页全屏」；`#fsExit` 默认隐藏。
- **样式**：`body.webfs` 黑底禁滚；`.wrap>*` 隐藏；`#playerCard` `position:fixed;inset:0;z-index:9999` 且只显示 `#playerBox`；视频 `100vw×100vh;object-fit:contain;border-radius:0`；`#fsExit` 固定右上角。退出时移除 `webfs` 恢复原样。
- **脚本**：`fsOn/setFs/toggleFs` 切换 `body.webfs` 与按钮文案；`#fsBtn`/`#fsExit` 点击绑定；`document keydown` 处理空格（播放/暂停）、`ArrowLeft/Right`（±5s，夹取 0/duration）、`ArrowUp/Down`（±0.05 音量，夹取 0–1）、`f/F`（有全屏按钮时切换）、`Escape`（全屏时退出）；忽略 Ctrl/Meta/Alt 与 INPUT/SELECT/TEXTAREA 焦点。音频页不渲染 `#fsBtn`/`#fsExit`/`#playerBox`，但保留播放快捷键。
- **文案**：播放页提示与目录页页脚补充网页全屏与快捷键说明。
- **验证与发版**：`versionCode 355` / `3.5.63`；clean 离线构建；五号机安装启动；`_test63.py` 32 项断言；Edge CDP 验证空格播放/暂停、音量、快进/快退、F 全屏（视口中心命中 video、播放列表隐藏、视频 1000×900）、Esc 退出、按钮进入退出；截图两张；发版流程同前。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3563.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.63/player-web-fullscreen-entry.png`、`player-web-fullscreen.png`