# 3.5.71 播放器快捷键帮助面板 · 发版记录

- 版本：`versionCode 363` / `versionName 3.5.71`
- 主提交：`1b380bd feat(3.5.71): 播放器快捷键帮助面板`，tag `v3.5.71`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3571.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 30s`（39 tasks）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.71 成功（lastUpdateTime 18:00:43 → 18:21:09），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.71 (363)`、`httpsAvailable=true`
- APK：`build-3571\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `d56ea668ff9cc22b96220ea9670ceb824f6c32237b0fd1fdb2275e69b2f2b695`
- 分卷（`artifacts/apk-parts-3.5.71/`）：
  - `apk-manifest.json` 662 B sha256 `ff90af7442702bf4e7ecdbcc24e30bc1079fa88ff829134f64e600666d1c3c37`
  - `apk.part0` 83,886,080 B sha256 `3ff8a40c3fe8471367848b20b030a7b143cdeae8fbfb809de2d80b25ede02fec`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `335cf5e026fa7e315ec9b2f511cdbbcc4034feb33b00223c8675b98660a30fe8`
- Gitee Release：`v3.5.71 播放器快捷键帮助面板`，创建时间 `2026-12-22T18:25:33+08:00`；附件 `apk-manifest.json`=4287263、`apk.part0`=4287272、`apk.part1`=4287282、`apk.part2`=4287283；上传前已删除 v3.5.69 旧附件 `4286420/4286425/4286430/4286432`；当前仓库保留 v3.5.70 与 v3.5.71 两版 APK
- 匿名下载校验：manifest/part0/part1/part2 均 http=200 且长度、sha256 与 manifest 一致；v3.5.69 part0 为 404；v3.5.70 manifest 与分段 part0 可访问
- 验证：`_test71.py` 67 项断言全过；Edge CDP 打开 `演示71/01-演示视频.mp4`：初始面板 `display:none`、`aria-expanded=false`、10 个键帽；点击「快捷键」后 `keys-mask show`、`display:flex`、`aria-expanded=true`，面板打开时按空格 `paused` 仍为 `true`；按 `?` 关闭、再按打开；点击「关闭」与点击遮罩均关闭；进入网页全屏（`webfs=true`）后按 `?` 打开面板、`#keysPanel` 可见并覆盖视口，第一次 Esc 只关面板且 `webfs=true`，第二次 Esc 退出全屏；正常状态空格恢复播放（`paused=false`）；音频页 `paused=true`、6 个键帽（空格、← / →、↑ / ↓、M、?、Esc）、无 `#fsBtn`/`#snapBtn`，点击按钮打开后按 `?` 关闭；截图 `artifacts/3.5.71/player-keys-default.png`（1000×1346，104,185 B）与 `player-keys-panel.png`（974×760，62,130 B）
- 共享目录：演示目录与回收站已清理，根目录恢复基线 3 项