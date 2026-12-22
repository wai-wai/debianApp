# 3.5.77 视频播放器逐帧步进（上一帧 / 下一帧，1/30 秒） · 发版记录

- 版本：`versionCode 369` / `versionName 3.5.77`
- 主提交：`408b61c feat(3.5.77): 视频播放器新增逐帧步进`，tag `v3.5.77`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3577.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 40s`（39 actionable tasks，26 executed / 12 from cache / 1 up-to-date）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.77 成功（lastUpdateTime 19:46:55 → 19:57:26），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.77 (369)`、`httpsAvailable=true`
- APK：`build-3577\app\outputs\apk\debug\app-debug.apk`，191,074,886 B，sha256 `fa8d2ea5c400515f4091c42f86f604164e2f52bb8464702c7786107fd8a81214`
- 分卷（`artifacts/apk-parts-3.5.77/`）：
  - `apk-manifest.json` 662 B sha256 `520aa69cc70f0fad9f0b808fd54f35533b7429169afc2be4e7a1d121b0d32592`
  - `apk.part0` 83,886,080 B sha256 `b85308208fdd7e94793bdee204348e688a17218070e648e94fe68b1e04458266`
  - `apk.part1` 83,886,080 B sha256 `548a0e67fc5a63f1dfd142abc9f7e5dfcb086bf044dd7d4cd79f7bf9ea32cf7a`
  - `apk.part2` 23,302,726 B sha256 `03d1236db2f986b8034e70a1dd25a1d03da1c8a45ec1e7a0744237eee17a7d61`
- Gitee Release：`v3.5.77 视频播放器逐帧步进`，创建时间 `2026-12-22T20:01:13+08:00`；附件 `apk-manifest.json`=4288679、`apk.part0`=4288683、`apk.part1`=4288690、`apk.part2`=4288694；上传前已删除 v3.5.75 旧附件 `4288357/4288364/4288375/4288376`（v3.5.75 Release 现存 0 附件）；当前仓库保留 v3.5.76（4288538/4288540/4288543/4288545）与 v3.5.77 两版 APK
- 匿名下载校验：v3.5.77 manifest/part0/part1/part2 均 http=200 且长度、sha256 与本地/清单一致；v3.5.76 manifest/part0 200 且 sha256 与本地一致；v3.5.75 manifest/part0 均为 404
- 验证：`_test77.py` 39 项断言全过（视频/无字幕视频/音频/单文件页按钮与提示显隐、标题与样式、`setFrameInfo`/`stepFrame`/暂停/1/30/夹取/设置 currentTime/点击监听/seeked 同步/键盘分支、快捷键面板 14-13-8 项与逐帧行、提示文案、排序/定时/播放模式/截帧/画面适配回归）；Edge CDP 打开真机 `演示77` 19 项断言全过：视频页 `.` 从 0.50 前进到约 0.533 并暂停、`,` 回到 0.50；按钮点击前进/后退一致；起点 `,` 夹取 0、结尾 `.` 夹取 duration；播放中按 `.` 自动暂停；`seeked` 后提示显示 `当前帧 0.50s`；面板 14 项含逐帧行；音频页无帧按钮、`,`/`.` 不改进度、面板 8 项且无逐帧行、排序与定时控件回归；截图 `artifacts/3.5.77/player-frame-step.png`（974×760，60,249 B）与 `player-frame-keys.png`（974×760，80,871 B）
- 共享目录：演示77、演示77单 已删除并清空回收站，根目录恢复基线 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`），回收站为空