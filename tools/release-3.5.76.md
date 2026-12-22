# 3.5.76 播放列表排序（名称 / 大小 / 修改时间，升降序）并同步上一集下一集与顺序 / 列表循环 · 发版记录

- 版本：`versionCode 368` / `versionName 3.5.76`
- 主提交：`b73f3f1 feat(3.5.76): 播放列表排序并同步上下集与连播顺序`，tag `v3.5.76`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3576.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 43s`（39 actionable tasks，26 executed / 12 from cache / 1 up-to-date）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.76 成功（lastUpdateTime 19:33:49 → 19:46:55），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.76 (368)`、`httpsAvailable=true`
- APK：`build-3576\app\outputs\apk\debug\app-debug.apk`，191,074,886 B，sha256 `3bc5cb1730848613c2245e7bff4bbed920b96e1ee1a36ef9382861a61c1fcf65`
- 分卷（`artifacts/apk-parts-3.5.76/`）：
  - `apk-manifest.json` 662 B sha256 `a1d6cba89ff03bfd4beb20f87a39b1f6fb325b55e9254578beaa183f452685eb`
  - `apk.part0` 83,886,080 B sha256 `7c037087f5627c343098405dea319c80dfdb2bf63b5dca17c99b42ddea378fb4`
  - `apk.part1` 83,886,080 B sha256 `548a0e67fc5a63f1dfd142abc9f7e5dfcb086bf044dd7d4cd79f7bf9ea32cf7a`
  - `apk.part2` 23,302,726 B sha256 `965c3fdc93f0757b50d764365e51673b654ab8c736a425906585726e93b09a50`
- Gitee Release：`v3.5.76 播放列表排序与播放顺序联动`，创建时间 `2026-12-22T19:51:24+08:00`；附件 `apk-manifest.json`=4288538、`apk.part0`=4288540、`apk.part1`=4288543、`apk.part2`=4288545；上传前已删除 v3.5.74 旧附件 `4288128/4288132/4288140/4288141`（v3.5.74 Release 现存 0 附件）；当前仓库保留 v3.5.75（4288357/4288364/4288375/4288376）与 v3.5.76 两版 APK
- 匿名下载校验：v3.5.76 manifest/part0/part1/part2 均 http=200 且长度、sha256 与本地/清单一致；v3.5.75 manifest/part0 200 且 sha256 与本地一致；v3.5.74 manifest/part0 均为 404
- 验证：`_test76.py` 41 项断言全过（四页排序下拉与六选项、默认名称升序、`data-name/size/mtime/url` 完整、`#plList` 与 `#navBox`、KPS 存储键、排序/导航函数、排序回调与刷新恢复、ended 使用 `navHref(1)`、列表循环使用排序后首项、旧 `n` 直引移除、提示文案、筛选/定时/播放模式/键帽 13-12-8 回归）；Edge CDP 打开真机 `演示76`（01 有字幕视频、02 无字幕视频、03 音频）与 `演示76单` 34 项断言全过：默认名称升序与按钮状态；名称降序 DOM 03→02→01、保存、当前 01 下一项禁用/上一项 02；键盘 `[` 到 02 且上一项 03/下一项 01；刷新保持；顺序模式 02 ended 到排序后 01；列表循环 01 ended 回绕 03；大小升序 03→01→02、下一项 01；大小降序 01→02→03；时间降序/升序单调；名称降序下筛选仅音频显示 03 且 DOM 顺序保持、清除恢复 3 项；键盘 `]` 从 02 到 01；单文件 1 项且上下禁用、列表循环留原页、定时控件回归；截图 `artifacts/3.5.76/playlist-sort-video.png`（974×760，118,828 B）与 `playlist-sort-audio.png`（974×760，100,274 B）
- 共享目录：演示76、演示76单 已删除并清空回收站，根目录恢复基线 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`），回收站为空