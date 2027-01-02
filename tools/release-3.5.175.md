# v3.5.175（versionCode 466）发版记录 — 接收端屏蔽 403 识别与发送端中文提示

日期：2027-01-02。主 App `3.5.175/466`；配套接收端 `1.0.38/39`（`castreceiver-v1.0.38`，SHA-256 `f9f87c7bc351c08b314d9c0d5c0c684eddb4d3123841456adb96ae3b92521dc8`）。协议/端口/权限集合不变，测试全程媒体音量 0。

## 1. 产物

| 项目 | 值 |
| --- | --- |
| APK | `AgentOS-3.5.175-debug.apk`，192,452,050 B |
| version | 3.5.175 / 466，minSdk 26 / targetSdk 28 |
| SHA-256 | `142b3c9c29e45f4ea5caf22806ea606f079645076e5a59a79913e37e94d12e87` |
| MD5 | `caee14e8c168267a100a0faaf86da37b` |
| 权限 | manifest 14 项核心权限不变（设备请求 15–19 项，系统隐式媒体权限）；无新增危险权限、无 `.so` |
| 分卷 | `artifacts/apk-parts-3.5.175/`：`apk-manifest.json` + `apk.part0..11`（12 卷，16 MiB/卷，末卷 7,902,674 B），本地重组校验一致 |
| 构建 | `gradlew.bat clean :app:assembleDebug --offline --console=plain` 成功（`artifacts/3.5.175-main/clean-build.log`） |
| Gitee Release | `v3.5.175`，13 附件，IDs `4521903,4521904,4521907,4521910,4521913,4521921,4521931,4521933,4521935,4521936,4521938,4521941,4521942` |

## 2. 改动摘要

- `CastFailureHintPolicy` 新增 `SENDER_BLOCKED` 分类与中文提示「接收端已屏蔽本机，请在接收端首页『屏蔽名单/管理』解除后再试」；识别 `sender_blocked`/`本机已被接收端屏蔽`/`接收端已屏蔽本机`/`已屏蔽本机`/`屏蔽名单`；普通 403 仍为 `OTHER`，旧 404/405/500/501 仍为 `PROTOCOL_UNSUPPORTED`；成功清除标记。
- `DlnaSender.callRaw`：HTTP 403 + body 命中屏蔽标记时写 `HTTP 403 sender_blocked 本机已被接收端屏蔽`；新增 `isSenderBlockedBody(String)`；旧接收端兼容。
- `CastSeekPolicy`/`CastVolumePolicy` 失败分类优先返回完整中文屏蔽提示；`CastService.failureNotice()` 统一暂停/继续失败提示；`CastDeviceSwitchPolicy`/`CastHistorySwitchPolicy.failureMessage` 对 blocked 追加解除提示；`MainActivity.onCastNotice` Toast 条件覆盖「屏蔽」；`CastDiagnosticsPolicy` 增加 `SENDER_BLOCKED -> 已被接收端屏蔽本机`。
- 通知动作、换设备/中断/历史续播/睡眠定时/画面字幕/音量/队列/诊断保持既有语义；接收端保持 1.0.38/39。

## 3. 主机测试与 clean 构建

- 新增 `CastBlockedHintHarness` **81 PASS / 0 FAIL**（`artifacts/3.5.175-main/CastBlockedHintHarness.log`）。
- 回归 9 个既有 harness：FailureHint 168、ReceiverPrefs 218、Favorite 100、SleepTimer 275、DeviceSwitch 63、InterruptedSwitch 116、HistorySwitch 107、SenderIdentity 25、Diagnostics 213；合计 **1366 PASS / 0 FAIL**。日志均在 `artifacts/3.5.175-main/*.log`。
- clean 离线 APK 192,452,050 B；12 分卷 + manifest；权限 14 项不变；APK 内容/设备 base.apk SHA-256 与发布包一致。

## 4. 真机 E2E（KBUS 3.5.175/466 → V2055A 接收端 1.0.38/39，音量 0）

证据：`artifacts/castreceiver-1.0.38/device/block-e2e.log`、`block-e2e-run6.log`、`receiver-logcat-sender-blocked.log`；截图 `22_a_v2055a_manage_dialog.png`、`23_a_v2055a_block_confirm.png`、`25_a_v2055a_manage_blocked_list.png`、`26a_v2055a_still_playing_after_block.png`、`25_kbus_blocked_seek_toast.png`、`25b_kbus_blocked_pause_toast.png`、`25c_kbus_blocked_newcast.png`、`27_a_v2055a_manage_unblock_dialog.png`、`30_kbus_recovered.png`、`31_v2055a_relaunch_block_retained.png`、`32_b_v2055a_clear_confirm.png`、`34_v2055a_final_home.png`。

- 自动化 `block_e2e.py` **40 PASS / 0 FAIL**。关键流程：活动播放 `clip.mp4` 时通过接收端首页「屏蔽名单/管理」屏蔽最近来源 V1986A（192.168.0.4）；执行 Seek（+15000ms）与暂停：本地发送端 API 返回 HTTP 502 中文屏蔽提示，状态 `lastError/seekError` 带提示，接收端保持 PLAYING、位置不变、`volume=0`；接收端 logcat 记录 `403 sender_blocked action=Seek/Pause`。
- 新投屏：活动停止后再次屏蔽，KBUS `/api/cast/start` 异步失败，UI 显示「投屏已中断：clip2.mp4 · 原接收端 V2055A」+ 完整中文屏蔽提示；状态 `interrupted=true`、`interruptedReason=接收端投递失败：SetAVTransportURI 失败：HTTP 403 sender_blocked 本机已被接收端屏蔽`；接收端 logcat 记录 `SetAVTransportURI`/`Stop` 403；未创建播放会话。
- 解除/重启/清空：解除后首页恢复显示可屏蔽最近来源，播放保持、Seek 立即 HTTP 200 成功；force-stop 重开名单仍在并继续拒绝新投屏且显示中文提示；清空名单后新投屏成功。
- GET 可用：`/desc.xml` 200/1780B、`/__agentos/player-prefs` 200/305B、`/__health`（带 `X-AgentOS-Health`）200/2B。接收端全程 `volume=0`。

