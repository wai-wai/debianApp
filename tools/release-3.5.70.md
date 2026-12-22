# 3.5.70 共享文件夹播放列表按文件名搜索与按类型筛选 · 发版记录

- 版本：`versionCode 362` / `versionName 3.5.70`
- 主提交：`cd546d4 feat(3.5.70): 播放列表按文件名搜索与按类型筛选`，tag `v3.5.70`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3570.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 30s`
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.70 成功（lastUpdateTime 17:12:12 → 18:00:43），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.70 (362)`、`httpsAvailable=true`
- APK：`build-3570\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `80bc004cadfa99a6c2827fa165d1e2b40cff58bd3a5a9a04d4404b99721cf3e8`
- 分卷（`artifacts/apk-parts-3.5.70/`）：
  - `apk-manifest.json` 662 B sha256 `4006b0c451c7d77350f74361e68a74db904f4f106de42dc8d59ec0517235c342`
  - `apk.part0` 83,886,080 B sha256 `1e42f6447c39b88123f1e7e66783a9d0abd11695668a886a7b7a9d38d501f731`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `7feb344b5b44e81cd3c53d619b6588065120871f587c3536e2d601cf44078365`
- Gitee Release：`v3.5.70 共享文件夹播放列表搜索与类型筛选`，创建时间 `2026-12-22T18:07:28+08:00`；附件 `apk-manifest.json`=4286991、`apk.part0`=4286999、`apk.part1`=4287005、`apk.part2`=4287007；上传前已删除 v3.5.68 旧附件 `4284857/4284864/4284873/4284874`；当前仓库保留 v3.5.69 与 v3.5.70 两版 APK
- 匿名下载校验：manifest http=200 len=662 sha 一致；part0/part1/part2 均 http=200 且长度、sha256 与 manifest 一致；v3.5.68 part0 为 404；v3.5.69 manifest 正常重定向、part0 分段请求 200
- 验证：`_test70.py` 81 项断言全过；Edge CDP 打开 `演示70/01-演示视频.mp4`（同目录 2 MP4 + 2 WAV）：初始 4 项全显示「共 4 项」；搜索 `democlip` 不区分大小写命中 `04-DemoClip.mp4`「显示 1 / 4 项」；搜索不存在词显示空状态与「显示 0 / 4 项」；清除恢复 4 项；类型「仅音频」命中 2 个 WAV；再加 `音频2` 命中 `03-演示音频2.wav`，切回全部类型仍命中 1 项；「仅视频」+ `01` 命中 `01-演示视频.mp4`、再搜不存在词显示空状态；清除后当前项恢复显示；视频页截帧/画面调节/字幕/音量控件正常、网页全屏 `webfs=true` 正常、Esc 退出；音频页筛选可用（搜索 `03` 命中 1 项），且无截帧/画面调节/字幕/画幅/画中画控件；截图 `artifacts/3.5.70/player-playlist-default.png`（1000×1429，105,769 B）与 `player-playlist-filtered.png`（1000×1346，100,306 B）
- 共享目录：演示目录与回收站已清理，根目录恢复基线 3 项