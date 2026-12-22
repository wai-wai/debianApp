# 3.5.69 共享文件夹视频截取当前帧保存 PNG · 发版记录

- 版本：`versionCode 361` / `versionName 3.5.69`
- 主提交：`a285904 feat(3.5.69): 视频截取当前帧保存PNG并套用画面滤镜`，tag `v3.5.69`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3569.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 34s`（39 tasks）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.69 成功（lastUpdateTime 15:58:30 → 17:12:12），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.69 (361)`、`httpsAvailable=true`
- APK：`build-3569\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `a9d7ab9b858555aa4035b93bdd3775bd40c46ed07262293288c3231163aa11a9`
- 分卷（`artifacts/apk-parts-3.5.69/`）：
  - `apk-manifest.json` 662 B sha256 `7030f8f56b49441371c57da4a8976c27d0145095fb70d6020dcea2609573e974`
  - `apk.part0` 83,886,080 B sha256 `a95cf94998d6c5b6f1c87124611db59c8e80e6b042f70a1081e80a5c9f061d52`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `fdaee77f098659214f6e47cb5d91f30754bb9b7c9fdb663421ff5a34fb736629`
- Gitee Release：`v3.5.69 共享文件夹视频截取当前帧保存 PNG`，创建时间 `2026-12-22T17:36:53+08:00`；附件 `apk-manifest.json`=4286420、`apk.part0`=4286425、`apk.part1`=4286430、`apk.part2`=4286432；上传前已删除 v3.5.67 旧附件 `4283794/4283811/4283817/4283819`；当前仓库保留 v3.5.68 与 v3.5.69 两版 APK
- 匿名下载校验：manifest http=200 len=662 sha 一致；part0/part1/part2 均 http=200 且长度、sha256 与 manifest 一致；v3.5.67 part0 为 404；v3.5.68 manifest 与 part0 均为 200
- 验证：`_test69.py` 73 项断言全过；Edge CDP 打开 `演示69/01-演示视频.mp4`（460×570，3.033s）定位 1.0 秒点击「截取画面」→ 提示「已保存 01-演示视频-1.0s.png（460×570）」，下载目录实际生成该文件（PNG 签名 `89504e470d0a1a0a`、460×570、31,067 B）；设置亮度 130% / 对比度 120% / 饱和度 150% 后再截取，仍为 460×570 PNG 且大小 32,282 B（内容不同，滤镜被写入截图）；定位 2.0 秒按键盘 C 生成 `01-演示视频-2.0s.png`（460×570，26,877 B）且提示同步；网页全屏 `webfs=true` 下滤镜与截图按钮保持；音频页无 `#snapBtn`/`#snapMsg`/`#picTools`、class 为 `aud`、`filter` 空、音量/静音可用、播放列表 2 项，按 C 不产生文件且无异常；截图 `artifacts/3.5.69/player-snapshot-default.png`（1000×1315，106,079 B）与 `player-snapshot-filtered.png`（1000×1315，104,037 B）
- 共享目录：演示目录与回收站已清理，根目录恢复基线 3 项