# 3.5.66 共享文件夹视频画面适配切换：完整显示 / 裁剪铺满 / 拉伸铺满 · 实现规划

## 背景

LanPortal 视频预览已具备倍速、字幕、网页全屏、画中画、音量记忆等能力，但画面只能按默认方式显示。新增「完整显示 / 裁剪铺满 / 拉伸铺满」三档画面适配并记忆选择，网页全屏下同样生效。

## 方案

- **控件**：视频工具行在画中画后新增 `#fitSel`（picture 画面适配）：`contain` 完整显示（默认）、`cover` 裁剪铺满、`fill` 拉伸铺满；音频页不渲染。
- **样式**：`.pv.fit-cover{aspect-ratio:16/9;height:auto;object-fit:cover}`、`.pv.fit-fill{aspect-ratio:16/9;height:auto;object-fit:fill}`；`body.webfs .pbox .pv.fit-cover{object-fit:cover}` 与 `fill` 同步覆盖全屏。
- **脚本**：`applyFit()` 根据下拉值在视频上切换 `fit-cover` / `fit-fill` 类；变化时写 `localStorage['agentos.play.fit']`，加载时恢复并应用；`A`/`a` 在 `contain → cover → fill → contain` 循环并保存。
- **文案**：播放页主提示与目录页页脚补充画面适配与 A 键说明。
- **验证与发版**：`versionCode 358` / `3.5.66`，clean 离线构建，五号机安装启动；`_test66.py` 54 项断言；Edge CDP 验证三模式类名/16:9 框/object-fit、刷新持久化、A 键循环、网页全屏 cover 保持与 Esc 退出、音频页回归；截图两张；发版保留 v3.5.65 / v3.5.66 两版 APK。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3566.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.66/player-fit-contain.png`、`player-fit-cover.png`