# 3.5.65 共享文件夹视频字幕样式设置：颜色、背景与描边 · 实现规划

## 背景

LanPortal 视频预览已支持多格式字幕、字号四档与时间轴偏移，但字幕只能显示固定白字半透明黑底。本轮补充字幕颜色、背景与描边设置，并沿用本机浏览器偏好记忆。

## 方案

- **控件**：字幕调节栏 `#subTools` 在字号后依次新增 `#subColor`（白/黄/青/绿）、`#subBg`（半透明黑/纯黑/深蓝灰/无背景）与 `#subOutline` 复选框（默认不勾选），之后保留偏移控件。
- **样式**：`applyCueSize()` 扩展为统一样式应用：按颜色映射 `#ffffff/#ffe14d/#7cf7ff/#9cff8a`、背景映射 `rgba(0,0,0,.72)/rgba(0,0,0,.94)/rgba(15,23,42,.82)/transparent`、描边 `0 0 3px #000,1px 1px 2px #000` 或 `none`，整体重写 `#cueStyle` 的 `video::cue{font-size;color;background-color;text-shadow}`。
- **记忆**：`agentos.sub.color` / `agentos.sub.bg` / `agentos.sub.outline`，`restoreSel` 恢复下拉选中项，描边按 `'1'` 勾选，加载末尾调用 `applyCueSize()`。
- **文案**：字幕匹配提示、播放页主提示、目录页页脚补充颜色/背景/描边及记忆说明。
- **验证与发版**：`versionCode 357` / `3.5.65`，clean 离线构建，五号机安装启动；`_test65.py` 64 项断言；Edge CDP 验证初始样式、4 色 4 背景映射、描边开关与存储、黄色+纯黑+描边刷新恢复、音频页回归；截图两张；发版保留 v3.5.64 / v3.5.65 两版 APK。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3565.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.65/player-subtitle-style-controls.png`、`player-subtitle-yellow-outline.png`