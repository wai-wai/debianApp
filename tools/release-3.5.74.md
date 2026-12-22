# 3.5.74 播放器新增随机播放模式（L 四档循环切换） · 发版记录

- 版本：`versionCode 366` / `versionName 3.5.74`
- 主提交：`23201d9 feat(3.5.74): 播放器新增随机播放模式`，tag `v3.5.74`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3574.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 32s`（39 tasks，26 executed / 12 from cache）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.74 成功（lastUpdateTime 18:50:40 → 19:17:06），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.74 (366)`、`httpsAvailable=true`
- APK：`build-3574\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `38e0b1223e7e5ee4943422063deccf0afd6f9e8ee4b10c3a30f8248d07b96fe4`
- 分卷（`artifacts/apk-parts-3.5.74/`）：
  - `apk-manifest.json` 662 B sha256 `7454d33d53d84b083bbabbd32bd9f455d7a63a98837af173fa086c8c51255c6`
  - `apk.part0` 83,886,080 B sha256 `2f54dd519069a10b5775917befc620a6f4319d5314dd8eab7efeeefefa58aea1`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `3476080b2c5b30245b2e4916a3cd7ece412c63384c2512266be9d77558b06c68`
- Gitee Release：`v3.5.74 播放器随机播放模式`，创建时间 `2026-12-22T19:21:19+08:00`；附件 `apk-manifest.json`=4288128、`apk.part0`=4288132、`apk.part1`=4288140、`apk.part2`=4288141；上传前已删除 v3.5.72 旧附件 `4287443/4287445/4287448/4287449`（v3.5.72 Release 现存 0 附件）；当前仓库保留 v3.5.73（4287872/4287878/4287881/4287882）与 v3.5.74 两版 APK
- 匿名下载校验：v3.5.74 manifest/part0/part1/part2 均 http=200 且长度、sha256 与 manifest 一致；v3.5.73 manifest/part0 200 且 sha256 与本地一致；v3.5.72 manifest/part0 均为 404
- 验证：`_test74.py` 30 项断言全过（三页 shuffle 选项、`needAuto` 列表/随机自动连播联动、随机池 ended 分支、L 四档说明、提示、键帽 13/12/8、视频专属键约束）；Edge CDP 打开 `演示74`（01 有字幕视频、02 无字幕视频、03 音频）与 `演示74单`（唯一音频）41 项断言全过：默认 seq 且 `p.loop=false` / autoNext=true；四档顺序 seq→list→one→shuffle；选 shuffle 自动勾选 autoNext 并持久化；L 四档循环且仅 one 时 `p.loop=true`；取消 autoNext 从 shuffle 回退 seq；刷新保持 shuffle；固定 `Math.random` 验证 02→01、01→03、03→01 随机跳转均带 `autoplay=1`；单文件目录 ended 留原页且 `currentTime<0.95`、模式仍为 shuffle；seq 末项停留、one 不跳转、list 末项回绕 01 回归通过；音频页 8 项面板（含 L 四档说明、无视频专属键）；截图 `artifacts/3.5.74/player-mode-shuffle.png`（974×760，76,364 B）与 `player-mode-shuffle-audio.png`（974×760，104,534 B）
- 共享目录：演示74、演示74单 已删除并清空回收站，根目录恢复基线 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`），回收站为空