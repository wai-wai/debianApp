# 3.5.75 播放器睡眠定时关闭（15 / 30 / 60 / 90 分钟，到点自动暂停） · 发版记录

- 版本：`versionCode 367` / `versionName 3.5.75`
- 主提交：`2fdae08 feat(3.5.75): 播放器新增睡眠定时关闭`，tag `v3.5.75`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3575.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 37s`（39 actionable tasks，26 executed / 12 from cache / 1 up-to-date）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.75 成功（lastUpdateTime 19:17:06 → 19:33:49），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.75 (367)`、`httpsAvailable=true`
- APK：`build-3575\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `5369a0317d262690b77b9ba0fb3b42f6a58ee8fa56bb585c3c1d5f396c9c24f5`
- 分卷（`artifacts/apk-parts-3.5.75/`）：
  - `apk-manifest.json` 662 B sha256 `d86e0ff1756afc96f68542480cbe761e39447f36945018fcb24c364d2665e703`
  - `apk.part0` 83,886,080 B sha256 `68c06bce79e77d480a2a9d8fefbbe39530d2c41adba96abb2388f3fd7129ee11`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `efde205e56dbae28c4e433e0c4c887fcef314e86c9b74b052508d7131870fbb5`
- Gitee Release：`v3.5.75 播放器睡眠定时关闭`，创建时间 `2026-12-22T19:38:42+08:00`；附件 `apk-manifest.json`=4288357、`apk.part0`=4288364、`apk.part1`=4288375、`apk.part2`=4288376；上传前已删除 v3.5.73 旧附件 `4287872/4287878/4287881/4287882`（v3.5.73 Release 现存 0 附件）；当前仓库保留 v3.5.74（4288128/4288132/4288140/4288141）与 v3.5.75 两版 APK
- 匿名下载校验：v3.5.75 manifest/part0/part1/part2 均 http=200 且长度、sha256 与本地/清单一致；v3.5.74 manifest/part0 200 且 sha256 与本地一致；v3.5.73 manifest/part0 均为 404
- 验证：`_test75.py` 35 项断言全过（四页定时下拉与默认值、15/30/60/90 选项、提示节点与样式、存储键、tick/start/clear 函数、到点暂停与提示、刷新恢复与下拉恢复、关闭清除、autoplay 守卫、跨页过期标记、快捷键面板 13/12/8 回归）；Edge CDP 打开真机 `演示75` 与 `演示75单` 33 项断言全过：初始关闭且无存储；选择 15 分钟写入截止时间并显示「定时关闭：剩余 15:00/14:5x」；刷新恢复下拉 15 与倒计时；手动关闭清除存储与隐藏提示；短截止时间到点自动暂停、下拉回 0、提示「已到定时时间，已自动暂停」并清除存储；过期存储下访问 `02-无字幕视频.mp4&autoplay=1` 保持暂停且清理存储；音频页选择 30 分钟、刷新保持、关闭清除；单文件页控件正常；截图 `artifacts/3.5.75/player-sleep-video.png`（974×760，55,561 B）与 `player-sleep-audio.png`（974×760，98,734 B）
- 共享目录：演示75、演示75单 已删除并清空回收站，根目录恢复基线 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`），回收站为空