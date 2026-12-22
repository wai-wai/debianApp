# 3.5.62 共享文件夹视频 ASS / SSA 外挂字幕兼容并在线转 WebVTT · 实现规划

## 背景

3.5.60–3.5.61 已支持同目录 `.srt/.vtt` 自动匹配、WebVTT 转换、多字幕切换、字号与时间轴偏移；但常见中文字幕包多为 `.ass/.ssa`，此前被 415 拒绝且不会出现在字幕下拉中。本轮扩展字幕接口与匹配排序，在线提取 ASS/SSA 对白转 WebVTT，复用现有 `<track>` 与字号/偏移能力。

## 方案

- **类型扩展**：`isSubtitleFile` 增加 `.ass` / `.ssa`（大小写不敏感），`/files/subtitle`、`matchedSubtitles`、`subHint`、目录页页脚与提示同步放行与说明；415/400 文案更新为支持 SRT / WebVTT / ASS / SSA。编码继续使用 `decodeSubtitle`（BOM 优先，严格 UTF-8 失败回退 GBK）。
- **ASS/SSA 检测**：`subtitleToVtt` 在 WEBVTT 分支与 SRT 分支之间识别 `[Events]` 段或 `Dialogue:` 行，进入 `assToVtt`。
- **解析与转换**：
  - 只在 `[Events]` 段内处理；`Format:` 给出字段顺序（缺省标准 10 字段），兼容自定义列顺序与旧版 SSA `Marked` 格式；`splitAssFields` 按字段数拆分，最后一个 `Text` 字段保留逗号。
  - `assTime` 把 `H:MM:SS.cc` / 毫秒分数统一为 WebVTT `HH:MM:SS.mmm`，分/秒 >59 或格式错误跳过；`Comment:` 与 `;` 注释行跳过。
  - `assText`：命中 `{\p1..}` 绘图事件整行丢弃；其他 `{\...}` 样式覆盖标签移除；`\N`/`\n` 转换行、`\h` 转空格；对 `& < >` 做 HTML 转义；空文本跳过；每 cue 默认补 `line:80%`。
  - 无有效对白返回 null → 400。
- **匹配与排序**：扩展名优先级 VTT(0) < SRT(1) < ASS/SSA(2)，完全同名优先、同级别按名称升序；标签重名按实际扩展名追加 `(ass)`/`(ssa)`。
- **验证与发版**：`versionCode 354` / `3.5.62`；clean 离线构建；五号机安装启动；`_test62.py` 30 项断言；Edge CDP 用 `演示62/01-演示视频.ass` + `01-演示视频.en.srt` 验证默认 ASS 轨中文显示、`\N`/`\h` 多行文本、切换 en SRT、字幕接口 200 `text/vtt`；截图两张、清理演示目录；发版与文档回填按既有流程。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3562.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.62/media-ass-subtitle.png`、`media-ass-en.png`