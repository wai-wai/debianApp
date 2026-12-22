# 3.5.61 共享文件夹视频字幕同步增强：字号四档与时间轴偏移 · 实现规划

## 背景

3.5.60 已支持同目录 `.srt/.vtt` 自动匹配与多字幕切换，但用户无法调整字幕大小，遇到字幕时间轴与视频不同步（封装提前/延迟）也无法修正。本轮在视频预览页为匹配字幕增加字号与时间轴偏移调节，并按浏览器/视频记忆。

## 方案

- **调节栏**：仅当视频存在匹配字幕时，在工具行下方输出 `div.bar.tools.subbar#subTools`。`label 字幕字号` + `<select id="subSize">` 四档：小 `16`、中 `19`（默认选中）、大 `24`、特大 `30`；`span.muted 字幕偏移` + `button#subEarlier`（`-0.5s`）+ `span#subOffText`（初始 `0.0s`）+ `button#subLater`（`+0.5s`）+ `button#subReset`（`归零`）。样式 `.subbar` 用虚线上边线与工具行分隔，`.obtn` 复用浅色圆角按钮，`#subOffText` 固定宽度、蓝色加粗。
- **字号**：`localStorage['agentos.sub.size']` 全局记忆（默认 19）；`applyCueSize()` 动态创建或更新 `<style id="cueStyle">` 为 `video::cue{font-size:<px>px}`；字号变化立即生效并写入存储，刷新读取恢复。
- **时间轴偏移**：`localStorage['agentos.sub.offset:'+encodeURIComponent(rel)]` 按视频记忆，`subOff` 读取时超 ±30 归零；`fmtOff(v)` 输出 `0.0s`/`+1.0s`/`-1.0s`；`WeakMap cueBase` 保存每条 cue 原始起止；`applyOffset()` 遍历 `p.textTracks` 的 cues，设置 `startTime=Math.max(0, b.s+subOff)`、`endTime=Math.max(ns+0.05, b.e+subOff)`；`changeOff(d)` 限幅 ±30、保留 0.1 精度、写存储、更新文本并立即应用；`归零` 调用 `changeOff(-subOff)`。
- **加载时机**：`<track>` 元素监听 `load` 应用偏移；`applySub()` 末尾调用 `applyOffset()`；字幕开关变化后 80ms、下拉切换后 120ms 再应用；保存偏移非 0 时每 120ms 重试最多 15 次，兼容缓存命中的轨道加载完成晚于脚本执行的情况。无字幕视频/音频不输出调节栏 DOM。
- **文案**：`subHint` 追加「字号与时间轴偏移会按当前视频记在本机浏览器」；主提示追加「并支持字幕字号四档与 ±0.5 秒时间轴偏移调节」；目录页页脚补充字号四档与 ±0.5s 步进/±30s/归零说明。
- **版本与验证**：`versionCode 353` / `3.5.61`；clean 离线构建；五号机安装启动；`_test61.py` 30 项断言；Edge CDP 验证字号、正负偏移、归零、刷新持久化、切换英文字幕；两张截图；清理演示目录恢复基线。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3561.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.61/media-sub-offset.png`、`media-sub-early.png`