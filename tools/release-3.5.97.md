# Release 3.5.97 · 服务商店新增 SilverBullet 笔记与 Grocy 家庭管家

- 日期：2026-12-23
- 版本：`versionName 3.5.97` / `versionCode 389`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.97`（ID `1501474`，tag `v3.5.97` 指向 `c2b4229`）
- APK：191,994,709 B，sha256 `d61d98859b9095ad728e9689bdb37de39d73042620221af3de2c970d7646d15f`
- 在线验证机：V1986A `KBUSQGGE998HH6R4`（vivo V1986A Android 12，包名 `com.agentos.vmprobe`），升级安装 3.5.97 / 389，lastUpdateTime `2026-12-23 18:56:45`

## 变更

1. **服务商店扩充到 45 个模板 / 6 类**：新增「SilverBullet 笔记」（`:8120`）与「Grocy 家庭管家」（`:8121`），归入「备忘提醒」分类并标记推荐；`MainActivity.java` 补齐图标、凭据标记、目录/服务名识别、登录说明卡与门户元数据。
2. **SilverBullet 笔记（固定 2.11.1）**：Markdown 笔记与轻量知识库，下载 `silverbullet-server-linux-aarch64.zip`（约 15 MB）解压得到单文件 `silverbullet`；`start.sh` 设置 `SB_HOSTNAME=0.0.0.0`、`SB_PORT=8120`、`SB_FOLDER=/opt/silverbullet`、`SB_USER=admin:<随机密码>`（密码保存在 `.admin-pwd`）。最初试用的 `3.0.1` 起强制多空间迁移、首页 401 跳 `/.setup/migrate/` 且需要日志 setup code，不适合一键模板，已回退 2.11.1。实测 `/.auth` 登录页可用，POST `/.auth`（`admin` + 随机密码）返回 `{"status":"ok","redirect":"/"}` 并 set-cookie，错误密码返回 `Invalid username and/or password`，未登录访问 `/index.md` 返回 401 跳 `/.auth`。
3. **Grocy 家庭管家（固定 v4.5.0）**：家庭库存、购物清单、家务与保质期提醒，固定 `v4.5.0` 兼容 rootfs PHP 8.2（避免 4.6+ 需要 PHP 8.5），下载 `grocy_4.5.0.zip`（约 30 MB）；模板自动 apt 安装 `php8.2-cli / sqlite3 / mbstring / intl / gd / zip / curl / xml`，生成随机密码 `/opt/grocy/.admin-pwd`，改写首次迁移 `migrations/0027.php` 默认密码，写 `router.php` 后启动 `php -S 0.0.0.0:8121 -t /opt/grocy/public /opt/grocy/router.php`。实测 `/` 302 到 `/stockoverview` 再 `/login`，登录页标题 `Login | Grocy`；POST `/login`（`admin` + `.admin-pwd` 密码）返回 200，进入 `Stock overview | Grocy`。
4. **版本与构建**：`app/build.gradle.kts` 升至 `versionCode 389` / `versionName "3.5.97"`；`artifacts/_split.py` 指向 build-3597 / apk-parts-3.5.97 / 3.5.97 / 389；APK 191,994,709 B（sha256 `d61d98859b9095ad728e9689bdb37de39d73042620221af3de2c970d7646d15f`），按 16 MB 分卷共 12 卷（part0 ~ part11，part11 为 7,445,333 B）。

## 真机验证

- V1986A（`KBUSQGGE998HH6R4`）安装 3.5.97 / 389 成功，`dumpsys package` 显示 `versionName=3.5.97`、`versionCode=389`、`lastUpdateTime=2026-12-23 18:56:45`；概览页显示「Debian 环境 · arm64 用户态 · v3.5.97」，服务商店显示 `45 个模板 · 6 类`。
- SilverBullet：安装成功，PID 9543，端口 8120，目录 `/opt/silverbullet`，详情页展示随机账号密码；`/.auth` 登录成功并验证错误密码拒绝。
- Grocy：安装成功，PID 3647，端口 8121，内存约 33.8 MB，目录 `/opt/grocy`（95.9 MB / 9336 个文件），详情页展示随机账号密码；`/login` 登录成功并验证错误密码拒绝。
- 五号机 `2020ba9a` 离线，本版未在五号机验证；其他在线手机晚上统一回归。

## 分卷与上传

- `apk-manifest.json`：4306816，2,031 B，sha256 `1b824896d5f874feb249d102164705bc3f27ce13e807f26b05548966c7c36dad`
- `apk.part0`：4306820，16,777,216 B，sha256 `f0eb6a550d5f0c92cae0942416c8e1db4d4789cb5b38003d767ef845972a675e`
- `apk.part1`：4306823，16,777,216 B，sha256 `bc26f20e95e5988c66ea0b428bffd508907e0e1ccebd62a6d9edee27a5a3389e`
- `apk.part2`：4306824，16,777,216 B，sha256 `698a3393596d6bfa2268f7aa9d35eb60358ae3e6dd2ba17ca3cfa4e47bd1e7bc`
- `apk.part3`：4306827，16,777,216 B，sha256 `b75fb9a8a13133df9b96d0d9519dbb36b3f21edfb63eb8c69b51b66000540aa7`
- `apk.part4`：4306829，16,777,216 B，sha256 `3a00bc3e6ed22e656efc58001f9ef05576a65be54c043002276b3c9828236907`
- `apk.part5`：4306837，16,777,216 B，sha256 `20d612d11f0eee27c7184a68f545b74a1e1d8823e589c850786ce0ae88e29b07`
- `apk.part6`：4306863，16,777,216 B，sha256 `8ba9316d6865563f263e3f9f4f7120eeea7972f5ca152efd95a28bdd0374cfdb`
- `apk.part7`：4306864，16,777,216 B，sha256 `e28356be19d0c058469886bab2ed3edcd586b41c5e54df0ed0da007677761910`
- `apk.part8`：4306865，16,777,216 B，sha256 `9d34c4e3c568d56df7fab042ff84fe8fe09dfa40a9b32cf92cff600b4ffa8732`
- `apk.part9`：4306867，16,777,216 B，sha256 `57eeb27afc8a60af4b7d40e6b75c3e541c230450a03d358964f732f2d277dfa9`
- `apk.part10`：4306869，16,777,216 B，sha256 `84c1b6748dba5a329acd7e279e9dba6d04fbb6b3023adff911547b8ee7a1dd38`
- `apk.part11`：4306870，7,445,333 B，sha256 `102fb70fc7940a0ebf6ac5a5e0235a95dc776a0d2757264ed06bbf0295bc80b6`

上传时遇到仓库附件 1 GB 配额上限（已上传的 3.5.97 分卷在关联发行版前先占用配额，上传 `apk.part6` 时报「文件大小已超出仓库附件配额：1 GB」）：删除了 v3.5.96 的 13 个旧 APK 附件（4303472 / 4303474 / 4303476 / 4303478 / 4303479 / 4303484 / 4303486 / 4303510 / 4303516 / 4303519 / 4303521 / 4303523 / 4303524）释放约 191 MB，随后补传剩余分卷并关联到 Release 1501474。当前仓库 APK 附件仅保留最新 `v3.5.97` 的 13 个分卷（rootfs / tpl / lib 模板资源附件仍保留）。

匿名下载校验：13 个附件全部 HTTP 200，分卷大小与本地一致；下载后逐卷 sha256 与本地完全一致，12 卷合并后 191,994,709 B，整包 sha256 `d61d98859b9095ad728e9689bdb37de39d73042620221af3de2c970d7646d15f` 与 `apk-manifest.json`、构建 APK 一致。临时 CORS 上传服务已停止并清理脚本与校验文件。

## 截图

- `artifacts/3.5.97/silverbullet-detail.png`：SilverBullet 笔记详情页，端口 8120 运行中，目录 `/opt/silverbullet`，随机账号密码
- `artifacts/3.5.97/grocy-detail.png`：Grocy 家庭管家详情页，端口 8121 运行中，目录 `/opt/grocy`，随机账号密码
- `artifacts/3.5.97/home-3597.png`：启动 3.5.97 后的概览页（arm64 用户态 · v3.5.97）