# 3.5.67 共享文件夹视频字幕垂直位置调节：默认下方 / 较高 / 居中 / 顶部 · 实现规划

## 背景

LanPortal 视频预览已支持字幕选择、字号、颜色、背景、描边与 ±0.5 秒时间轴偏移，但字幕只能固定在画面底部。用户需要可调节字幕垂直位置（如顶部/居中），并像其他字幕样式一样全局记忆，刷新或切视频后保持。

## 方案

- **控件**：字幕调节栏 `#subTools` 在 `#subBg` 后新增 `<label>字幕位置 <select id="subPos" title="字幕垂直位置">`，选项 `80` 默认（下方，selected）、`65` 较高、`50` 居中、`10` 顶部；音频页与无字幕视频不渲染。
- **应用方式**：`applyOffset()` 对每条 cue 在原有时间轴偏移设置后设置 `c.line = parseFloat(subPos.value)`（浏览器 `VTTCue.line` 是数值型属性，数值即百分比；实测赋字符串 `'65%'` 会被忽略）。`change` 时立即调用并写入 `localStorage['agentos.sub.pos']`。
- **记忆与重试**：加载时 `restoreSel(subPos,KSP)` 恢复并应用；偏移非 0 或位置非默认 `80` 时启用原有 15×120ms 重试，以覆盖字幕轨 cue 异步加载；保持关闭再打开字幕与网页全屏下位置一致。
- **文案**：播放页字幕匹配提示、主提示与目录页页脚补充位置与记忆说明。
- **验证与发版**：`versionCode 359` / `3.5.67`，clean 离线构建，五号机安装并启动；`_test67.py` 53 项断言；Edge CDP 验证四档 `cue.line`、存储同步、刷新恢复顶部、显示开关、网页全屏/Esc 与音频页回归；截图两张；发版保留 v3.5.66 / v3.5.67 两版 APK。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3567.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.67/player-subtitle-position-default.png`、`player-subtitle-position-top.png`