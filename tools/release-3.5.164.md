# 3.5.164 / 455 发布与收口记录（2027-01-01）

## v3.5.164（versionCode 455）中断续播会话持久化与跨重启切换接收端

### 新功能
- **中断会话私有 JSON 持久化**：新增纯 JVM `CastInterruptedSwitchStore`（`files/cast_interrupted_switch.json`，version 1，24h TTL，原子 tmp→替换），持久化媒体 URL/页面 URL/标题/位置/时长/队列（最多 100 项）/音量/静音/AutoNext/页面下一集线索/播放暂停态/历史线索/时间戳/原接收端与代理恢复线索；不写敏感日志；覆盖触发中断（save）、切换失败（keep）、切换成功/手动放弃/显式停止/新投屏/过期（clear）全生命周期；损坏、空、未知版本、缺字段、IO 异常安全降级清理不崩溃。
- **3.5.163 旧快照自动迁移**：读取到旧 `cast_interrupted_session.properties` 时自动校验新鲜度并迁移为 `cast_interrupted_switch.json` 后删除旧文件；旧文件已过期/损坏一并清理，避免旧中断卡幽灵残留。
- **跨进程重启恢复**：主 App 进程被 `am force-stop`/被杀重启后，首页「投屏已中断」卡与 LanPortal 中断面板从 JSON 重新显示标题/原设备/位置/暂停态；重新搜索在线候选（排除原故障设备），重新获取/回退 token 与共享文件直连代理；选择新接收端后恢复位置/队列/音量静音/播放暂停态/AutoNext 线索；原共享文件代理重建失败给出中文原因并保留上下文可重试；不自动切回原设备。
- **手动放弃续播**：主 App 中断卡新增「放弃续播」按钮；LanPortal 中断面板新增「放弃续播」按钮与 `POST /api/cast/switch/abandon`（幂等，无上下文返回中文提示）；清理 JSON/旧 properties/内存中断态/旧 `lastEnd`，保留历史记录。
- **音量/静音中断保持修复**：断线重连/接收端短暂不可达时不把已读到的真实音量/静音清成未知，中断 JSON 保存 `volume 0 / volumeKnown true / muted true`，切换新接收端后继续同步 0/静音。
- **兼容性**：接收端保持 1.0.32/33，不改协议/端口；主 App 权限清单与 3.5.163 完全一致（aapt 14 项 uses-permission 无新增危险权限、无 `.so`）。

### 主机测试（纯 JVM）
- 新增 `CastInterruptedSwitchHarness`：**116 PASS / 0 FAIL**（`artifacts/3.5.164-main/cast-interrupted-switch-harness.log`）——JSON round-trip/转义/队列截断 100/缺字段默认/损坏/空/未知版本/缺失字段/IO 错误分类/24h TTL 边界/过期与损坏自动清理/旧 properties 迁移/损坏 JSON 回退旧版/生命周期事件与落盘/AutoNext/pageHasNext 传递/候选过滤排序/不自动切回/失败保留上下文。
- 回归 `CastDeviceSwitchHarness`：**63 PASS / 0 FAIL**；`SenderRecoveryHarness`：**117 PASS / 0 FAIL**（`notification restoring Chinese text` 校验适配当前通知变量名 `t`，语义不放宽）；`ReconnectMiniBarHarness`：**全通过**（日志均在 `artifacts/3.5.164-main/`）。

