# 夜间回归记录：主 App 3.5.164/455（中断续播会话持久化与跨重启切换接收端）

日期：2027-01-01（Asia/Shanghai）
范围：主 App 3.5.164/455；接收端保持 1.0.32/33，不改协议/权限，不重发。全程媒体音量 0/静音。

## 1) 主机测试（纯 JVM）
- `CastInterruptedSwitchHarness` 新增：116 PASS / 0 FAIL（`artifacts/3.5.164-main/cast-interrupted-switch-harness.log`）。
- 回归 `CastDeviceSwitchHarness`：63 PASS / 0 FAIL。
- 回归 `SenderRecoveryHarness`：117 PASS / 0 FAIL（`notification restoring Chinese text` 断言适配当前源变量名 `String t = restoring`，其余断言不变）。
- 回归 `ReconnectMiniBarHarness`：ALL RECONNECT/MINI-BAR HARNESS PASS。

## 2) 构建/权限/分卷
- clean 离线构建：`gradlew.bat --offline --init-script artifacts/_build35164.gradle clean :app:assembleDebug --no-daemon` → BUILD SUCCESSFUL in 1m 7s（`artifacts/3.5.164-main/build.log`）。
- APK：192,337,362 B；SHA-256 `35869739b64136e2b9d438f693c81555899a63f88e5703a452189dd84f938a71`；MD5 `d28cad807a2807776e8951a40e1d6e0a`；versionCode 455 / versionName 3.5.164，minSdk 26 / targetSdk 28。
- 权限：`aapt dump permissions` 与 3.5.163 完全一致（Compare-Object 空；14 项 requested，无新增危险权限，无 `.so`）。
- 分卷：`artifacts/apk-parts-3.5.164/` manifest + part0..11，本地重组校验一致。

## 3) 真机回归（2020ba9a 为主，2020/d803/V2055A/KBUS/平板在线）
### 3.1 3.5.163 旧 properties 快照 → 升级 3.5.164 → 迁移/重启显示
- 2020ba9a 在 3.5.163/454 上投 V2055A `matrix/v1.mp4`（队列 `v1.mp4`+`v2.mp4`，seq），Seek 6000ms，强制 `am force-stop com.agentos.castreceiver`；约 37s 重连超时进入 `interrupted`；检查设备旧文件 `files/cast_interrupted_session.properties`（1532 B）存在；随后 `am force-stop com.agentos.vmprobe` 杀主 App（`interrupt-35163-run.log` 7 PASS / 0 FAIL）。
- UI 模拟安装 3.5.164/455 覆盖升级（`install-2020.log`，保留应用数据）；桌面重开 MainActivity 后：旧 properties 已迁移并删除，生成 1954 B `files/cast_interrupted_switch.json`（含 `version:1/savedAtMs/interruptedAtMs/interruptReason/rememberedState/state/autoNextEnabled/pageHasNext/posMs/durMs/volume/volumeKnown/muted/histQueue` 等）；首页卡「投屏已中断：v1.mp4 · 原接收端 V2055A · 停在 00:06 / 01:20」+「切换设备续播」+「放弃续播」；`/api/cast/status` 返回 `interrupted=true / interruptedTitle=v1.mp4 / interruptedDevice=V2055A / interruptedPosMs=6000 / interruptedDurMs=80000 / interruptedQueueLength=2`（截图 `2020_after_upgrade_interrupted_card.png`）。
### 3.2 force-stop 主 App → 重开 → MainActivity 弹窗切换 d803
- 再次 `am force-stop com.agentos.vmprobe` 后重开，中断卡与 00:06 位置数据仍在（截图 `2020_after_force_stop_reopen.png`）。
- 点击「切换设备续播」弹窗列出 `vivo X21A（192.168.0.3）`、`AgentOS-V1986A（192.168.0.4）`、`AgentOS-HEY2（192.168.0.142）`，无原故障 V2055A（截图 `2020_switch_dialog_reopen.png`）；点击 vivo X21A 后 `switch-reopen-run.log` **10 PASS / 0 FAIL**：d803 SOAP `PLAYING`/URI `v1.mp4`、状态位置 6000ms、音量 0/静音 SOAP `(0,1)`、队列 `v1/v2` 保留、`nextRel=matrix/v2.mp4` 且 `nextPrefetched=true`、切换成功后 JSON 已清理、`interrupted=false / active=true`、停止后历史首条 `vivo X21A / v1.mp4 / matrix/v1.mp4`（截图 `2020_after_switch_d803.png`）。
### 3.3 最终版全新中断（音量 0 已知）→ force-stop → LanPortal /api/cast/switch 进程重启回退
- 最终 APK 上重新投 V2055A，Seek 6000ms，中断前状态 `volume=0 / volumeKnown=true / muted=true`；强制离线 V2055A 约 37s 后中断，检查 JSON：`posMs 6000 / volume 0 / volumeKnown true / muted true / autoNextEnabled true / histQueue 2 项`（验证音量保持修复）。
- `am force-stop` 主 App → 重开（内存中断上下文为空）→ `POST /api/cast/switch`（form `udn=d803`）返回 `{"ok":true,"message":"正在切换到 vivo X21A 继续播放…","deviceName":"vivo X21A","deviceIp":"192.168.0.3",...}`；`final-restart-lanportal-switch-run.log` **12 PASS / 0 FAIL**：d803 PLAYING、位置 6000ms、音量 0/静音 SOAP `(0,1)`、队列 `v1/v2`、下一项 `v2` 预载、成功后 JSON 清理。
### 3.4 放弃续播清理（最终 APK）
- 主 App 中断卡点击「放弃续播」后：卡片消失、按钮消失、`cast_interrupted_switch.json` 与旧 properties 均不存在、`/api/cast/status` `interrupted=false / active=false / lastEnd=null`；再次 `POST /api/cast/switch/abandon` 返回 `{"ok":true,"hadContext":false,"cleared":false,"message":"当前没有中断会话"}`（`abandon-final-run.log`；截图 `2020_final_before_abandon.png`、`2020_after_abandon.png`）。

