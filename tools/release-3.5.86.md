# 3.5.86 发布记录（服务商店分类推荐与新模板）

- 版本：`versionCode 378` / `versionName 3.5.86`
- 构建：`gradlew.bat clean assembleDebug -I artifacts\_build3586.gradle --offline --console=plain`
- APK：`build-3586/app/outputs/apk/debug/app-debug.apk`，191,074,886 B，sha256 `892f96902a04fda1ce843daf48de604afbfa40e7330990fcd13589d22fddd328`
- 分卷：`artifacts/apk-parts-3.5.86/`：`apk-manifest.json` 662 B（sha256 `fa2708e3206cbdf3e437749c90680a310870145f93dcd47303e8675c537af00a`）、`apk.part0` 83,886,080 B（`fc80c817d5d188d6f859d0b820126a15bf250884106d23f7873a060057d07a58`）、`apk.part1` 83,886,080 B（`548a0e67fc5a63f1dfd142abc9f7e5dfcb086bf044dd7d4cd79f7bf9ea32cf7a`）、`apk.part2` 23,302,726 B（`a9b1deab6446e49a88c66ccf862a73e4f5b4cb0ab58e5c426baef07230bac481`）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5），安装 3.5.86 / 378 成功（lastUpdateTime `2026-12-23 00:16:27`），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.86 (378)`，21 个已登记服务 `running=true` 全部在跑
- 功能：服务商店 6 类用途筛选（带数量，与状态筛选、搜索叠加并联动计数）、推荐模板「★ 推荐」标记、26 个模板计数；新增 Adminer（8099）、IT-Tools（8100）、PrivateBin（8102）、phpSysInfo（8101）4 个模板
- 真机验证：商店选择「开发网站 4」后显示 `26 个模板 · 6 类 · 已装 4 · 在跑 4`，列表 Gitea / Caddy / Adminer（★ 推荐）/ IT-Tools（★ 推荐）；搜索 `privatebin` 命中 1 项 `★ 推荐 · :8102 · 需下 1 MB`；4 个新模板逐一安装并访问 HTTP 200：Adminer `<title>Login - Adminer</title>` 4.8.1（317,072 B）、IT-Tools `<title>IT Tools - Handy online tools for developers`（压缩包 4,071,978 B）、PrivateBin `<title>PrivateBin`（22,783 B）、phpSysInfo `<title>phpSysInfo 3.4.7`（bootstrap 页 18,938 B）
- 排障：IT-Tools 原 8090 与 legacy nginx 门户冲突改 8100；PrivateBin 原 8098 与多机协同管理接口 `PeerManager.HTTP_PORT` 冲突改 8102；移除不存在的 `php8.2-openssl`（openssl 内置于 php8.2-cli）；Adminer / IT-Tools / PrivateBin 首次安装出现一次空日志 apt 失败，界面「再试一次」保留缓存重试后全部 rc=0
- Gitee Release：`v3.5.86 服务商店分类推荐与新模板`，ID `1497038`，created_at `2026-12-23T00:28:36+08:00`
- 新附件：`apk-manifest.json` 4292385（662 B）、`apk.part0` 4292388（83,886,080 B）、`apk.part1` 4292389（83,886,080 B）、`apk.part2` 4292390（23,302,726 B）
- 清理旧附件：删除 v3.5.84（ID 1496609）的 4291012 / 4291052 / 4291057 / 4291061；保留 v3.5.85 与 v3.5.86
- 匿名下载校验：四附件大小与 sha256 与 manifest 一致，三卷合并 191,074,886 B、sha256 `892f96902a04fda1ce843daf48de604afbfa40e7330990fcd13589d22fddd328`；v3.5.85 附件保留
- 模板附件：尝试向 `tpl` Release 追加新模板文件时 `adminer-4.8.1-en.php` 被 Gitee 判为 `malicious file` 拒绝，未绕过；4 个新模板仍走 `preferGitee` 404 后 GitHub 镜像自动回退，真机已全部安装通过
- 截图：`artifacts/3.5.86/store-category.png`、`artifacts/3.5.86/privatebin-running.png`
- 测试清理：临时 cookie / 校验下载与调试脚本已清理；共享目录全程未写操作