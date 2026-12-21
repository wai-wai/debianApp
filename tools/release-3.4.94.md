# 3.4.94 · 内置服务 HTTPS 加密入口（Caddy 反代 + 统一 Basic Auth 防爆破）

- 版本：`3.4.94` / `versionCode 286`
- 日期：2026-12-19
- APK：`build-394\app\outputs\apk\debug\app-debug.apk`，154,637,002 B
- SHA256：`687710b389c6ff851990ea8ff610c1277f7da1b1746aeae719882cd03346ae28`

## 变更

### 内置服务 HTTPS 反代（`assets/tpl/caddy-tls.sh`、`MainActivity.java`）
- Caddy 在原有 8448 统一导航 HTTPS 之外，按已登记的内置服务自动生成独立 HTTPS 反代块（8449 起，固定映射）：
  - FileBrowser 8449 · Gotify 8450 · qBittorrent 8451 · Navidrome 8452 · Memos 8453 · mihomo 控制台 8454 · AdGuard Home 8455 · Gitea 8456 · OpenList 8457 · Syncthing 8458 · aria2 8459 · dufs 8460；影视站仍走 nginx 8444。
- 每个端口复用同一张本地自签证书（`/etc/nginx/agentos-tls/site.crt`），并强制 Caddy Basic Auth（账号 `admin` + Caddy 随机强密码）：无认证/错密码直接 401，挡在服务自身登录之前，防明文传输与直接爆破。
- qBittorrent 反代单独加 `header_up Host 127.0.0.1:<端口>` 并剥掉外层 `Authorization`（实测：qB 遇到 Basic 头会直接 401）；mihomo 控制台反代上游为 9090。
- App 写 `/opt/caddy/.https-map` 映射，`https-toggle.sh on` 一次生成证书 + 门户 + 全部反代块并重启 Caddy；映射签名（含 App 版本）变化时回到前台自动补齐，不重复重启。
- Caddyfile 校验不过自动回滚备份；关闭 HTTPS 时一并撤掉全部反代块（原 HTTP 端口照旧）。

### 安全体检 / HTTPS 面板 / 导航页
- 安全体检【访问入口】新增「✓ 内置服务 HTTPS 加密入口已开启（N 个 · 8449 起 · 同一证书 + 统一 Basic Auth 防爆破）」，不足时提示自动补齐。
- 「HTTPS 与证书」面板状态行显示内置服务 HTTPS 数量，并新增「内置服务 HTTPS 入口 N 个 · 查看地址与账号」清单（含统一账号密码、可一键复制）。
- Caddy 统一导航页：通过 https 打开时，各服务卡片自动指向对应 HTTPS 端口（`tls` 字段）。
- 安全体检「实时验证」追加 HTTPS 入口实测：带 Caddy 随机密码非 401、无认证必须 401；异常时该项标 ✗。

## 真机验证

- 一号机 `2020ba9a`（vivo V1921A，Android 10，LAN 192.168.0.5）：`lastUpdateTime=2026-12-19 20:22:46`，`versionName=3.4.94 / versionCode=286`。
  - 自动同步完成：Caddyfile 7 个反代块（8449 FileBrowser、8450 Gotify、8451 qBittorrent、8452 Navidrome、8453 Memos、8454 mihomo、8455 AdGuard Home）；8448 门户 200。
  - PC 端 curl 实测：8448–8455 共 8 个 HTTPS 端口，正确密码 200/302、错密码/无认证 401；qB 走 8451 外层 Basic 后内层登录 204（随机密码），旧默认 `agentos123` 401；mihomo `/ui/` 200。
  - 安全体检弹窗显示 7 个 HTTPS 加密入口；实时验证 **通过 9 · 跳过 0**，7 个服务全部追加「HTTPS :端口 通过（随机密码 200/302 · 无认证 401）」。
  - 导航页 `index.html` 已写入 `"tls":8449…8455` 及影视站 8444。
- 二号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.158）：`lastUpdateTime=2026-12-19 20:27:09`，`versionName=3.4.94 / versionCode=286`。
  - 自动同步生成 qBittorrent 反代块（8451）；8448 带密码 200、错密码 401；8451 带正确外层密码 502（qB 因采集长任务占槽保持未运行，外层认证已通过并转发到上游）、错密码 401。
  - 安全体检显示 1 个 HTTPS 加密入口；实时验证 **通过 2 · 跳过 1**（Caddy 200/无认证 401、苹果CMS 首页 200；qBittorrent 未运行跳过）。
- frp 按用户要求继续暂停，本版未改动、未测试 frp。

## Gitee

- 新建 Release v3.4.94，上传 `apk-manifest.json / apk.part0 / apk.part1`。
- 清理 v3.4.92 的旧 APK 附件（保持最近两版 v3.4.93 与 v3.4.94），v3.4.92 保留说明页。
- `dist/app-update.json` 更新为 3.4.94 / 286（apkUrl 指向 v3.4.94 发布页）。