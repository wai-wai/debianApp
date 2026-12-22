# 3.5.72 播放器快捷键扩展：上一集 / 下一集（[ / ]）与字幕开关（V） · 发版记录

- 版本：`versionCode 364` / `versionName 3.5.72`
- 主提交：`45babd8 feat(3.5.72): 播放器新增上下集与字幕开关快捷键`，tag `v3.5.72`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3572.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 31s`（39 tasks）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.72 成功（lastUpdateTime 18:21:09 → 18:33:46），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.72 (364)`、`httpsAvailable=true`
- APK：`build-3572\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `7c5e5e26997b4ff415ae5c6e2eaa6748d6c62b9afd6744e1f4daf64bd5eee265`
- 分卷（`artifacts/apk-parts-3.5.72/`）：
  - `apk-manifest.json` 662 B sha256 `41051b90a83c480fba4e13a78f1e69d71a2248072d3ba0a3809fc51cd9f75c37`
  - `apk.part0` 83,886,080 B sha256 `56ca073c21faab877d73711942860f818786d8cec1e7b657c1de4855649a6028`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `985f61bdf819c4d94acdd4cb032c6be0565107049819e0f522d4c11b48e1408c`
- Gitee Release：`v3.5.72 播放器上下集与字幕开关快捷键`，创建时间 `2026-12-22T18:38:53+08:00`；附件 `apk-manifest.json`=4287443、`apk.part0`=4287445、`apk.part1`=4287448、`apk.part2`=4287449
- 附件修复：发版脚本误删了 v3.5.71 的 4 个原始附件，已通过 Release 编辑接口重新上传并挂回 v3.5.71（新附件 `apk-manifest.json`=4287518、`apk.part0`=4287525、`apk.part1`=4287543、`apk.part2`=4287545）；随后删除 v3.5.70 旧附件 `4286991/4286999/4287005/4287007`；当前仓库保留 v3.5.71 与 v3.5.72 两版 APK
- 匿名下载校验：v3.5.71 与 v3.5.72 的 manifest/part0/part1/part2 均 http=200 且长度、sha256 与各自 manifest 一致；v3.5.70 manifest/part0 均为 404
- 验证：`_test72.py` 45 项断言全过；Edge CDP 打开 `演示72`（01 有字幕视频、02 无字幕视频、03 音频）：02 按 V 无变化（无 `subOn`，面板 11 行无 V）；按 `[` 跳到 `01-演示视频.mp4&autoplay=1`（`paused=false`、`subOn=true`、`subMode=showing`，面板 12 行含 V）；按 V 后 `subOn=false`、`subMode=disabled`，再按 V 恢复 `subOn=true`、`showing`；按 `]` 到 02（11 行）、再按 `]` 到 03 音频（7 行，`hasNext=false`），音频按 V 无变化；音频按 `[` 回 02、再按 `[` 回 01，首项再按 `[` 停留不动；视频 12 行与音频 7 行面板截图正常；截图 `artifacts/3.5.72/player-keys-nav-video.png`（974×760，65,056 B）与 `player-keys-nav-audio.png`（974×760，90,552 B）
- 共享目录：演示目录与回收站已清理，根目录恢复基线 3 项