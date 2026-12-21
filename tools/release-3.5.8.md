# 3.5.8 · 多机服务总览与远程启停

- 版本：`3.5.8` / `versionCode 300`
- 日期：2026-12-20
- APK：`build-358\app\outputs\apk\debug\app-debug.apk`，191,504,114 B
- SHA256：`a04d52f2e123e6e6cf417950013b57614ea683a5ca7a6d084ab186c89d2c09bd`

## 变更

### 远程服务协议（`PeerManager.java`）
- `Host` 接口新增 `List<SvcInfo> serviceList()` 与 `void controlService(String port, String action, InstallDone done)`；新增 `SvcActionListener`、`SvcInfo{name,port,running}`；`Peer` 增加 `volatile List<SvcInfo> services`。
- `GET /api/status` 新增 `services:[{name,port,running}]`；对端刷新 `refreshPeerSync` 解析该数组（旧版无字段时为空列表）。
- 新增 `POST /api/svc`（Bearer 绑定令牌鉴权）：请求 `{"port":"8088","action":"start|stop|restart"}`；端口必须已在本机登记、动作白名单校验，失败分别返回 400 `bad_request` / 404 `service_not_found` / 未鉴权 401；服务端等待 `Host.controlService` 完成后返回 `{ok,message}`，最长等 20 秒，超时消息「执行超时（20 秒内未完成，稍后刷新看状态）」。
- 主控端 `PeerManager.serviceAction(Peer,port,action,listener)`：线程池 POST `/api/svc`（25 秒超时），随后 `refreshPeerSync` 再回调；网络超时文案为「对方超过 25 秒没有响应（可能息屏被系统冻结，点亮对方屏幕并保持 App 打开后重试）」，`timeout` 映射「对方处理超时，请稍后刷新状态」。

### 多机服务管理界面（`MainActivity.java`）
- 本机 `Host` 实现：`serviceList()` → `peerLocalServiceList()`（遍历已登记服务并用 `portAlive` 探活）；`controlService()` → `peerControlLocalService()`（仅认已登记端口；`stop` 用 `stopSvcCmd(port, svcSigOf(cmd))`，`start/restart` 用 `restartSvcCmd(svc)`；通过 `runner.submitSilent` 执行，回调按退出码取输出末行摘要，缺少启动命令时明确报错）。
- 绑定设备卡片新增服务摘要行：有服务时显示「服务：运行 x / 共 y 项 · 前 4 项名✓/·停」；对方版本 ≥300 但无登记显示「对方还没有登记任何服务（在对方手机上装好模板后会显示在这里）」；旧版显示未上报提示。新增全宽按钮「管理服务（运行 x / y）」/「管理服务（暂无登记）」/「管理服务（对方版本不支持）」。
- 新增 `showPeerServices(Peer)` 弹窗：顶部状态行 + `ScrollView` 服务列表；每行显示 ●/○ 名称、运行中/已停止徽标、端口说明；运行中提供 打开 / 重启 / 停止，已停止只提供 启动；底部「刷新」「关闭」。
- 新增 `fillPeerServiceRows`、`runPeerServiceAction`（`peerSvcBusy` 防并发），动作完成 toast、刷新状态行与列表并重绘绑定页；「打开」走内置 `openSiteView("http://<ip>:<port>/")`。多机页页脚与说明文案同步更新。

## 真机验证

四台真机均安装最终包 3.5.8 / 300（`install-apk.ps1` 自动点安装确认页并校验版本）：

| 设备 | 型号 / 系统 | LAN | 安装结果 |
|---|---|---|---|
| 一号机 `KBUSQGGE998HH6R4` | vivo V1986A / Android 12 | 192.168.0.19 | 3.5.8 / 300，12:44:13 |
| 二号机 `192.168.0.15:5555` | vivo V2055A / Android 14 | 192.168.0.15 | 3.5.8 / 300，12:44:50 |
| 三号机 `d803a8e7` | vivo X21A / Android 9 | 192.168.0.8 | 3.5.8 / 300，12:45:27 |
| 四号机 `GSLDU16704010571` | 荣耀 FRD-AL10 / Android 8.0 | 192.168.0.7 | 3.5.8 / 300，12:47:21 |

- **协议实测**（PC curl 一号机 192.168.0.19、二号机 192.168.0.15）：一号机 `/api/status` 返回 15 项服务及 running 状态；`/api/svc` 停止 8097 Gatus 约 1.0 s 返回 ok、状态变 false，再启动恢复 true；无令牌 401；非法 action 400；未登记端口 404（二号机实测）。
- **二号机补齐验证环境**：通过 `/api/deploy` 部署 Memos 轻量笔记（端口 5230），`/api/status` 返回 `installedKeys:["memos"]` 与 `services:[{"name":"Memos 轻量笔记","port":"5230","running":true}]`。
- **一号机界面实测**：功能 → 多机协同 · 一管多；V2055A 卡片显示「服务：运行 1 / 共 1 项 · Memos 轻量笔记✓」+「管理服务（运行 1 / 1）」。点开弹窗显示 1 项运行中（打开 / 重启 / 停止）。远程停止 → 约 4 s 返回「已停止：端口 5230 上没别人了」，弹窗变「当前运行 0 项 / ○ Memos 轻量笔记 / 已停止」及「启动」按钮；远程启动 → 返回「已启动：端口 5230 上没别人了，接着起」并恢复运行中；远程重启 → 5 s 内返回「已重启」且保持运行；点「打开」→ 内置浏览器成功加载 `http://192.168.0.15:5230/` 的 Memos 登录页；跨机超时（二号机息屏/被其它应用抢占前台）显示中文超时提示。
- **回归**：升级后四机绑定关系保留；三号机、四号机当前无已登记服务，卡片显示「暂无登记」；旧版未上报兼容文案已实现（未用旧版本实机验证）。frp 按用户要求继续暂停，本版未改动、未测试。

## 截图

- `artifacts/3.5.8/peer-services-card.png`：一号机 V2055A 卡片显示运行 1 / 共 1 项服务与「管理服务（运行 1 / 1）」。
- `artifacts/3.5.8/peer-service-dialog.png`：管理「V2055A 2dd3」服务弹窗，Memos 运行中，提供打开 / 重启 / 停止。
- `artifacts/3.5.8/peer-service-stopped.png`：远程停止后的弹窗状态（当前运行 0 项，可启动）。
- `artifacts/3.5.8/peer-service-open.png`：内置浏览器打开二号机 Memos 登录页。

## Gitee

- 新建 Release `v3.5.8`（id `1482541`），上传 `apk-manifest.json`（4245888）、`apk.part0`（4245907）、`apk.part1`（4245917）、`apk.part2`（4245918）。
- 清理 v3.5.6 旧 APK 附件（4244479 / 4244483 / 4244488 / 4244489）腾出配额，保留最近两版 APK 附件 v3.5.7 / v3.5.8。
- `dist/app-update.json` 更新为 3.5.8 / 300（apkUrl 指向 v3.5.8 发布页）。
- `artifacts/_split.py` 指向 `build-358` / `apk-parts-3.5.8` / 3.5.8 / 300。