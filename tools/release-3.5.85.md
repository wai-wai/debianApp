# 3.5.85 发布记录（最近播放历史单条删除）

- 版本：`versionCode 377` / `versionName 3.5.85`
- 构建：`gradlew.bat clean assembleDebug -I artifacts\_build3585.gradle --offline --console=plain`
- APK：`build-3585/app/outputs/apk/debug/app-debug.apk`，191,074,886 B，sha256 `ab73f0f276d7e2d3bb1577306e19c552314e3278bd03b5c1a0b5b0faf287848f`
- 分卷：`artifacts/apk-parts-3.5.85/`：`apk-manifest.json` 662 B（sha256 `a5dcbd076bc574332631ad0391735e60a95e0bd896d76e7e68607fefe17fde9b`）、`apk.part0` 83,886,080 B（`483f6a95683051fceffd847f12e2f7d20d4f8091456388bcd4f321289f2abbe5`）、`apk.part1` 83,886,080 B（`548a0e67fc5a63f1dfd142abc9f7e5dfcb086bf044dd7d4cd79f7bf9ea32cf7a`）、`apk.part2` 23,302,726 B（`a2192c502ce69e2bd7b359d9ffc2509e1760ffc9d496050dcdb4539c1c706535`）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5），安装 3.5.85 / 377 成功（lastUpdateTime 22:50:49），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.85 (377)`，`httpsAvailable=true`
- 验证：接口/HTML 断言 45/45；Edge 真实浏览器断言 54/54（删除按钮可见性与标题/aria、点击删非当前项、Enter/空格删当前项且不触发播放、空态与计数、删除当前项后播放暂停不写回、刷新恢复记录、历史项跳转、清空历史，以及分享链接/手动排序/时间跳转/A-B/收藏/字幕/快捷键面板回归）
- Gitee Release：`v3.5.85 最近播放历史单条删除`，ID `1496676`，created_at `2026-12-22T22:58:34+08:00`
- 新附件：`apk-manifest.json` 4291210（662 B）、`apk.part0` 4291212（83,886,080 B）、`apk.part1` 4291219（83,886,080 B）、`apk.part2` 4291220（23,302,726 B）
- 清理旧附件：删除 v3.5.83（ID 1496526）的 4290833 / 4290836 / 4290838 / 4290839；保留 v3.5.84 与 v3.5.85
- 匿名下载校验：四附件大小与 sha256 与 manifest 一致；三卷合并 191,074,886 B，sha256 `ab73f0f276d7e2d3bb1577306e19c552314e3278bd03b5c1a0b5b0faf287848f`；v3.5.84 manifest HTTP 200，v3.5.83 默认附件 HTTP 404
- 截图：`artifacts/3.5.85/history-delete-list.png`、`artifacts/3.5.85/history-delete-empty.png`
- 测试清理：演示目录 `演示85` 已删除，回收站清空，共享目录根目录恢复 3 项基线
