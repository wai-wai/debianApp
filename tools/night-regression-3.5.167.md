# 3.5.167 夜间真机回归与收尾：投屏失败原因识别 + 设备上次失败标记

日期：2027-01-01（初始），2027-01-02 五机收尾完成。主 App 3.5.167/458；接收端保持 1.0.33/34（不改不重发）。全程测试音量按静音/0 管理。

## 1. 已完成实证（2027-01-01）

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

## 2. 2027-01-01 阻塞（2027-01-02 已解除）

- 01-01 22:27 左右 Windows 外部 USB Hub 下游 4 台有线设备（2020ba9a、d803a8e7、KBUS、平板有线）同时从 PnP/adb 消失，`pnputil /restart-device` 因非提升令牌 `Access is denied`；平板无线随后离线；V2055A 无线在线但 vivo 人脸/双指上滑安全锁屏无法自动解锁，未升级。01-01 仅 2020 升级 3.5.167/458，2020 收尾 prefs/force-stop 待补。
- 2027-01-02 08:15 五台全部上线（2020 USB、d803 USB、KBUS USB、V2055A 无线 `.141`、平板无线 `.142`；平板 USB offline 未使用），以下补测全部完成。

## 3. 2027-01-02 五机收尾与最终核对

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 2020ba9a 清理注入手动测试设备 `cast_manual_devices.xml` → `items=[]`、删除 `cast_failure_hints.xml`、`cast_device_meta.xml` 移除 test manual keys | PASS | `_2020_manual_clean.xml`、`_2020_meta_clean.xml`、`final5-state-20270102.txt` |
| 2020ba9a `am force-stop com.agentos.vmprobe`，`pidof` 无主 App 进程；接收端 1.0.33 回首页前台 | PASS | `final_2020_recv_1.0.33.png`、`final5-state-20270102.txt` |
| 平板 HEY2 固定无线 `192.168.0.142:5555` 升级 3.5.167/458（荣耀风险勾选→继续安装→密码 250601→回车→安装成功完成） | PASS | `install-pad-main167-0202.log`、`_pad_chk.xml` |
| d803a8e7 升级 3.5.167/458（vivo 安全守护「继续安装」） | PASS | `install-d803-main167-0202.log` |
| KBUSQGGE998HH6R4 升级 3.5.167/458（vivo 安全守护「继续安装」） | PASS | `install-KBUS-main167-0202.log` |
| V2055A 固定无线升级 3.5.167/458（vivo 安全守护「继续安装」，未再尝试锁屏密码） | PASS | `install-V2055A-main167-0202.log` |
| 五台主 App 版本均 `3.5.167/458`；`base.apk` SHA-256 均 `b40429cb2add1ffa10ef994074f0eb81781e0b02af8aad3405462cee6b300034` | PASS 5/5 | `final5-sha-perms-20270102.txt` |
| 五台 manifest 声明权限 14 项无缺失、无新增（Android 13+ 系统隐式 `READ_MEDIA_*`/`ACCESS_MEDIA_LOCATION`/`GET_INSTALLED_APPS` 属系统自动映射） | PASS 5/5 | `final5-sha-perms-20270102.txt`、`_cmp_perms.py`、`permissions.txt` |
| 五台接收端 1.0.33 均运行、首页前台；`GET /desc.xml` 全部 HTTP 200（1780/1779/1788/1780/1792 B） | PASS 5/5 | `final5-desc-status-20270102.txt`、`final5-desc-*.xml` |
| 五台 STREAM_MUSIC 静音/Muted true、音量 0；电量 99/96/100/100/72% | PASS 5/5 | `final5-state-20270102.txt`、`final5-sha-perms-20270102.txt` |
| 五台最终接收端首页截图 | PASS 5/5 | `final_2020_recv_1.0.33.png`、`final_d803_recv_1.0.33.png`、`final_KBUS_recv_1.0.33.png`、`final_V2055A_recv_1.0.33.png`、`final_PAD_recv_1.0.33.png` |

## 4. 遗留/可选

- 01-01 USB Hub/锁屏阻塞已全部解除，五台均升级完成并完成最终核对与清理。
- 可选补拍：设备列表/切换弹窗/历史弹窗原生 UI 上的 `failureTag` 逐项截图尚未专门补拍；已有 API 设备列表（`fail-timeout-devices.log` 等）、首页中断卡截图（`01_2020_home_after_fail.png`、`02_2020_home_timeout_fail.png`）与 `cast_failure_hints.xml` 持久化证据，不影响验收。
- 接收端保持 1.0.33/34，无新 Release；本地 APK 与分卷保留在 `artifacts/3.5.167-main/` 与 `artifacts/apk-parts-3.5.167/`。