## 4) 五机升级与最终一致状态（`final-device-verify.log/json`）
| 设备 | 主 App | versionCode | base.apk SHA-256 | 接收端 | desc.xml | 音量 | 前台/首页 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 2020ba9a (.7) | 3.5.164 | 455 | 35869739…938a71 | 1.0.32/33 | 200 | 0 | 接收端首页（已 force-stop 主 App） |
| d803a8e7 (.3) | 3.5.164 | 455 | 同上 | 1.0.32/33 | 200 | 0 | 接收端首页 |
| V2055A (.141) | 3.5.164 | 455 | 同上 | 1.0.32/33 | 200 | 0 | 接收端首页 |
| KBUS (.4) | 3.5.164 | 455 | 同上 | 1.0.32/33 | 200 | 0 | 接收端首页 |
| 平板 HEY2-W09 (.142) | 3.5.164 | 455 | 同上 | 1.0.32/33 | 200 | 0 | 接收端首页 |

- APK 权限清单与 3.5.163 完全一致；设备 dumpsys 差异仅为 Android 10/14/不同 ROM 对 `READ_EXTERNAL_STORAGE` 的平台自动映射（ACCESS_MEDIA_LOCATION/READ_MEDIA_*）。
- 已清理 2020 测试共享目录 `matrix/*`；五机主 App 已 force-stop，接收端前台默认首页；音量全部 0。

## 5) 剩余项/说明
1. 3.5.163 中断快照旧 properties 已自动迁移为 JSON 并清理；3.5.164 生命周期覆盖完成。
2. 发现并修复：断线重连期间接收端短暂不可达时 `refreshVolumeAsync` 失败会把已知 volume/volumeKnown 清空导致中断 JSON 丢失音量 0；3.5.164 改为读取失败保留最后已知音量/静音，最终版真机已确认 JSON `volume 0/volumeKnown true/muted true`。
3. 接收端保持 1.0.32/33 不重发；无协议改动。
4. Gitee Release `v3.5.164` 13 附件匿名逐卷校验通过：`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192337362 manifest_sha256=35869739...938a71`（manifest `4503688` + parts `4503693..4503736`）；已清理 v3.5.163 旧 13 附件。
5. 发版后按约定清理过期 `build-35163` 等构建目录与旧分卷临时目录，保留当前 `build-35164` 与 `apk-parts-3.5.164`。