## 5. 设备升级与最终核对

证据：`artifacts/3.5.175-main/final-verify-3.5.175.log`（5 台物理在线）。

| 设备 | 主 App | 接收端 | 结果 |
| --- | --- | --- | --- |
| KBUS（V1986A，API31/arm64） | 3.5.175/466 SHA 匹配、14 权限子集 PASS | 1.0.38/39 SHA 匹配、12 权限、Muted+0、desc 200 | PASS |
| V2055A（API34/arm64） | 3.5.175/466 SHA 匹配、14 权限子集 PASS | 1.0.38/39 SHA 匹配、12 权限、Muted+0、desc 200 | PASS |
| PAD HEY2-W09（API34/arm64） | 3.5.175/466 SHA 匹配、14 权限子集 PASS（荣耀确认+密码 250601） | 1.0.38/39 SHA 匹配、12 权限、Muted+0、desc 200 | PASS |
| PE-TL10（API23/armeabi-v7a） | 保留 3.6.78/377，不装主 App | **仍 1.0.37/38**：停留加密锁屏，`adb install`/`pm install` 均 `INSTALL_CANCELED_BY_USER`，待解锁后补装 1.0.38；旧版 desc 200 | 待补 |
| 乐视 X500（API23/arm64） | 保留 3.6.94/393，绝不触碰 | 1.0.38/39 SHA 匹配、12 权限、speaker0、desc 200 | PASS（仅接收端） |
| 2020ba9a / d803a8e7 | ADB 离线，未升级核对；d803 LAN `192.168.0.3:49152/desc.xml` 200 | 待上线补核对 | 待补 |

## 6. Gitee Release、配额与历史资源

- 发布前 Gitee `smalleryuan/*` 与 API 曾 502（21:17 左右），恢复后通过 CDP 登录会话（API 匿名仍 403 rate limit）枚举编辑表单：`lib=1`（ID 4517827）、`tpl=19`（pairdrop ID 4517819）、`rootfs=3`（ID 4259033/4259040/4259044）、`v3.5.174=13`（ID 4519718…4519741）、`castreceiver-v1.0.37=2`（ID 4517264/4517267）；`v3.5.173=0`。
- 先本地保留 `v3.5.174`、`v1.0.37` 备份（APK/manifest/SHA 均在 `artifacts/3.5.174-main/`、`artifacts/castreceiver-1.0.37/`），仅删除 `v3.5.174` 旧 13 附件与 `castreceiver-v1.0.37` 旧 2 附件（`delete-old.log`，删除接口全部 `error:0 删除附件成功`）；未动 `lib`/`tpl`/`rootfs`。
- 创建 `v3.5.175`（标题「v3.5.175 接收端屏蔽 403 识别与发送端中文提示发版」）与 `castreceiver-v1.0.38`，分 3 批上传主 App 13 附件、1 批上传接收端 2 附件并绑定（`upload_0_5.log`、`upload_5_10.log`、`upload_10_13.log`、`bind13.log`、`gitee-upload.log`、`gitee-bind.log`）。
- 匿名逐字节校验（`artifacts/3.5.175-main/release-verify.log`）：`MAIN_ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192452050` 重组 SHA-256 = `142b3c9c29e45f4ea5caf22806ea606f079645076e5a59a79913e37e94d12e87` 匹配；`RECV AgentOS-CastReceiver-1.0.38.apk` HTTP 200/5,783,932 B/SHA `f9f87c7b…521dc8` 匹配，`SHA256SUMS` HTTP 200/99 B/SHA `3b70563d…542445` 匹配。
- 历史资源保护：`lib/maccms10-clean.sql.gz` HTTP 200/46,607,425 B/SHA-256 `391aec141b0287e09d321f62f319c48650506c179cfd972475ba9b6f6f2b3526` 匹配；`tpl/pairdrop-1.11.5-bundle.tar.gz` HTTP 200/12,686,850 B/SHA-256 `98c5a6efd3ebcb9c261adaaf0e82a3aff23ff3ea991f8de187e0eff803dd58a6` 匹配；`rootfs` 3 附件重组 148,121,806 B/SHA-256 `00fd108bb18072f5537426354c33cdd2cf61a42488310efd2f32928445cb90c5` 匹配 → `FINAL_OK=True`。
- 最终计数（`artifacts/3.5.175-main/release-counts.log`）：`v3.5.175=13`、`v3.5.174=0`、`lib=1`、`tpl=19`、`rootfs=3`、`castreceiver-v1.0.38=2`、`castreceiver-v1.0.37=0`。

## 7. 提交与清理

- 主仓 master 提交并推送：`feat(cast): 3.5.175/466 接收端屏蔽 403 识别与中文提示`、`docs: 3.5.175/466 与接收端 1.0.38 发版记录`；tag `v3.5.175` 已推送。
- cast-receiver master 提交并推送：`feat(cast): 1.0.38 sender block list with 403 explicit rejection`、`docs: 1.0.38 release notes and verify`；tag `castreceiver-v1.0.38` 已推送。
- 过期构建目录清理见 `artifacts/3.5.175-main/cleanup.log`；保留当前 `artifacts/apk-parts-3.5.175/`、`artifacts/3.5.175-main/`、`artifacts/castreceiver-1.0.38/` 与 v3.5.174 / 1.0.37 本地备份。
