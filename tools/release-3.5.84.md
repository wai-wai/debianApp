# 3.5.84 发布记录（播放位置分享链接）

- 版本：`versionCode 376` / `versionName 3.5.84`
- 构建：`gradlew.bat clean assembleDebug -I artifacts\_build3584.gradle --offline --console=plain`
- APK：`build-3584/app/outputs/apk/debug/app-debug.apk`，191,074,886 B，sha256 `166c0417031e34f0d6f7e0961c0527b517d8099efadea056425ae8c185b15603`
- 分卷：`artifacts/apk-parts-3.5.84/`：`apk-manifest.json` 662 B、`apk.part0` 83,886,080 B、`apk.part1` 83,886,080 B、`apk.part2` 23,302,726 B
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5），安装 3.5.84 / 376 成功（lastUpdateTime 22:35:26），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.84 (376)`，`httpsAvailable=true`
- 验证：接口/HTML 断言 45/45；Edge 真实浏览器断言 56/56（含分享链接、t 解析与优先级、清理 URL、音频页、回退、回归）
- Gitee Release：`v3.5.84 播放位置分享链接（复制当前时间链接 / 打开自动定位）`，ID `1496609`，created_at `2026-12-22T22:44:53+08:00`
- 新附件：`apk-manifest.json` 4291012（662 B）、`apk.part0` 4291052（83,886,080 B）、`apk.part1` 4291057（83,886,080 B）、`apk.part2` 4291061（23,302,726 B）
- 清理旧附件：删除 v3.5.82（ID 1496416）的 4290537 / 4290540 / 4290549 / 4290551；保留 v3.5.83 与 v3.5.84
- 匿名下载校验：四附件大小与 sha256 与 manifest 一致；三卷合并 191,074,886 B，sha256 `166c0417031e34f0d6f7e0961c0527b517d8099efadea056425ae8c185b15603`；v3.5.83 manifest HTTP 200，v3.5.82 默认附件 HTTP 404
- 截图：`artifacts/3.5.84/share-link-copied.png`、`artifacts/3.5.84/share-link-opened.png`
- 测试清理：演示目录 `演示84` 已删除，回收站清空，共享目录根目录恢复 3 项基线
