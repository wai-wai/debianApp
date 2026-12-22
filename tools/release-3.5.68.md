# 3.5.68 共享文件夹视频画面调节：亮度 / 对比度 / 饱和度与一键重置 · 发版记录

- 版本：`versionCode 360` / `versionName 3.5.68`
- 主提交：`c6e9a1d feat(3.5.68): 视频画面亮度对比度饱和度调节与重置`，tag `v3.5.68`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3568.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 42s`（39 tasks）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.68 成功（lastUpdateTime 14:43:42 → 15:58:30），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.68 (360)`、`httpsAvailable=true`
- APK：`build-3568\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `ca0f9b5ebfe7b0b233dec6761db5636606eff34f75d52bd18239032b62a63fff`
- 分卷（`artifacts/apk-parts-3.5.68/`）：
  - `apk-manifest.json` 662 B sha256 `b72b9f53daf7d6ad0227aad41852811c518105c24022016d752ce662c1b951a4`
  - `apk.part0` 83,886,080 B sha256 `672b38caca2dbe71aa0f63f8b5cdd0b54ff6671dc8bc25ba30357368f4c1fd36`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `f8eadb52530ed0a8abefef133b7affbaa45d840a674c508a4ec726b15bc30b81`
- Gitee Release：`v3.5.68 共享文件夹视频画面调节`，创建时间 `2026-12-22T16:17:20+08:00`；附件 `apk-manifest.json`=4284857、`apk.part0`=4284864、`apk.part1`=4284873、`apk.part2`=4284874；上传前已删除 v3.5.66 旧附件 `4282439/4282449/4282463/4282465`；当前仓库保留 v3.5.67 与 v3.5.68 两版 APK
- 匿名下载校验：manifest http=200 len=662 sha 一致；part0/part1/part2 均 http=200 且长度、sha256 与 manifest 一致；v3.5.66 part0 为 404；v3.5.67 manifest 与 part0 均为 200
- 验证：`_test68.py` 72 项断言全过；Edge CDP 验证初始三滑块 `1/1/1`、`filter` 空、`computed=none`、标签 `100%`；亮度 `1.3` → `brightness(1.3) contrast(1) saturate(1)`、标签 `130%/100%/100%`、存储同步；对比度 `1.2` 与饱和度 `1.5` → `brightness(1.3) contrast(1.2) saturate(1.5)`、标签 `130%/120%/150%`；刷新后滑块/滤镜/标签/存储全部恢复；网页全屏 `webfs=true` 下滤镜保持且 Esc 退出后仍保持；`cover` 下 `pv fit-cover` / `objectFit=cover` / 16:9 且滤镜保持；点击「重置画面」回 `1/1/1`、`filter` 空、`computed=none`、标签 `100%`、存储 `1/1/1`；二次设 `0.8/1.15/0.5` 刷新恢复标签 `80%/115%/50%` 后再重置；音频页无 `#picTools`/`#brightRange`/`#subTools`/`#fitSel`、class `aud`、`filter` 空、音量/静音可用、播放列表 2 项；截图 `artifacts/3.5.68/player-picture-default.png`（1000×1278，99,763 B）与 `player-picture-bright-saturate.png`（1000×1330，92,914 B）
- 共享目录：演示目录与回收站已清理，根目录恢复基线 3 项