### 真机验证（2027-01-01，全程媒体音量 0/静音）
1. **3.5.163 旧快照 → 升级迁移 → 跨重启切换**：2020ba9a 在 3.5.163/454 投 V2055A `v1.mp4`（队列 `v1.mp4`+`v2.mp4`），Seek 6000ms 后强制离线 V2055A 接收端 → 重连超时进入中断并写旧 `cast_interrupted_session.properties`（1532B）；`am force-stop` 主 App → UI 模拟安装 3.5.164/455 保留数据 → 重开首页中断卡显示「投屏已中断：v1.mp4 · 原接收端 V2055A · 停在 00:06 / 01:20」；旧 properties 已删除并迁移为 1954B `cast_interrupted_switch.json`（`interrupt-35163-run.log` 7 PASS/0 FAIL，截图 `2020_after_upgrade_interrupted_card.png`）。
2. **再次 force-stop/reopen + 主 App UI 选择切换**：重开后中断卡与位置数据仍在（截图 `2020_after_force_stop_reopen.png`）；点击「切换设备续播」弹窗列出 `vivo X21A`/`AgentOS-V1986A`/`AgentOS-HEY2`，无原故障 V2055A（截图 `2020_switch_dialog_reopen.png`）；选 d803 后 **10 PASS / 0 FAIL**：PLAYING、位置 6000ms、音量 0/静音、队列保留、`v2.mp4` 预载、切换后 JSON 清理、历史记录 d803（`switch-reopen-run.log`、`2020_after_switch_d803.png`）。
3. **最终版全新中断 → force-stop 进程重启 → LanPortal `/api/cast/switch` 回退路径**：最终 APK 中断 JSON 持久化 `posMs 6000 / volume 0 / volumeKnown true / muted true / autoNextEnabled true / histQueue 2 项`；force-stop 主 App 后重新打开，在内存上下文为空时 `POST /api/cast/switch` 返回「正在切换到 vivo X21A 继续播放…」并成功恢复：**12 PASS / 0 FAIL**（PLAYING、位置 6000ms、音量 0/静音 SOAP `(0,1)`、队列/下一项预载、成功后 JSON 清理；`final-restart-lanportal-switch-run.log`）。
4. **放弃续播清理**：主 App 中断卡点击「放弃续播」→ 卡片消失、`cast_interrupted_switch.json` 与旧 properties 均不存在、状态 `interrupted=false / lastEnd=null`；再次 `POST /api/cast/switch/abandon` 返回 `{"ok":true,"hadContext":false,"cleared":false,"message":"当前没有中断会话"}`（`abandon-final-run.log`，截图 `2020_final_before_abandon.png`、`2020_after_abandon.png`）。

### 构建与校验
- clean 离线构建：`gradlew.bat --offline --init-script artifacts/_build35164.gradle clean :app:assembleDebug --no-daemon` → BUILD SUCCESSFUL in 1m7s（`artifacts/3.5.164-main/build.log`）。
- APK：`AgentOS-3.5.164-debug.apk`，192,337,362 B；SHA-256 `35869739b64136e2b9d438f693c81555899a63f88e5703a452189dd84f938a71`；MD5 `d28cad807a2807776e8951a40e1d6e0a`；versionCode 455 / versionName 3.5.164，minSdk 26 / targetSdk 28。
- 分卷：`artifacts/apk-parts-3.5.164/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，16MiB/卷），本地重组校验一致。
- 权限清单与 3.5.163 完全一致（aapt diff 为空；无新增危险权限、无 `.so`）。
- 接收端：保持 `castreceiver-v1.0.32`（1.0.32/33）不重发。

### Gitee Release 与附件
- Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.164`（标题：`v3.5.164 中断续播会话持久化 + 跨重启切换接收端发版`）。
- 上传前清理 v3.5.163 的旧 13 个 APK 附件（Release 页面保留；`cleanup-35163.log` 剩 0）。
- v3.5.164 13 个附件：manifest `4503688` + part0..11 `4503693,4503696,4503698,4503699,4503701,4503704,4503708,4503714,4503719,4503724,4503729,4503736`（`release-submit.log`、`upload.log`、`finish.log`）。
- 匿名逐卷校验：`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192337362 manifest_sha256=35869739b64136e2b9d438f693c81555899a63f88e5703a452189dd84f938a71`（`artifacts/3.5.164-main/release-verify.log`）。

