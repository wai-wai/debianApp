# 3.5.64 共享文件夹视频画中画与音量/静音记忆 · 发版记录

- 版本：`versionCode 356` / `versionName 3.5.64`
- 主提交：`bbf5807 feat(3.5.64): 视频播放器画中画与音量静音记忆`，tag `v3.5.64`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3564.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 38s`（39 tasks）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.64 成功，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.64 (356)`、`httpsAvailable=true`
- APK：`build-3564\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `d48311e6faff9e31e697c8d416257873f6f154972a6c7a13044496d97ea6192b`
- 分卷（`artifacts/apk-parts-3.5.64/`）：
  - `apk-manifest.json` 662 B sha256 `0e29c43131740720b2921010213c782be344474a011d3c42f5274ae38797a2c1`
  - `apk.part0` 83,886,080 B sha256 `5e92c990cbd2bfb5d02fdf4dfa930f6acacf527617dee2f5c6934da741beca9e`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `947e3d6bc50100baa00fe762db832aa0a502d1d4c12dfb9607c79228ab350131`
- Gitee Release：`v3.5.64 共享文件夹视频画中画与音量/静音记忆`，创建时间 `2026-12-22T13:40:51+08:00`；附件 `apk-manifest.json`=4281310、`apk.part0`=4281315、`apk.part1`=4281321、`apk.part2`=4281322；上传前已删除 v3.5.62 旧附件 `4280591/4280593/4280595/4280596`；当前仓库保留 v3.5.63 与 v3.5.64 两版 APK
- 匿名下载校验：manifest http=200 len=662 sha 一致；part0/part1/part2 均 http=200 且长度、sha256 与 manifest 一致；v3.5.62 part0 为 404；v3.5.63 manifest 为 200
- 验证：`_test64.py` 79 项断言全过；Edge CDP 验证滑块 0.4 保存、点击静音后滑块保持 0.4/按钮「取消静音」、刷新后恢复、M 取消静音、静音时按 ↑ 自动取消并到 0.45、滑块 0、点击画中画进入（按钮「退出画中画」、`pictureInPictureElement` 为视频）/退出恢复、按 P 再次进入画中画；截图 `artifacts/3.5.64/player-pip-volume.png`（1000×1139，84,555 B）与 `player-volume-muted.png`（1000×1221，81,484 B）
- 共享目录：演示目录与回收站已清理，根目录恢复基线 3 项