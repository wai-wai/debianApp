# 3.5.35 发版记录

- **版本**：versionCode 327 / versionName 3.5.35
- **APK**：`build-3535/app/outputs/apk/debug/app-debug.apk`，190,976,582 B，sha256 `38e6a4e55e3ba9c285acabe811392ffaf38408c5427f5ab5ef145569467c6f10`
- **分卷**（`artifacts/apk-parts-3.5.35/`）：
  - `apk-manifest.json`
  - `apk.part0` 83,886,080 B，sha256 `6d260fc86573d2ebefd4310e2be44717cf211ab537d61fce5f37b7a2cea6e9bd`
  - `apk.part1` 83,886,080 B，sha256 `73478fe35038eb2623e05a935013faff6cd84cd7c5dea154a60134ae2e791b87`
  - `apk.part2` 23,204,422 B，sha256 `5533f4b44efc205cf52c6d38608d8127e39351791552e8f8496fb166a9ae2bc0`

## 内容
- `LanPortal.java`：新增 HTTPS 监听 `0.0.0.0:8446`，复用 rootfs 内统一门户自签证书 `/etc/nginx/agentos-tls/site.crt` + `site.key` + `ca.crt`；内存 PKCS12 KeyStore + `SSLContext("TLS")`（TLSv1.3/TLSv1.2，协商失败回退 TLSv1.2/TLSv1.1）；私钥兼容 PKCS#8/PKCS#1。新增 `GET/HEAD /agentos-ca.crt` 下载 CA；首页展示 HTTPS 地址与备用 HTTP 8086，并新增「HTTPS 与证书」卡片（启用状态、有效期与指纹、Windows/macOS/Android/iOS 信任说明）；`/api/status` 增加 `httpsPort/httpsAvailable/httpsError/certSummary`；HTTP 8086 保留，TLS 启动失败自动降级 HTTP only。
- `MainActivity.java`：`LanPortal.Host` 新增证书/私钥/CA 路径与摘要；概览「电脑访问」卡片副标题在 HTTPS 可用时显示 `https://IP:8446 · http:端口`；电脑访问弹层展示 HTTPS 地址、备用 HTTP、证书摘要、CA 下载提示与信任说明；证书缺失时可跳「HTTPS 与证书」，HTTPS 未起时可重试启动；启动成功 toast 区分 HTTPS+HTTP / HTTP only。
- `versionCode 327` / `versionName 3.5.35`；规划与实施见 `tools/plan-3.5.35-lanportal-https.md`，路线图第 5 项已完成。

## 验证结果
- 构建：`.\gradlew.bat -I artifacts\_build3535.gradle assembleDebug --offline -q` 成功，APK 190,976,582 B，sha256 `38e6a4e55e3ba9c285acabe811392ffaf38408c5427f5ab5ef145569467c6f10`。
- 五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.35 / 327（lastUpdateTime 2026-12-21 10:35:39）：
  - 概览「电脑访问」卡片显示「已开启 · https://192.168.0.5:8446 · http:8086」。
  - 电脑访问弹层显示「已开启 · HTTP 8086 · HTTPS 8446」、HTTPS 地址、备用 HTTP 地址、证书摘要「证书有效期到 2029-12-18 · 指纹 13dab7903d6a…」、CA 下载提示及首次信任说明。
- 电脑端实测：
  - `curl -k -u agentos:<密码> https://192.168.0.5:8446/api/status` 返回 200，`httpsPort=8446`、`httpsAvailable=true`、`httpsError=""`、`certSummary="证书有效期到 2029-12-18 · 指纹 13dab7903d6a…"`。
  - HTTPS 首页 200（20,415 字符），包含 `https://192.168.0.5:8446/`、备用 `http://192.168.0.5:8086/`、「HTTPS 与证书」卡片与 CA 下载链接 `agentos-ca.crt`。
  - 未认证访问 HTTPS 首页返回 401；`/agentos-ca.crt` 返回 200，大小 1208 B，sha256 `7740ab84f01a11169829c73437cbd2ad54adbc86400a58c2b486cf057fbd7c09`，与手机 `ca.crt` 的 sha256 一致。
  - HTTP 8086 `/api/status` 仍返回 200，备用入口正常。
  - OpenSSL 3.1.1 `s_client -connect 192.168.0.5:8446 -CAfile ca.crt -verify_ip 192.168.0.5`：`Verification: OK`，协议 TLSv1.3；站证书 SAN 包含 `IP Address:192.168.0.5`，Issuer 为 `AgentOS 本机站点 CA`，有效期至 2029-12-18。
- 截图：`artifacts/3.5.35/lan-card.png`、`artifacts/3.5.35/lan-dialog-masked.png`（弹层密码已打码）。
- 本轮仅五号机在线验证；三号机锁屏、四号机离线、WiFi 机跳过，其余手机晚上统一回归；frp 保持暂停。

## Gitee Release
- Release `v3.5.35`：id `1487006`，tag `v3.5.35`，名称「v3.5.35 内网服务台 HTTPS 入口与证书说明」。
- 附件：`apk-manifest.json`（id `4259339`，662 B）、`apk.part0`（id `4259350`，83,886,080 B）、`apk.part1`（id `4259353`，83,886,080 B）、`apk.part2`（id `4259355`，23,204,422 B）。
- 匿名校验：4 个附件 `releases/download/v3.5.35/...` 最终均返回 HTTP 200，Content-Length 与本地一致；`apk-manifest.json` 内容与本地一致，APK sha256 `38e6a4e55e3ba9c285acabe811392ffaf38408c5427f5ab5ef145569467c6f10`。