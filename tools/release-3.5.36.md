# 3.5.36 发版记录

- **版本**：versionCode 328 / versionName 3.5.36
- **APK**：`build-3536/app/outputs/apk/debug/app-debug.apk`，190,992,966 B，sha256 `872b866c5add8440d187e287643c206808ddd6a2f2e7c8cee68db6627b5b1620`
- **分卷**（`artifacts/apk-parts-3.5.36/`）：
  - `apk-manifest.json` 662 B
  - `apk.part0` 83,886,080 B，sha256 `45d5c2aa88281de310560fc433134199168391b77c9736ae6f3229d56f5b1d63`
  - `apk.part1` 83,886,080 B，sha256 `75045e601cd4e316aa6ed340bd3d8fd22f1c897a80db89fa9cdf6b825a754dfa`
  - `apk.part2` 23,220,806 B，sha256 `b2989657f8446ee1c7352e363f007e0ebc86abe5d0432f4062d8761ef26a7f9b`

## 内容
- `LanPortal.java`：新增只读服务日志路由 `GET/HEAD /services/log?port=<端口>` 与 `?download=1`。首页每张服务控制卡新增「查看日志」链接；日志页展示服务名、运行状态、端口、手机内日志路径、刷新时间、文件大小与显示行数，用等宽区显示最后 300 行，提供刷新 / 下载 / 返回按钮；下载返回 `text/plain; charset=utf-8` 附件 `agentos-svc-<port>.log`，最多返回最后 512 KB。`readTail(File, int)` 使用 `RandomAccessFile` 读尾部，若从行中间开始则丢弃残余首行。只允许读取已登记端口对应的 `/tmp/agentos-svc-<port>.log`，端口非 1–5 位数字返回 400，未登记返回 404；未认证仍返回 401。
- `MainActivity.java`：`LanPortal.Host` 新增 `serviceLog(String port)`，校验端口格式后返回 `fileInRootfs("/tmp/agentos-svc-" + port + ".log")`。
- `versionCode 328` / `versionName 3.5.36`；规划与实施见 `tools/plan-3.5.36-lanportal-service-log.md`，路线图新增第 6 项已完成。

## 验证结果
- 构建：`.\gradlew.bat -I artifacts\_build3536.gradle assembleDebug --offline -q` 成功，APK 190,992,966 B，sha256 `872b866c5add8440d187e287643c206808ddd6a2f2e7c8cee68db6627b5b1620`。
- 五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.36 / 328（lastUpdateTime 2026-12-21 10:51:40，`RESULT: OK`）。
- 电脑端实测（HTTPS 8446，Basic Auth）：
  - `/api/status` 返回 `vivo V1921A · Debian 环境 3.5.36 (328)`，`httpsPort=8446`、`httpsAvailable=true`。
  - 首页 200，含 17 个已登记服务的 `/services/log?port=...` 链接（3000、4533、5060、5230、5255、6800、7890、8080 等）。
  - `/services/log?port=3000` 200（7,269 字节），包含「服务日志 · Gitea 私有 Git」、端口 3000、手机内路径 `/tmp/agentos-svc-3000.log`、「刷新日志」「下载日志（尾部 512 KB）」「返回内网服务台」、`<pre class="log">` 与日志正文。
  - `/services/log?port=3000&download=1` 200（4,478 字节），响应头 `Content-Type: text/plain; charset=utf-8`、`Content-Length: 4478`、`Content-Disposition: attachment; filename="agentos-svc-3000.log"`、`X-Content-Type-Options: nosniff`；下载文件 sha256 `3645274a752a2396a741224d473f5ab63309d65325b500744e406940d2e20b6d` 与手机 `files/rootfs/tmp/agentos-svc-3000.log` 完全一致。
  - `port=abc` 返回 400；未登记端口 `port=9999` 返回 404；未认证 `GET` 返回 401；`HEAD` 返回 200。
  - HTTP 8086 备用入口 `/services/log?port=3000` 返回 200。
- 截图：`artifacts/3.5.36/home-log.png`（首页服务控制区，17 张卡片均带「查看日志」按钮）、`artifacts/3.5.36/service-log.png`（Gitea 服务日志页，最后 39 行、下载按钮与页脚只读说明）。
- 本轮仅五号机在线验证；三号机锁屏、四号机离线、WiFi 机按用户说明跳过，其余手机晚上统一回归；frp 保持暂停。

## Gitee Release
- Release `v3.5.36`：id `1487088`，tag `v3.5.36`，名称「v3.5.36 内网服务台电脑端服务日志查看与下载」。
- 附件：`apk-manifest.json`（id `4259584`，662 B）、`apk.part0`（id `4259593`，83,886,080 B）、`apk.part1`（id `4259606`，83,886,080 B）、`apk.part2`（id `4259607`，23,220,806 B）。
- 配额清理：上传前删除旧版 v3.5.34（id `1486916`）的 4 个 APK 附件（`4259012`、`4259019`、`4259024`、`4259028`，均返回删除成功）以及首次上传中断遗留的孤立清单 `4259544`；仓库附件总占用 1005.4 MB（≤ 1 GB），保留 v3.5.35 / v3.5.36 两版 APK 与 rootfs / tpl / lib 资源附件。
- 匿名校验：4 个 `releases/download/v3.5.36/...` 附件最终均返回 HTTP 200，大小与本地一致；`apk-manifest.json` sha256 与本地一致（versionName 3.5.36 / versionCode 328 / APK sha256 `872b866c…b1620`）。