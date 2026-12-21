# 3.5.8 · 多机服务总览与远程启停

日期：2026-12-20
版本：3.5.8 / versionCode 300

## 目标

1. 主控手机在「多机协同」的每张已绑定设备卡片上直接看到对方服务运行概况（运行数 / 登记总数 / 服务名）。
2. 每台在线设备增加「管理服务」入口：列出对方登记的全部服务与实时运行状态，可远程启动、停止、重启，并可在本机内置浏览器直接打开对方服务地址。
3. 所有新增能力走既有绑定令牌鉴权；端口与动作均做白名单校验，不开放任意命令执行；旧版本对方未上报服务列表时给出明确提示、互不影响。

## 技术实现

### A. 协议层（PeerManager.java）
- 新增数据类 `SvcInfo { name, port, running }`；`Peer` 增加 `volatile List<SvcInfo> services`，`/api/status` 解析对端 `services` 数组（旧版无此字段时为空列表）。
- `Host` 接口增加：
  - `List<SvcInfo> serviceList()`：本机 `myServices()` 逐条用 `portAlive(port)` 探测，返回名称、端口、运行态。
  - `void controlService(String port, String action, InstallDone done)`：仅允许 `start / stop / restart` 与已登记端口；启动/重启复用 `restartSvcCmd(s)`，停止复用 `stopSvcCmd(port, svcSigOf(s[3]))`；通过 `runner.submitSilent` 异步执行，完成后回调成功/失败与输出摘要。
- `/api/status` 增加 `services: [{name, port, running}]`（需 Bearer 令牌）。
- 新增 `POST /api/svc`（需 Bearer 令牌）：请求体 `{"port":"8088","action":"restart"}`；校验端口为登记过的数字端口、动作在白名单内；等待本机执行完成（最长 20 秒）后返回 `{ok, message}`；超时/未登记/无启动命令返回明确错误文案。
- 主控端新增 `serviceAction(Peer p, String port, String action, SvcActionListener l)`：后台线程调用 `/api/svc`（25 秒超时），执行后立即 `refreshPeerSync(p)` 刷新服务状态，再回调结果。

### B. 界面层（MainActivity.java）
- `Host` 实现补齐 `serviceList()` 与 `controlService(...)`；`controlService` 在后台线程直接复用现有服务启停命令与 `TaskRunner`，不依赖界面在前台。
- `buildPeerCard`：在线设备增加「服务：运行 x / 共 y 项 · 服务名…」摘要；新增「管理服务」按钮（在线时显示）。
- `showPeerServices(PeerManager.Peer p)`：弹窗内按行列出服务（绿点运行 / 灰点已停止），每行提供「打开」（仅运行中，用内置浏览器打开 `http://对端IP:端口/`）、「重启」或「启动」、「停止」；点击后行内显示执行中，完成后自动刷新服务运行态并更新卡片。
- 卡片摘要与弹窗都兼容旧版对方（未上报服务时提示需要 3.5.8+，不显示可执行动作）。

### C. 版本与文档
- `build.gradle.kts`：`versionCode 299 → 300`，`versionName 3.5.7 → 3.5.8`。
- 新增本规划、`tools/release-3.5.8.md`、3.5.8 截图；README 末尾追加 3.5.8 小节；`dist/app-update.json` 更新；`artifacts/_split.py` 指向 3.5.8/300。

## 验收

1. 四台真机（Android 8 / 9 / 12 / 14）安装 3.5.8 / 300。
2. 一号机已绑定卡片显示三台设备的服务运行计数与名称摘要。
3. 一号机打开某台设备「管理服务」，能远程停止一个正在运行的服务（状态变灰、卡片运行数减 1），再远程启动恢复（状态变绿、运行数恢复）；远程重启可用；「打开」能进到对方服务页面。
4. `POST /api/svc` 无令牌返回 401；未登记端口/非法动作返回 400 且不执行命令。
5. 旧版本对方未上报 services 时卡片提示未上报，不崩溃、不影响原有分发/差集功能。
6. frp 继续暂停，本版不改动。

## 发版

- 清理 v3.5.6 APK 附件腾出仓库 1GB 配额，保留 v3.5.7 与 v3.5.8 两版分卷附件；提交只 add 预期文件。