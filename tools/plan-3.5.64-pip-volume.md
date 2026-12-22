# 3.5.64 共享文件夹视频画中画与音量/静音记忆 · 实现规划

## 背景

LanPortal 视频预览在 3.5.63 补齐网页全屏与键盘快捷键后，仍缺少浏览器画中画（PiP）以及音量/静音控制，刷新后音量会回到默认。本轮补齐画中画入口与全局音量/静音记忆。

## 方案

- **画中画**：视频工具行在「网页全屏」后新增 `#pipBtn`「画中画」与行内提示 `#pipMsg`。JS 检测 `document.pictureInPictureEnabled` 与 `video.requestPictureInPicture`；不支持时按钮置灰 `btn ghost disabled` 并提示「当前浏览器不支持画中画」；支持时点击或 `P`/`p` 切换 PiP（`requestPictureInPicture()` / `exitPictureInPicture()`），监听 `enterpictureinpicture`、`leavepictureinpicture` 更新按钮「画中画」/「退出画中画」，失败显示「无法进入画中画：原因」。音频页不渲染。
- **音量/静音**：工具行新增 `#volRange`（0–1，步进 0.05）与 `#muteBtn`（标题「静音（M）」）。`localStorage['agentos.play.vol']`、`['agentos.play.muted']` 全局记忆；初始化恢复并同步控件；`volumechange` 实时写存储；滑块 `input` 立即改音量且 >0 自动取消静音；按钮或 `M`/`m` 切换静音；静音时 `↑/↓` 先取消静音再调 0.05；音频页共用。
- **文案**：播放页提示、目录页页脚补充画中画（P，浏览器支持时）、M 静音、音量与静音记忆说明。
- **验证与发版**：`versionCode 356` / `3.5.64`，clean 离线构建，五号机安装启动；`_test64.py` 79 项断言；Edge CDP 验证滑块 0.4、静音、刷新恢复、M 取消静音、静音后 ↑ 自动取消并到 0.45、滑块 0、点击画中画进入/退出、P 进入画中画；截图两张；发版流程同前（保留 v3.5.63 / v3.5.64 两版 APK）。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3564.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.64/player-pip-volume.png`、`player-volume-muted.png`