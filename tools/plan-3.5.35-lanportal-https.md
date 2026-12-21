# 3.5.35 内网服务台 HTTPS 入口与证书说明

## 背景
- 3.5.28 起内网电脑访问中心（`LanPortal`）只监听 HTTP 8086；3.5.31~3.5.34 已补齐服务启停、共享文件夹批量上传/预览、在线编辑等能力。
- 统一门户 / 影视站 / Caddy 已有一套本机自签 CA 与站点证书（`/etc/nginx/agentos-tls/site.crt`、`site.key`、`ca.crt`）。本轮让 `LanPortal` 也支持 HTTPS，复用同一张证书，并提供证书状态与首次信任说明。

## 设计
- **端口**：新增 HTTPS 监听 `0.0.0.0:8446`（避开 nginx 门户 8443/8444、Caddy 8448、内置服务 HTTPS 8449+）；原 HTTP 8086 保留为备用入口。
- **TLS**：`LanPortal` 读取 rootfs 内 `site.crt` + `site.key` + `ca.crt`，用内存 PKCS12 KeyStore + `KeyManagerFactory` + `SSLContext("TLS")` 启动 TLS；私钥兼容 PKCS#8 与 OpenSSL 常见 PKCS#1（DER 包装为 PKCS#8）。协议优先 TLSv1.3/TLSv1.2，协商失败回退 TLSv1.2/TLSv1.1。
- **证书下载**：新增 `GET/HEAD /agentos-ca.crt`（Basic Auth 保护，`application/x-x509-ca-cert`），供电脑下载并安装信任。
- **页面**：首页在 HTTPS 可用时同时展示 `https://IP:8446/` 与备用 `http://IP:8086/`，新增「HTTPS 与证书」卡片（启用状态、证书有效期与指纹、Windows/macOS/Android/iOS 首次信任方法、CA 下载按钮）；`/api/status` 增加 `httpsPort/httpsAvailable/httpsError/certSummary`。
- **App 界面**：`MainActivity` 的 `LanPortal.Host` 提供 cert/key/ca 路径与证书摘要；概览「电脑访问」卡片副标题显示 `https://IP:8446 · http:8086`；电脑访问弹层展示 HTTPS 地址、备用 HTTP、证书摘要、CA 下载提示与信任说明；证书缺失时点击可跳转「HTTPS 与证书」，HTTPS 未启动时点击可重试启动。
- **兼容**：HTTP 8086 始终保留；证书缺失或 TLS 启动失败时自动降级为 HTTP only，并在卡片/弹层/status 中给出原因，不影响原有功能。

## 验证计划
- 五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.35 / 327：概览卡显示 HTTPS 8446 + HTTP 8086；弹层显示证书有效期/指纹与信任说明。
- 电脑端访问：`https://192.168.0.5:8446/` Basic Auth 返回 200，首页含 HTTPS 与证书卡片；`/api/status` 返回 `httpsPort=8446, httpsAvailable=true`；未认证返回 401；`/agentos-ca.crt` 200 且与手机 `ca.crt` sha256 一致；HTTP 8086 仍 200；OpenSSL `-verify_ip 192.168.0.5` 校验通过（TLSv1.3）。
- 发版：分卷上传 Gitee `v3.5.35`，匿名下载校验，回填 README/roadmap/app-update/release。