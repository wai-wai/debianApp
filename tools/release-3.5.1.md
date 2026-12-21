# 3.5.1 · Gatus 健康监控（MeTube / MiniDLNA 评估取舍）

- 版本：`3.5.1` / `versionCode 293`
- 日期：2026-12-20
- APK：`build-351\app\outputs\apk\debug\app-debug.apk`，154,726,362 B
- SHA256：`d9a04a57a011b0c29e9f93513768f702f13323f915396662df54f27cbda91694`

## 变更

### 新服务模板（`Templates.java`）
- **Gatus 健康监控（8097）**：内置 arm64 二进制包（Gitee `tpl` 附件 `gatus-linux-arm64.tgz`，24,481,155 B，从 `ghcr.io/twin/gatus:stable` arm64 镜像层提取），装到 `/opt/gatus`；apt 安装 `python3-bcrypt`，首装生成 32 位随机强密码写入 `.admin-pwd`，用 bcrypt 哈希经 `base64.urlsafe_b64encode` 写入 `config.yaml` 的 `security.basic.password-bcrypt-base64`（账号 `admin`）；内置自监控端点（每 5 分钟探测自身 `http://127.0.0.1:8097/`，带 Basic 头）；`serve.sh` 设 `GATUS_CONFIG_PATH=/opt/gatus/config.yaml` 启动。
- 模板中心由 21 个增加到 22 个模板；`sizeMb` 增加 `gatus: 25`。

### 安全与 HTTPS（`MainActivity.java`、`assets/tpl/caddy-tls.sh`）
- `authMarkerOf` / `tplKeyOfDir` / `authNameOf` / `syncAuthMarkers` / `svcAuthCard` 覆盖 Gatus；详情页显示 `admin` + 随机强密码并支持一键复制。
- `hardenGatus` 纳入自动加固（缺配置/口令时重写 `config.yaml` 并重启实测）。
- `liveAuthProbe` 以受保护的数据接口 `GET /api/v1/endpoints/statuses` 实测：随机密码 200，错误密码与无认证 401（Gatus 首页只返回未认证的登录壳子，数据接口才校验 Basic Auth）。
- HTTPS 入口 `:8467`：`httpsProxyPortOfKey` 增加映射；`.https-map` 归入 `auth:` 组（摘要随密码变化触发 Caddy 重建）；`caddy-tls.sh` 的 `auth:` 分支新增 8097，读取 `/opt/gatus/.admin-pwd` 注入上游 Basic Authorization，外层仍由 Caddy 统一随机密码保护。

### MeTube / MiniDLNA 评估取舍
- **MeTube**：官方只提供 Docker 镜像，无独立 arm64 二进制；新版栈要求 Python 3.13+、aiohttp、python-socketio 5.x、yt-dlp、Angular 22 前端并依赖 ffmpeg，与 Debian 12 自带 Python 3.11 适配成本高，且 MeTube 自身无认证，只能依赖反代层；本轮不集成。
- **MiniDLNA**：Debian bookworm arm64 包体积很小，但设计上无认证、无 Web 管理，且 postinst 调 `adduser/groupadd` 在 Android 沙箱有 audit 失败风险，与「内置服务器全部随机密码验证」约束冲突；本轮不集成。

## 真机验证

- 一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19），3.5.1 / 293，最终包 `lastUpdateTime=2026-12-20 02:54:02`。
  - 从服务商店安装 Gatus 成功，状态页运行中，详情页生成 `admin` / 随机 32 位密码；模板目录、`serve.sh`、`config.yaml` 均正常，日志显示 `Validated 1 endpoints`、`Listening on 0.0.0.0:8097`，自监控 8 ms 成功。
  - USB 转发实测：`GET /api/v1/endpoints/statuses` 随机密码 200，无认证 401，错误密码 401；首页 `/` 返回登录壳子 200（不含数据）。
  - HTTPS 入口（`adb forward` + `curl -k`）：`:8467` 无认证 401、错误密码 401，Caddy 随机密码认证后 `/` 200、数据接口 200（上游 Gatus Basic 头由 Caddy 注入）。
  - App 内安全体检：通过（14 个内置服务均已设随机强密码，HTTPS 服务入口 12 个）；实时验证 **通过 14 · 跳过 0**，Gatus 与 HTTPS :8467 全部 ✓。
- 二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）：仍在系统密码锁屏，自动安装 `stall: 25s 无进展`，当前仍为 3.4.98 / 290；待解锁后补装 3.5.1。
- frp 按用户要求继续暂停，本版未改动、未测试。

## Gitee

- 新建 Release v3.5.1，上传 `apk-manifest.json / apk.part0 / apk.part1`。
- Gatus 模板附件 `gatus-linux-arm64.tgz` 上传至 `tpl` Release（附件 id `4241886`）。
- 清理 v3.4.99 旧 APK 附件（约 147.5 MB）腾出配额，保持最近两版 v3.5.0 / v3.5.1。
- `dist/app-update.json` 更新为 3.5.1 / 293（apkUrl 指向 v3.5.1 发布页）。
- `artifacts/_split.py` 指向 `build-351` / `apk-parts-3.5.1` / 3.5.1 / 293。