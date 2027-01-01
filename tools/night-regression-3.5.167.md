# 3.5.167 夜间真机回归与遗留：投屏失败原因识别 + 设备上次失败标记

日期：2027-01-01。主 App 3.5.167/458；接收端保持 1.0.33/34（不改不重发）。全程测试音量按静音/0 管理。

## 1. 已完成实证

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 2020ba9a 升级 3.5.167/458（原 3.5.166/457） | PASS | `artifacts/3.5.167-main/install-2020-main167.log` |
| 2020 → 黑洞 IP 手动设备 `10.255.255.1:49152` 真实超时 | PASS `TIMEOUT_FROZEN` | `fail-timeout-response.log` |
| 状态 `lastEnd.detail/advice` 中文引导（不泄露堆栈） | PASS | `fail-timeout-response.log` |
| 设备列表 `failureTag=上次连接超时 · 刚刚 · 可能被系统后台冻结` | PASS | `fail-timeout-devices.log` |
| 失败标记持久化 `cast_failure_hints.xml` | PASS | `_2020_failure_prefs_timeout.xml` |
| 首页中断卡「失败提示：连接超时，接收端可能被系统后台冻结…」+ 保留切换/放弃入口 | PASS（截图） | `02_2020_home_timeout_fail.png`、`02_2020_home_timeout_fail.xml` |
| 2020 → 拒绝端口 `192.168.0.254:49152` 分类 `REFUSED` | PASS | `fail-start-response.json`、`fail-devices-after.log`、`01_2020_home_after_fail.png` |
| 平板接收端 force-stop 后投屏失败 `ConnectException`、标记出现 | PASS `REFUSED` | `fail-pad-offline.log`、`fail-pad-after-relaunch-devices.log` |
| 重启平板接收端后投屏成功 `PLAYING`，同设备 `failureTag` 清除 | PASS | `success-clear-pad.log` |
| 主机 `CastFailureHintPolicyHarness` | 168 PASS / 0 FAIL | `cast-failure-hint-harness.log` |
| 回归 `CastDeviceSwitchHarness` / `CastInterruptedSwitchHarness` / `CastHistorySwitchHarness` / `CastSenderIdentityHarness` | 63/116/107/25 全 PASS、0 FAIL | 对应 `*-harness.log` |
| clean 离线构建 + 12 分卷 + Gitee v3.5.167 13 附件匿名逐卷 | PASS | `build.log`、`split.log`、`release-verify.log`（`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192386514`） |

## 2. 未完成/阻塞（2027-01-01 22:27 起）

- **USB Hub 下游 4 台有线设备同时掉线**：2020ba9a、d803a8e7、KBUSQGGE998HH6R4、平板有线（A3FEUN4104H03842）从 Windows PnP 与 `adb devices` 同时消失；`Get-PnpDevice` 仅剩 USB Hub/键鼠，Android USB 设备不存在；`pnputil /restart-device USB\VID_05E3&PID_0610\5&745DB0D&0&1` 返回 `Access is denied`（当前 PowerShell 非提升令牌）。未做任何重启/禁用系统设备的高风险绕过。
- 平板无线 `192.168.0.142:5555` 随后也离线（LAN ping 不通，可能 Wi-Fi 休眠/屏幕状态），暂无法重连。
- V2055A 固定无线 `192.168.0.141:5555` 保持在线（电量 100、音量测试前后已置 0/静音，但最终需复核），因 vivo 人脸/双指上滑安全锁屏无法无人值守解锁：`wm dismiss-keyguard`、锁屏禁用设置、`input swipe`、单/双 `UiAutomator` 注入均未解除；UI 安装停在系统安装确认页，未升级（当前仍 3.5.166/457 + 接收端 1.0.33/34）。
- 2020ba9a 因 adb 掉线未收尾：主 App 3.5.167 仍在后台/前台残留，首页为中断卡状态；接收端未强制切回首页；注入的手动测试设备（`cast_manual_devices.xml` 中 `离线测试设备`、`超时测试设备`）与 `cast_failure_hints.xml` 测试记录未清理（测试前备份 `_2020_manual_prefs_before.txt`，原为空 `items=[]`）。LanPortal 当前已停止投屏（音量已置 0/静音后停止），2020 接收端进程仍存活（`/desc.xml` 正常）。

## 3. 待 USB/设备恢复后的补测清单

1. 恢复 Windows USB Hub 后对 d803a8e7、KBUS、平板、V2055A 安装 `artifacts/3.5.167-main/AgentOS-3.5.167-debug.apk`，核对五台主 App 版本 3.5.167/458、`base.apk` SHA-256 一致（`b40429cb…300034`）、权限 14 项无新增、媒体音量 0/静音。
2. 2020ba9a：`run-as` 恢复 `cast_manual_devices.xml` 为 `items=[]`，清空 `cast_failure_hints.xml`（或删除测试 key），确认主 App force-stop、接收端 1.0.33 首页前台、`/desc.xml` 200、音量 0。
3. 补拍五台最终接收端首页截图（`final_*_recv_1.0.33.png`），并把五机核对结果回填 `tools/release-3.5.167.md` / `README.md` / `dist/app-update.json`。
4. 可选：在真机再次验证「设备列表/切换弹窗/历史弹窗」原生 UI 上的失败标记逐项截图；目前已完成 API 设备列表、首页中断卡与持久化实证。
