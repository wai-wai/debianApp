# 3.5.31 内网服务台电脑端服务启停与重启规划

## 背景
3.5.28 的电脑访问中心只能展示「正在跑的服务」链接；服务停止后电脑端看不到，也没法从电脑上重新拉起。手机当小服务器时，常见操作就是电脑浏览器里直接重启/停止/启动某个服务。App 已有 `peerControlLocalService(port, action, done)`（3.5.8 起用于已绑定设备远程控制），本机端口鉴权、启停命令、维护暂停 `peer_hold`、守夜恢复逻辑都已具备，可直接复用。

## 方案
- **`LanPortal.Host` 协议扩展**：
  - `List<String[]> services()`：每项 `{名称, 端口, 运行中(1/0), 手动暂停(1/0)}`，由 App 实时探测端口与读取 `peer_hold`。
  - `void controlService(String port, String action, ServiceAction done)`：转给 `peerControlLocalService`，`action` 支持 `start` / `stop` / `restart`。
- **`LanPortal.java`**：
  - 首页新增「服务控制（电脑端直接启停）」区：列出全部已登记服务，显示状态胶囊（运行中 / 已停止 / 手动暂停）与操作按钮（运行中给「重新启动」「停止」，已停止给「启动」）；停止按钮带二次确认，提交后按钮禁用防重复。
  - 新增 `POST /services/control`（表单 `port`、`action`）：Basic Auth 保护；校验端口格式、动作合法且端口属于已登记服务（未知端口 404）；调用 `controlService` 并用 `CountDownLatch` 最多等待 25 秒，完成后 303 回首页 `/?msg=...#svc-<port>`；首页顶部显示操作结果横幅（失败类文案标黄）。
  - `GET /api/status` 增加 `services` 数组（`name` / `port` / `running` / `held`）方便自动化核验。
  - 首页文案与页脚补充电脑端可启停服务说明。
- **`MainActivity.java`**：新增 `lanPortalServices()`，Host 实现两个新方法，复用 `myServices()`、`portAlive()`、`peer_hold` 与 `peerControlLocalService`。
- **界面**：不新增 App 页面；版本升到 `versionCode 323` / `versionName 3.5.31`。

## 验证要点
- 五号机 `2020ba9a` 安装 3.5.31 / 323：
  - `/api/status` 返回 `services` 列表；首页 HTML 含「服务控制」、启停按钮和确认脚本。
  - 无认证 POST `/services/control` 返回 401；错误端口 400、未知端口 404、不支持动作 400。
  - 选一条在线轻量服务：POST `stop` → 303 带成功消息、`/api/status` 该服务 `running=false` 且 `held=true`、设备端口 `curl` 连接被拒；POST `start` → 303、`running=true`、`held=false`、端口恢复监听；POST `restart` → 303 且服务恢复运行。测试完成后服务保持运行。
  - 首页服务控制区显示该服务状态与操作按钮；截图一张（含服务控制卡片与操作按钮）。
- 其余手机晚上统一回归；三号机锁屏未装、四号机离线、WiFi 机跳过，frp 保持暂停。

## 实施结果（2026-12-21）
- 代码：`LanPortal.Host` 新增 `services()` 与 `controlService()`；首页新增「服务控制（电脑端直接启停）」区（状态胶囊 + 重新启动/停止/启动按钮，停止二次确认、提交后禁用防重）；新增 `POST /services/control`（Basic Auth，参数校验，未知端口 404，最多等待 25 秒，303 回首页 `/?msg=...#svc-端口` 并展示结果横幅）；`/api/status` 增加 `services` 数组。`MainActivity` 新增 `lanPortalServices()` 并复用 `peerControlLocalService`。另修掉未认证 POST 关闭连接前不读请求体导致客户端 Connection reset 的问题（`drainBody`）。
- 构建：`build-3531/app/outputs/apk/debug/app-debug.apk`，191,672,180 B，sha256 `1ad45da45ab7a0fba9a9751207d1bde32683c81f5eefb36d1e81e2711159fa8e`。
- 五号机 `2020ba9a`（3.5.31 / 323）真机验证 14 项全过：无认证首页与 POST 均 401；`/api/status` 返回 17 项服务；错误端口 400、未知端口 404、不支持动作 400；以 ntfy（8093）实测停止 303 → `running=false / held=true` 且端口连接被拒，首页卡片显示「手动暂停」与「启动」；启动 303 → `running=true / held=false` 且端口恢复监听；重启 303 且服务恢复运行，返回消息分别含「已停止 / 已启动 / 已重启」。测试后 ntfy 保持运行。
- 截图：`artifacts/3.5.31/service-control.png`（内网服务台首页，服务控制区展示运行中/已停止胶囊与启停按钮）。
- 本轮仅五号机在线验证，其余设备晚上统一回归。