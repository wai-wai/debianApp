# 3.5.73 播放器播放模式：顺序播放 / 列表循环 / 单曲循环（L 切换） · 发版记录

- 版本：`versionCode 365` / `versionName 3.5.73`
- 主提交：`9974a82 feat(3.5.73): 播放器新增播放模式与 L 快捷键`，tag `v3.5.73`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3573.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 36s`（39 tasks，26 executed / 12 from cache）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.73 成功（lastUpdateTime 18:33:46 → 18:50:40），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.73 (365)`、`httpsAvailable=true`
- APK：`build-3573\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `4752a59d582495b04086d515e06f1099446aa29038f4a71fcbfceaf0872f3c0d`
- 分卷（`artifacts/apk-parts-3.5.73/`）：
  - `apk-manifest.json` 662 B sha256 `82731dc5aed1532fcae1c526a6592e0289d54d1967b3722462aa630e2195ba9a`
  - `apk.part0` 83,886,080 B sha256 `25e0541aca3e38f648be1a66527b8cf138882e2fb3f9e870ef06175a8482a8e6`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `357c438e2fa735ed6fd5d0140b8674b7ec4ef0cd7786fbc59ed242980900ee01`
- Gitee Release：`v3.5.73 播放器播放模式与 L 快捷键`，创建时间 `2026-12-22T18:58:20+08:00`；附件 `apk-manifest.json`=4287872、`apk.part0`=4287878、`apk.part1`=4287881、`apk.part2`=4287882；上传前已删除 v3.5.71 旧附件 `4287518/4287525/4287543/4287545`；当前仓库保留 v3.5.72 与 v3.5.73 两版 APK
- 匿名下载校验：v3.5.73 manifest/part0/part1/part2 均 http=200 且长度、sha256 与 manifest 一致；v3.5.72 manifest/part0 200 且 sha256 一致；v3.5.71 manifest/part0 均为 404
- 验证：`_test73.py` 29 项断言全过；Edge CDP 打开 `演示73`（01 有字幕视频、02 无字幕视频、03 音频）48 项断言全过：默认 seq / `p.loop=false` / autoNext=true；快捷键面板 13 项含 L 行并截图；按 L 依次 list→one→seq 且 `p.loop` 与 localStorage 同步；刷新保持 list/one；list 下取消 autoNext 回退 seq，再选 list 自动勾选 autoNext；旧键 `agentos.play.loop=1` 迁移 one；one 合成 ended 不跳转；seq 最后一项 ended 停留；list 最后一项 ended 跳回 `01-演示视频.mp4&autoplay=1`；无字幕视频 12 项含 L 无 V 且中间项 list 正常下一项；音频页 8 项含 L 无视频专属键，list 最后一项同样回绕 01；截图 `artifacts/3.5.73/player-mode-list.png`（974×760，75,515 B）与 `player-mode-audio.png`（974×760，102,399 B）
- 共享目录：演示73 已移入回收站并清空，根目录恢复基线 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`），回收站为空