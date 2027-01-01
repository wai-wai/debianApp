# 夜间回归清单 3.5.163 / 454（2027-01-01 收口）

## 范围
主 App 3.5.163/454「投屏中断后切换接收端续播」主机 harness、clean 构建、真机播放态/暂停态中断续播与主 App UI 验证、五机升级一致性；接收端保持 1.0.32/33（不重发、无协议改动）。

## 逐项结果
| 项 | 设备/路径 | 结果 | 证据 |
| --- | --- | --- | --- |
| `CastDeviceSwitchPolicy` 主机 harness | 纯 JVM 63 项：候选过滤/排序/排除原故障、计划位置/音量/暂停/队列/历史、失败保留上下文、不自动切回、无候选文案、旧端降级 | **PASS 63/63** | `artifacts/3.5.163-main/cast-switch-harness.log` |
| 旧 `ReconnectMiniBarHarness` 回归 | 既有通知重连迷你条 harness | **PASS** | `artifacts/3.5.163-main/reconnect-minibar-harness.log` |
| clean 离线构建 3.5.163/454 | Gradle `--offline` + `_build35163.gradle` | **PASS** 1m8s；APK 192,337,362 B | `artifacts/3.5.163-main/build.log`、`badging.txt`、`permissions.txt` |
| Gitee v3.5.163 13 附件匿名逐卷校验 | 清理 v3.5.162 旧附件释放配额后上传 manifest+12 卷 | **PASS** `ALL_ATTACHMENTS_MATCH=True count=13` | `artifacts/3.5.163-main/release-verify.log`、`cleanup-35162.log`、`finish.log` |
| 真机中断续播（播放态，API） | 2020ba9a 3.5.163 → V2055A 1.0.32 force-stop 离线 → 重连超时中断 → 切 d803续播 | **PASS 17/17** 位置 6000ms、播放态、音量 0/静音、队列预载、历史记录 | `artifacts/3.5.163-main/switch-e2e-run.log`、`switch-e2e-results.json` |
| 真机中断续播（暂停态，主 App UI） | 2020ba9a 首页中断卡/候选弹窗 → 选 vivo X21A | **PASS 21/21** 保持 `PAUSED_PLAYBACK`、位置 6000ms、音量 0/静音、原端恢复不自动切回 | `artifacts/3.5.163-main/switch-ui-paused-run.log`、`2020_main_*.png` |
| 主 App 3.5.163/454 全设备升级 | 2020/d803/V2055A/KBUS/平板 UI 模拟安装 | **PASS** 五机 versionName/Code 与 base.apk SHA-256 全部一致 | `install-*.log`、`final-device-verify.log` |
| 接收端 1.0.32/33 保持 | 五机 | **PASS** versionName 1.0.32/Code 33，base.apk SHA-256 全部 `11096b57…3691cc`，12 项权限无危险 | `final-device-verify.json` |
| 升级后收尾与默认状态 | 五机 | **PASS** 接收端默认首页「就绪」、`desc.xml` HTTP 200、LanPortal 已停、音量 0 | `final-state.log`、`final-device-verify.log` |

## 真机证据摘要
- 2020ba9a → V2055A 接收端 1.0.32，播放 `matrix/v1.mp4`（队列 `v1+v2`），Seek 6000ms；强制停止 V2055A 接收端后 6s 内进入 `RECONNECTING`，约 25s 重连窗口超时转 `interrupted`；上下文保存 `v1.mp4 / V2055A / 6000ms / 80000ms / 队列 2 / 原因=投屏连接中断，已停止`。
- 播放态切 d803a8e7：SOAP `PLAYING`、URI `v1.mp4`、status `posMs=6000`、`volume=0/muted=true`、SOAP `(0,1)`、`nextRel=v2.mp4`、`nextPrefetched=true`；停止后历史首条 d803/v1.mp4。
- 暂停态经 MainActivity UI：中断卡中文显示标题/原设备/停留位置/暂停态/不会自动切回；弹窗列出 3 个在线候选无 V2055A；点击 vivo X21A 后 d803 SOAP `PAUSED_PLAYBACK`、位置 6000ms、音量 0/静音、预载保留；原 V2055A 恢复上线后仍保持 d803 paused，不自动切回。
- 接收端协议/版本未改动，不涉及接收端回归；主机侧不涉及新增危险权限、无新增 `.so`。

## 最终设备状态（2027-01-01 18:45–18:48 实测）
| 设备 | 主 App | 主 SHA-256 | 接收端 | 接收端 SHA-256 | 音量 | 状态 |
| --- | --- | --- | --- | --- | --- | --- |
| 2020ba9a (.7) | 3.5.163/454 | b060526672b226c14e57b727566f17d64ed7d310818f6f11379cac604021089d | 1.0.32/33 | 11096b579741d5e5f0a0c67925931cb1a9c4fcfb34d2fbd552f3edc26b3691cc | 0 | 接收端默认首页「就绪」 |
| d803a8e7 (.3) | 3.5.163/454 | 同上 | 1.0.32/33 | 同上 | 0 | 接收端默认首页「就绪」 |
| V2055A (.141) | 3.5.163/454 | 同上 | 1.0.32/33 | 同上 | 0 | 接收端默认首页「就绪」 |
| KBUS (.4) | 3.5.163/454 | 同上 | 1.0.32/33 | 同上 | 0 | 接收端默认首页「就绪」 |
| 平板 HEY2-W09 (.142) | 3.5.163/454 | 同上 | 1.0.32/33 | 同上 | 0 | 接收端默认首页「就绪」 |

## 剩余项/说明
1. 主 App 3.5.163 已发布并全设备升级；接收端保持 1.0.32/33 不重发，无协议改动。
2. Gitee 附件配额 1GB：上传 v3.5.163 前清理了旧 v3.5.162 的 13 个 APK 附件（Release 页面与说明保留），v3.5.163 13 附件已完成匿名逐卷校验。
3. OEM 息屏冻结属系统限制（V2055A OriginOS/平板 MagicOS/KBUS ColorOS），既有设置路径不变；本轮新增的 LanPortal/MainActivity 中断切换已验证可绕过冻结设备续播。
4. 已按要求清理 D 盘过期构建目录/旧分卷临时目录（保留当前 `build-35163`、`artifacts/apk-parts-3.5.163`）；后续发版继续顺手清理过期构建目录/分卷临时目录。
