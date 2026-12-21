# 3.5.39 内网服务台日志总览卡片直接启动 / 重启服务

## 背景
- 3.5.38 的日志总览能一眼看到哪些服务日志有错误或已停止，但发现问题后还要返回首页找到对应卡片才能重启或启动服务，来回跳转。
- 本轮把服务控制接入日志总览：每张卡片直接提供「重启服务」（运行中）或「启动服务」（未运行），并在操作后回到总览页对应卡片并显示结果横幅；同时用黄框卡片和「已停止 N」汇总明确标出未运行的服务。

## 设计
- **复用控制通道**：卡片内 `<form method="post" action="/services/control">` 携带 `port`、`action=restart|start` 与 `back=logs`，复用现有 `handleServiceControl` 与 `h.controlService`（同一套手机端启停逻辑、Basic Auth 保护、25 秒等待回调）。
- **返回日志总览**：`handleServiceControl` 读取可选字段 `back`；当 `back=logs` 时 303 重定向到 `/services/logs?msg=<结果>#svc-<端口>`，否则保持原行为 `/?msg=<结果>#svc-<端口>`（首页不受影响）。
- **总览页反馈与状态**：
  - `handleServiceLogs` 新增 `query` 参数，读取 `msg` 后在工具栏下方展示绿色结果横幅（HTML 转义）。
  - 卡片新增 `id="svc-<端口>"` 便于跳转定位；未运行（非手动暂停）卡片使用 `.stopcard` 黄框淡黄底，有错误仍优先使用 `.bad` 红框；meta 在存在已停止服务时追加「已停止 N」胶囊。
  - 操作按钮：运行中显示蓝色「重启服务」，未运行（含手动暂停）显示绿色「启动服务」；点击后按钮禁用并显示「处理中…」，避免重复提交。
  - hero 副标题从「只读」改为「可在卡片上直接启动 / 重启服务」，hint 与页脚说明操作入口和结果横幅；`查看日志`、`下载日志` 保持原有链接与只读日志页不变。
- **安全**：所有动态内容继续 HTML 转义；未认证仍 401，非法动作 400、未登记端口 404、HEAD 200 不回归；HTTP 8086 与 HTTPS 8446 同时生效。

## 验证计划
- 五号机 `2020ba9a` 安装 3.5.39 / 331，`/api/status` 返回 3.5.39 (331)。
- 电脑端 HTTPS 8446：`/services/logs` 200，17 张卡片同时含「重启服务」/「启动服务」表单与 `back=logs`，黄框卡片与「已停止 N」汇总出现。
- POST `port=3000&action=restart&back=logs` 返回 303，`Location` 指向 `/services/logs?msg=...#svc-3000`，跟随访问显示 Gitea 已重启横幅；POST `port=8080&action=start&back=logs` 返回 303 并显示 FileBrowser 已启动横幅。
- 回归：非法 action 400、未登记端口 404、未认证 401、HEAD 200、HTTP 8086 总览 200。
- 截图：`artifacts/3.5.39/logs-actions.png`（整页总览，含结果横幅、红/黄卡片、重启/启动按钮）、`artifacts/3.5.39/logs-banner-action.png`（顶部操作横幅与卡片动作特写）。
- 发版：清理旧版 v3.5.37 APK 附件，保留最近两版 v3.5.38 / v3.5.39；分卷上传 Gitee `v3.5.39`，匿名下载校验，回填 README/roadmap/app-update/release。