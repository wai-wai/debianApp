# 3.5.36 内网服务台电脑端服务日志查看与下载

## 背景
- 3.5.31 已让内网服务台在电脑端直接启停 / 重启已登记服务，3.5.35 增加了 HTTPS 8446 与证书说明。
- 服务出问题时电脑端只能看到「运行中 / 已停止」，看不到日志；手机端 `MainActivity` 已有服务详情日志查看能力，日志文件路径固定为 rootfs 内 `/tmp/agentos-svc-<端口>.log`。本轮为内网服务台补齐只读日志查看与下载，电脑浏览器无需再切手机。

## 设计
- **只读访问**：沿用内网服务台 Basic Auth；只允许读取已登记端口对应的 `/tmp/agentos-svc-<port>.log`，不接受任意文件路径。端口非 1–5 位数字返回 400，未登记端口返回 404，端口数字合法但日志文件不存在 / 为空时展示友好空状态。
- **查看页 `GET/HEAD /services/log?port=<端口>`**：
  - 每张服务控制卡在「重新启动 / 停止（或启动）」后新增「查看日志」按钮，链接到对应日志页。
  - 独立响应式页面：顶部显示服务名、运行状态胶囊、端口、手机内日志路径与服务器时间；工具栏提供「刷新日志」「下载日志（尾部 512 KB）」「← 返回内网服务台」。
  - 展示 meta（日志大小 / 显示行数 / 只读），日志正文用 `<pre class="log">` 显示**最后 300 行**；页脚说明只读、不自动刷新、下载为最后 512 KB、清理/跟随日志请回手机 App 服务详情页。
- **下载 `GET/HEAD /services/log?port=<端口>&download=1`**：
  - 返回 `text/plain; charset=utf-8`、`Content-Disposition: attachment; filename="agentos-svc-<port>.log"`、`X-Content-Type-Options: nosniff`。
  - 最多返回文件最后 512 KB（`MAX_LOG_BYTES = 512 * 1024`）；文件小于 512 KB 时与手机原日志逐字节一致。
- **尾部读取**（`readTail(File, int maxBytes)`）：`RandomAccessFile` 从文件末尾向前读取最多 `maxBytes`，若起点落在行中间则丢弃第一段残余行，避免截断出半行；查看页再取最后 300 行（`MAX_LOG_LINES = 300`）。
- **数据来源**：`LanPortal.Host` 新增 `File serviceLog(String port)`，`MainActivity` 实现为校验端口格式后返回 `fileInRootfs("/tmp/agentos-svc-" + port + ".log")`；首页服务状态仍由原有 `services()` 实时探测。

## 验证计划
- 五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.36 / 328。
- 电脑端 HTTPS 8446 与 HTTP 8086：未认证 401；首页服务控制卡片出现「查看日志」链接；`/services/log?port=3000` 200 且包含日志标题、工具栏与 `<pre class="log">`；`download=1` 200，响应头、文件名与长度正确，sha256 与手机 `files/rootfs/tmp/agentos-svc-3000.log` 一致；`port=abc` 400、未登记 `port=9999` 404。
- 生成电脑端首页服务控制区与日志页截图 `artifacts/3.5.36/home-log.png`、`artifacts/3.5.36/service-log.png`。
- 发版：分卷上传 Gitee `v3.5.36`，匿名下载校验，回填 README/roadmap/app-update/release。