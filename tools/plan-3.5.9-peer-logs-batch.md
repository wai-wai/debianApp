# 3.5.9 · 远程服务日志 + 一键启动全部已停止

- 版本：`3.5.9` / `versionCode 301`
- 日期：2026-12-20
- 前置：3.5.8 多机服务总览与远程启停

## 目标

3.5.8 已能远程启停对端已登记服务，但服务起不来时还得跑到对方面前看日志；停止项较多时也要逐个点「启动」。3.5.9 在既有绑定令牌鉴权与已登记端口约束下补两项：
1. 每条远端服务可点「日志」，拉取对端 `svcLogCmd(port)` 的日志尾部（最多 120 行），弹窗内等宽字体查看并支持刷新。
2. 管理服务弹窗存在已停止服务时，顶部提供「启动全部已停止（N 项）」，确认后逐个调用现有 `/api/svc start`，显示进度与汇总结果。

## 协议

- `PeerManager.Host` 新增 `void serviceLog(String port, InstallDone done)`：`done.ok` 真时 `done.msg` 为日志文本。
- 新增 `POST /api/svc_log`（Bearer 鉴权）：请求 `{"port":"5230"}`；端口格式校验失败 400 `bad_request`，未登记 404 `service_not_found`，Host 不可用 503 `unavailable`；调用 `Host.serviceLog`，最长等 12 秒，返回 `{ok, log, message}`；日志超过 24,000 字符保留尾部并加截断提示。
- 主控端 `PeerManager.serviceLog(Peer p, String port, SvcLogListener l)`：15 秒超时 POST，成功后回调日志文本；失败映射中文提示（含对端超时/冻结说明）。
- 本机实现 `peerLocalServiceLog(port, done)`：只认 `myServices()` 里已登记端口，执行 `svcLogCmd(port)`，取任务输出并截断至 24,000 字符尾部。

## 界面

- `fillPeerServiceRows` 每行新增「日志」按钮（运行中 4 个按钮：打开/日志/重启/停止；已停止 2 个：启动/日志）。
- 新增 `showPeerServiceLog(Peer p, SvcInfo si)`：`AlertDialog` 内 `ScrollView + TextView`（等宽 10.5sp，可滚动），打开即拉取；按钮「刷新」「关闭」，失败时显示原因并允许刷新重试。
- 弹窗有已停止服务时，在汇总行下加全宽按钮「启动全部已停止（N 项）」；点击弹确认框列明将启动哪些服务，确认后调用 `runPeerStartAllStopped`：置 `peerSvcBusy`，按顺序对每项调用 `PeerManager.serviceAction(..., "start", ...)`，状态行更新「正在启动 i / n：名称」，全部结束后汇总「成功 x，失败 y」并重填列表、刷新卡片。
- 多机页安全说明与弹窗说明同步补 3.5.9。

## 验收

- curl：二号机 `/api/svc_log` 5230 返回 Memos 日志；无令牌 401、非法端口 400、未登记端口 404；停止状态仍可拉日志。
- 一号机 UI：V2055A 管理弹窗点「日志」显示 Memos 日志；停止 Memos 后弹窗出现「启动全部已停止（1 项）」，确认后自动启动并显示汇总；四台真机安装 3.5.9 / 301。
- 发版：分卷上传、Release v3.5.9、清理 v3.5.7 APK 附件（保留 v3.5.8/v3.5.9）、README 与 app-update 更新、截图交付。