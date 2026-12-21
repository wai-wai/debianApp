# 3.4.98 · 新服务纳入安全体检与随机强密码（OpenList / Gitea / Syncthing / aria2）

- 版本：`3.4.98` / `versionCode 290`
- 日期：2026-12-20
- APK：`build-398\app\outputs\apk\debug\app-debug.apk`，154,666,798 B
- SHA256：`5da306bac5ad3a258b33e997501773f99816fa9f1280607c0992c6aaf1d4ca66`

## 变更

### 新服务安全覆盖（`MainActivity.java`、`Templates.java`）
- `tplKeyOfDir()` 补齐 `openlist` / `gitea` / `syncthing` / `aria2`，安全体检、自动加固、实时验证、HTTPS 反代映射统一覆盖全部新模板。
- 新增 `hardenOpenList()`：先查 `/api/public/init_status`，未初始化走 `/api/public/init/setup` 创建 `admin` + 16 位随机强密码；已初始化但本机无记录/口令弱时用官方 CLI `./openlist admin set` 重置，写 `/opt/openlist/.admin-pwd` 并同步登录凭据。
- 新增 `hardenGitea()`：口令弱或仍为旧默认 `agentos123` 时走 Gitea 官方 CLI `admin user change-password --must-change-password=false` 重置为 16 位随机强密码，写 `/opt/gitea/.admin-pwd` 与登录凭据；实时验证用 `/api/v1/user` 对比随机密码 200 / 旧默认密码 401。
- 新增 `hardenSyncthing()`：停服后 `syncthing generate --gui-user=admin --gui-password=<16 位随机>` 写入 bcrypt 到 `config.xml`，重启并实测 `/` Basic Auth 200；写 `/opt/syncthing/.admin-pwd`。Syncthing REST API 要求 `X-API-Key`，因此改测管理首页 `/`（无认证 401）。
- 新增 `hardenAria2()`：旧版 10 位 RPC 密钥升级为 16 位随机密钥，更新 `serve.sh --rpc-secret=` 与 `/opt/ariang/.rpc-secret` 后重启，实时验证随机密钥可用、错误密钥被拒；模板随机密钥生成与 `suggestPwd()` 统一 16 位，Gitea 密码校验从 6 位提高到至少 12 位。
- 自动加固完成后同步刷新概览「安全体检」副标题；`authMarkerOf` / `authSecretOf` / `authNameOf` / `svcAuthCard` / `syncAuthMarkers` 补齐新服务。

### Syncthing HTTPS 反代上游认证修复（`assets/tpl/caddy-tls.sh`、`MainActivity.java`）
- Caddy 外层 Basic Auth 使用统一随机密码，转发给 Syncthing 上游时改用 Syncthing 自己的 `admin:<随机密码>` 认证头（`.https-map` 写入 `auth:<口令摘要>` 触发签名变更与反代重建，`caddy-tls.sh` 读取 `/opt/syncthing/.admin-pwd` 生成 `header_up Authorization`）。
- Syncthing HTTPS 入口 `:8458` 实测：随机密码 200、无认证 401。

## 真机验证

- 二号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19），3.4.98 / 290，`lastUpdateTime=2026-12-19 23:53:15`；已装 7 个内置服务：Gitea、Syncthing、aria2 + AriaNg、OpenList、Caddy、qBittorrent、苹果CMS，全部运行中。
  - Gitea 安装：手机端下载 Gitee 附件超时，PC 侧下载 `gitea-1.24.2-linux-arm64.gz`（39.1 MB）经 `adb exec-in` 推送为本地缓存后成功安装；装完详情页显示随机 16 位密码，实时验证「随机密码 200 · 旧默认密码 401 被拒」、HTTPS `:8456` 通过（随机密码 200 · 无认证 401）。
  - 安全体检显示「安全体检 · 通过」：7 个内置服务均已设随机强密码（16/16/16/16/14/16/12 位），HTTPS 统一导航 8448 + 内置服务 HTTPS 5 个 + 影视站 8444。
  - 实时验证最终结果：「实时验证：通过 7 · 跳过 0」——Gitea / Syncthing / aria2 / OpenList / Caddy / qBittorrent / 苹果CMS 全部 ✓；HTTPS 入口 `:8456 :8458 :8459 :8457 :8451` 均「随机密码 200 · 无认证 401」。
- 另一台在线设备 `192.168.0.15:5555`（vivo V2055A，Android 14），3.4.98 / 290，`lastUpdateTime=2026-12-20 00:01:51`；经 `android-apk-install` 自动安装并启动成功，干净数据下概览正常显示 3.4.98、服务清单为空态（原 `2020ba9a` 本次未出现在 adb 设备列表）。
- 两机最终包均通过 `android-apk-install` 技能自动点击「继续安装」并校验 versionCode 290 / versionName 3.4.98 / lastUpdateTime。
- frp 按用户要求继续暂停，本版未改动、未测试 frp。

## Gitee

- 新建 Release v3.4.98，上传 `apk-manifest.json / apk.part0 / apk.part1`。
- 清理 v3.4.96 的旧 APK 附件（保持最近两版 v3.4.97 与 v3.4.98），旧版本保留说明页。
- `dist/app-update.json` 更新为 3.4.98 / 290（apkUrl 指向 v3.4.98 发布页）。
- `artifacts/_split.py` 指向 `build-398` / `apk-parts-3.4.98` / 3.4.98 / 290。