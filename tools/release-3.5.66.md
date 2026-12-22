# 3.5.66 共享文件夹视频画面适配切换：完整显示 / 裁剪铺满 / 拉伸铺满 · 发版记录

- 版本：`versionCode 358` / `versionName 3.5.66`
- 主提交：`e57ff3c feat(3.5.66): 视频画面适配完整显示裁剪铺满与拉伸铺满`，tag `v3.5.66`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3566.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 48s`（39 tasks）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.66 成功，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.66 (358)`、`httpsAvailable=true`
- APK：`build-3566\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `2807d0d317caabf715a94541ad923ca25bed1fc747a8e511f820d8f073772593`
- 分卷（`artifacts/apk-parts-3.5.66/`）：
  - `apk-manifest.json` 662 B sha256 `237f7c86e8f58f0fa3eca458588824f7a93fa246a74c88715a2615951059af76`
  - `apk.part0` 83,886,080 B sha256 `28121ba6f0233339c2ad205cf7c92f60a1553a34f7e68bea23a9dc642e739faa`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `7ff21fb05973c2180eb039fc51f00d9e0f113cc0564d5c363b616c9475ef65ed`
- Gitee Release：`v3.5.66 共享文件夹视频画面适配切换`，创建时间 `2026-12-22T14:33:37+08:00`；附件 `apk-manifest.json`=4282439、`apk.part0`=4282449、`apk.part1`=4282463、`apk.part2`=4282465；上传前已删除 v3.5.64 旧附件 `4281310/4281315/4281321/4281322`；当前仓库保留 v3.5.65 与 v3.5.66 两版 APK
- 匿名下载校验：manifest http=200 len=662 sha 一致；part0/part1/part2 均 http=200 且长度、sha256 与 manifest 一致；v3.5.64 part0 为 404；v3.5.65 manifest 为 200
- 验证：`_test66.py` 54 项断言全过；Edge CDP 验证初始 `contain`（class `pv`、895×534、`objectFit=contain`、`aspectRatio=auto`）、`cover`（`pv fit-cover`、895×504、`objectFit=cover`、`aspectRatio=16 / 9`、存储 `cover`）、`fill`（`pv fit-fill`、895×504、`objectFit=fill`、存储 `fill`）、切回 `contain` 恢复原尺寸、刷新后恢复 `cover`、A 键 `cover→fill→contain→cover`、`cover` 下网页全屏 `objectFit=cover` 且 Esc 退出后仍 `cover`、音频页无 `#fitSel` 且回归正常；截图 `artifacts/3.5.66/player-fit-contain.png`（1000×1187，92,202 B）与 `player-fit-cover.png`（1000×1217，108,902 B）
- 共享目录：演示目录与回收站已清理，根目录恢复基线 3 项