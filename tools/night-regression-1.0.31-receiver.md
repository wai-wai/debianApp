# 接收端 1.0.31/32 真机回归记录（2027-01-01）

环境：在线五台（USB：2020ba9a、KBUS、d803a8e7、平板 A3FEUN4104H03842；无线：V2055A `192.168.0.141:5555`），媒体音量全程 0/静音；主 App 保持 3.5.162/453 不重发。真机验证选取 2020ba9a、d803a8e7、V2055A 三台升级 1.0.31/32；KBUS 与平板保持 1.0.30/31。

## 功能验证

1. **2020ba9a 安装与预发布检查 PASS**：UI 模拟安装 1.0.31/32（`继续安装` @540,2208，`lastUpdateTime=2027-01-01 15:23:55`），`base.apk` SHA-256 `08c24986…8bafb` 与发布包一致；桌面「工具」文件夹启动后上滑到「检查更新」卡片，点击「检查更新」成功，弹窗「检查更新 / 当前版本：v1.0.31 / Gitee 最新：v1.0.30 / 已是最新版本。」；关闭后卡片「当前版本：v1.0.31 · 上次检查：01-01 15:25 / 已是最新版本（检查于 01-01 15:25）」；证据 `artifacts/castreceiver-1.0.31/2020_check_prerelease.png`、`2020_check_prerelease_dialog.png`、`2020_updatecard_after_latest.png`。
2. **2020ba9a 断网中文错误与恢复重试 PASS**：开启飞行模式并 `svc wifi disable; svc data disable`，`ping gitee.com` 失败；点击检查弹窗「检查更新失败 / 网络不可用或无法连接 Gitee，请检查网络后重试」+「关闭 / 重试」，应用不崩溃；恢复 `cmd connectivity airplane-mode disable; svc wifi enable; svc data enable` 后点击「重试」成功显示已是最新版本，Wi-Fi `192.168.0.7` 恢复、音量 0；证据 `2020_offline_error.png`、`2020_offline_error.xml`、`2020_retry_success.png`。
3. **d803a8e7 安装与预发布检查 PASS**：锁屏后用 PIN `900318` 数字键盘解锁；UI 模拟安装 1.0.31/32（`lastUpdateTime=2027-01-01 15:29:47`），`base.apk` SHA-256 一致；点击检查成功，弹窗「当前版本：v1.0.31 / Gitee 最新：v1.0.30 / 已是最新版本。」；证据 `d803_check_prerelease.png`。
4. **V2055A 安装、10 秒超时中文错误与重试成功 PASS**：UI 模拟安装 1.0.31/32（`lastUpdateTime=2027-01-01 15:31:01`），`base.apk` SHA-256 一致；首轮检查在 10 秒读取超时后弹窗「检查更新失败 / 连接 Gitee 超时（10 秒），请检查网络后重试」+「关闭 / 重试」；点击「重试」12 秒内成功，显示「当前版本：v1.0.31 / Gitee 最新：v1.0.30 / 已是最新版本。」；证据 `V2055A_check_prerelease.png`。
5. **发布后三台复查最新版本识别 PASS**：Gitee Release `castreceiver-v1.0.31` 发布且匿名附件校验通过后，2020ba9a、d803a8e7、V2055A 再点「检查更新」，均显示「当前版本：v1.0.31 / Gitee 最新：v1.0.31 / 已是最新版本。」；证据 `2020_postrelease_check.png`、`d803_postrelease_check.png`、`V2055A_postrelease_check.png` 与 `ui_*_postdialog.xml`；2020/d803 关闭弹窗后卡片截图 `2020_postrelease_card.png`、`d803_postrelease_card.png`。
6. **单位/构建**：`:domain:test` 245 tests / 0 failures / 0 errors（30 XML；新增 `UpdateCheckPolicyTest` 19 例，旧 226 零回归）；clean 离线构建 2m 8s；aapt 12 项权限与 1.0.30 完全一致，无危险权限，无 `.so`；证据 `artifacts/castreceiver-1.0.31-build.log`、`castreceiver-1.0.31-domaintest.log`、`verify-all-1.0.31.log`。

## 全设备最终状态（`artifacts/castreceiver-1.0.31/final-state-1.0.31.log`）

| 设备 | 接收端 | base.apk SHA-256 | HTTP `/desc.xml` | FGS / WakeLock | 媒体音量 | 电量/状态 |
|---|---|---|---|---|---|---|
| 2020ba9a | 1.0.31/32 | 08c24986…8bafb | 200 | FGS true；`ScreenOffKeepAlive` ACQ | 0 | 100% Awake |
| d803a8e7 | 1.0.31/32 | 08c24986…8bafb | 200 | FGS true；`ScreenOffKeepAlive` ACQ | 0 | 82% Awake |
| V2055A | 1.0.31/32 | 08c24986…8bafb | 200 | FGS true（types=00000002）；`ScreenOffKeepAlive` ACQ | 0 | 100% Awake |
| KBUS | 1.0.30/31（本轮未升级） | 52e43e1c…c05c | 息屏被 ColorOS 冻结暂不可达（1.0.30 已验证） | FGS true；息屏冻结期间锁释放（OEM 限制） | 0 | 100% Asleep/锁屏 |
| 平板 A3FEUN4104H03842 | 1.0.30/31（本轮未升级） | 52e43e1c…c05c | 200 | FGS true（types=00000002）；`ScreenOffKeepAlive` ACQ | 0 | 93% 充电中 |

主 App 五机均 3.5.162/453 未改动。

## 剩余 / 说明

- 本轮按要求仅升级并真机验证 2020ba9a、d803a8e7、V2055A 三台；KBUS 与平板保持 1.0.30/31，后续可统一升级 1.0.31（无阻塞缺陷）。
- 「发现新版本」弹窗的「打开下载页/复制下载链接」未能在真机触发（当前版本即最新），按钮逻辑已编译，更新说明纯文本/版本比较/错误分类由 `UpdateCheckPolicyTest` 19 例覆盖；待后续有较新版本发布时真机回归。
- 默认仅手动检查，无自动轮询/自动下载/自动安装；不新增危险权限、无 `.so`、无新依赖；匿名请求不打印敏感头。
- OEM 息屏 freezer 冻结仍为系统限制，1.0.30 检测/提醒/恢复语义不变；测试后各设备媒体音量保持 0。
