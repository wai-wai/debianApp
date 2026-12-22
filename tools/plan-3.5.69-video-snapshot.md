# 3.5.69 共享文件夹视频截取当前帧保存 PNG · 实现规划

## 背景

LanPortal 视频预览已支持画面适配、画面亮度/对比度/饱和度调节与字幕样式，但用户无法把某个画面保存为图片。新增「截取画面」：按视频原始分辨率截取当前帧保存 PNG，并把当前画面滤镜一并写入，方便保存课件、字幕画面或截图分享。

## 方案

- **控件**：视频 `#picTools` 行「重置画面」后新增 `#snapBtn`「截取画面」（`btn ghost`，title「截取当前帧保存为 PNG（C）」）与行内提示 `#snapMsg`（`.snapmsg` 隐藏、`.snapmsg.show` 显示绿色结果）；音频页不渲染。
- **截帧**：`snapFrame()` 检查 `videoWidth`/`videoHeight`，未就绪提示「画面尚未就绪，请等待视频加载」；创建 `videoWidth × videoHeight` canvas，若视频已设置 `style.filter` 则设置 `ctx.filter` 一并套用，`drawImage` 当前帧；`canvas.toBlob('image/png')` 生成 PNG（不支持时 `toDataURL` 回退），临时 `<a download>` 下载并延迟释放 ObjectURL。
- **命名与提示**：文件名取 `data-rel` 文件名去扩展名 + `-秒数s.png`（保留 1 位小数）；成功后显示「已保存 文件名（宽×高）」，生成失败显示中文原因。
- **快捷键**：键盘 `C`/`c` 调用 `snapFrame()`，输入框/下拉/文本域与修饰键不拦截；音频页无按钮时忽略。
- **文案**：播放页主提示与目录页页脚补充截取当前帧及 C 键说明。
- **验证与发版**：`versionCode 361` / `3.5.69`，clean 离线构建，五号机安装启动；`_test69.py` 73 项断言；Edge CDP 验证实际下载 PNG 签名与 460×570 尺寸、滤镜前后内容差异、C 键 2.0 秒文件、网页全屏保持、音频页按 C 无副作用；截图两张；发版保留 v3.5.68 / v3.5.69 两版 APK。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3569.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.69/player-snapshot-default.png`、`player-snapshot-filtered.png`