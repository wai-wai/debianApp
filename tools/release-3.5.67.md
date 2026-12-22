# 3.5.67 共享文件夹视频字幕垂直位置调节：默认下方 / 较高 / 居中 / 顶部 · 发版记录

- 版本：`versionCode 359` / `versionName 3.5.67`
- 主提交：`1d11af9 feat(3.5.67): 视频字幕垂直位置调节默认下方较高居中顶部`，tag `v3.5.67`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3567.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 22s`（39 tasks，最终修正 `cue.line` 赋值后重新 clean 构建）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.67 成功，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.67 (359)`、`httpsAvailable=true`；初次构建安装后真机/浏览器回归发现 `cue.line` 赋值字符串 `'65%'` 被浏览器忽略，改为数值赋值并重新构建安装（lastUpdateTime 14:41:08 → 14:43:42）
- APK：`build-3567\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `64d0e7c7be51f2979687653a553dc5b82eec1ad866f6aca4a2b1c520cd7a5528`
- 分卷（`artifacts/apk-parts-3.5.67/`）：
  - `apk-manifest.json` 662 B sha256 `d54004a3692630427d44fb5f600eadbfcc1381ccd2ce97666c28728fa486e3ef`
  - `apk.part0` 83,886,080 B sha256 `2fe381694b07bb1158758b66da040482bff0ea65daf40bf2e3db182088af297f`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `3f294980a75d6f5b520939062e1c358c8d68ac4e8ff1da8cd042a29a4051ff1d`
- Gitee Release：`v3.5.67 共享文件夹视频字幕垂直位置调节`，创建时间 `2026-12-22T15:33:41+08:00`；附件 `apk-manifest.json`=4283794、`apk.part0`=4283811、`apk.part1`=4283817、`apk.part2`=4283819；上传前已删除 v3.5.65 旧附件 `4281551/4281555/4281559/4281560`；当前仓库保留 v3.5.66 与 v3.5.67 两版 APK
- 匿名下载校验：manifest http=200 len=662 sha 一致；part0/part1/part2 均 http=200 且长度、sha256 与 manifest 一致；v3.5.65 part0 为 404；v3.5.66 manifest 与 part0 均为 200
- 验证：`_test67.py` 53 项断言全过；Edge CDP 验证初始 `subPos=80`/`cue.line=80`、依次选择 `65/50/10/80/65` 后 `cue.line` 同步为对应数值且存储同步、设 `10` 刷新后 `subPos=10`/`cue.line=10`/存储 `10`、关闭再打开显示字幕后 `cue.line=10`、网页全屏 `webfs=true` 下 `cue.line=10` 且 Esc 退出后仍为 `10`、音频页无 `#subPos`/`#subTools`/`#fitSel` 且 class 为 `aud`、音量/静音可用、播放列表 2 项；截图 `artifacts/3.5.67/player-subtitle-position-default.png`（1000×1223，94,248 B）与 `player-subtitle-position-top.png`（1000×1275，89,601 B）
- 共享目录：演示目录与回收站已清理，根目录恢复基线 3 项