# 3.5.63 共享文件夹视频播放器网页全屏与键盘快捷键 · 发版记录

- 版本：`versionCode 355` / `versionName 3.5.63`
- 主提交：`a3e2d23 feat(3.5.63): 视频播放器网页全屏与键盘快捷键`，tag `v3.5.63`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3563.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 26s`（首轮 44s，修复全屏 CSS 误匹配播放列表卡片后复构建）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.63 成功，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.63 (355)`、`httpsAvailable=true`
- APK：`build-3563\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `710e05f257cb206973f2b27484cfc712065f668bddc8fd05b9d0da7c624cf774`
- 分卷（`artifacts/apk-parts-3.5.63/`）：
  - `apk-manifest.json` 662 B sha256 `fc899bf1ff847f1d5c9d22751bfa0875d90a24b34e53cedbaed59c25f90c3041`
  - `apk.part0` 83,886,080 B sha256 `f648943fce6b4c3664b3d5a3819ced9488a2f45527caeb3ae2643e7e2a5a1cd5`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `030d2be9c12422d15f1ecbce7011aaffe7de0e1662d04f6b13fd98b4c0773ba7`
- Gitee Release：`v3.5.63 共享文件夹视频播放器网页全屏与键盘快捷键`，创建时间 `2026-12-22T13:28:22+08:00`；附件 `apk-manifest.json`=4281025、`apk.part0`=4281028、`apk.part1`=4281034、`apk.part2`=4281037；上传前已删除 v3.5.61 旧附件 `4280170/4280173/4280177/4280178`；当前仓库保留 v3.5.62 与 v3.5.63 两版 APK
- 匿名下载校验：manifest http=200 len=662 sha 一致；part0/part1/part2 均 http=200 且长度、sha256 与 manifest 一致；v3.5.61 part0 为 404；v3.5.62 manifest 为 200
- 验证：`_test63.py` 32 项断言全过；Edge CDP 验证空格播放/暂停、↑/↓ 音量、←/→ 5 秒快退/快进、F 进入网页全屏（`#playerCard` fixed、视频 1000×900、播放列表隐藏、视口中心命中 `mediaPlayer`）、Esc 退出、`#fsBtn`/`#fsExit` 点击进入退出；截图 `artifacts/3.5.63/player-web-fullscreen-entry.png`（1000×1118，73,739 B）与 `player-web-fullscreen.png`（1000×900，48,808 B）
- 共享目录：演示目录与回收站已清理，根目录恢复基线 3 项