# 3.5.68 共享文件夹视频画面调节：亮度 / 对比度 / 饱和度与一键重置 · 实现规划

## 背景

LanPortal 视频预览已具备倍速、字幕样式与位置、网页全屏、画中画、音量记忆、画面适配等能力，但遇到偏暗、发灰或色彩偏淡的视频时无法在播放页直接校正。新增亮度、对比度、饱和度调节并全局记忆，同时提供一键重置。

## 方案

- **控件**：视频工具行下方新增 `#picTools`（`bar tools pictool`）：`画面调节` + 亮度 `#brightRange`（0.5–1.5 step 0.05，值 1）、对比度 `#contrastRange`（同范围）、饱和度 `#saturateRange`（0–2 step 0.05，值 1），每项右侧 `#brightVal` / `#contrastVal` / `#saturateVal` 显示百分比，末尾「重置画面」`#picReset`；音频页不渲染。
- **应用方式**：`applyPic()` 读取三滑块值，构造 `brightness(b) contrast(c) saturate(s)` 写入 `p.style.filter`；三项均为默认 1 时清空滤镜；同步刷新百分比标签。CSS 新增 `.pict{width:86px;vertical-align:middle}` 与 `.pval{display:inline-block;min-width:38px;text-align:right;font-size:12px;color:#475569}`。
- **记忆**：存储键 `agentos.play.bright` / `agentos.play.contrast` / `agentos.play.saturate`，加载时读取并夹取到合法范围后回填并应用；`input` 事件即时应用并保存；重置按钮恢复三项为 1 并保存。
- **文案**：播放页主提示与目录页页脚补充画面亮度/对比度/饱和度调节及记忆说明。
- **验证与发版**：`versionCode 360` / `3.5.68`，clean 离线构建，五号机安装并启动；`_test68.py` 72 项断言；Edge CDP 验证三滑块即时滤镜/标签/存储、刷新恢复、网页全屏/Esc、裁剪铺满下保持、重置、二次调节恢复、音频页回归；截图两张；发版保留 v3.5.67 / v3.5.68 两版 APK。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3568.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.68/player-picture-default.png`、`player-picture-bright-saturate.png`