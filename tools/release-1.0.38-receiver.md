# 接收端 1.0.38/39 发版记录 — 投屏来源屏蔽名单与 403 明确拒绝

日期：2027-01-02。仓库 `smalleryuan/debian-app-cast-receiver`，tag `castreceiver-v1.0.38`；配套主 App `3.5.175/466`。权限 12 项不变、无 `.so`、协议/端口/UPnP 控制点不变；音量 0。完整说明见 `artifacts/castreceiver-1.0.38/release-notes.md`。

## 产物

- `AgentOS-CastReceiver-1.0.38.apk`：5,783,932 B，SHA-256 `f9f87c7bc351c08b314d9c0d5c0c684eddb4d3123841456adb96ae3b92521dc8`，MD5 `529a0447a60bb95db8b7408916d2e180`；versionName 1.0.38 / versionCode 39，minSdk 21 / targetSdk 28；纯 Kotlin 无原生库。
- `SHA256SUMS`：99 B，SHA-256 `3b70563dd0413c358f42f2a51ca12d3ca26706e2c782191ce0903d19b8542445`。
- 权限：aapt 12 项与 1.0.37 一致（11 个 android.permission + DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION）；APK 内 `.so` 数 0。
- Gitee Release `castreceiver-v1.0.38`：2 附件（APK attach `4521898`、SHA256SUMS attach `4521899`），匿名逐字节校验 `RECV ... match=True`；旧 `castreceiver-v1.0.37` 旧 2 附件已清理（`REMAIN count=0`）。

## 功能

- 新增纯 JVM `SenderBlockPolicy`：IPv4/IPv6 规范化、压缩/大写归一/映射归并、去重保序、上限 32、非法/控制字符拒绝、本机地址禁止、只读动作（`Get`/`List` 前缀）放行、精确 403 JSON `{"error":"sender_blocked","message":"本机已被接收端屏蔽"}`。
- `Settings` 持久化 `blocked_senders_v1`（读取/保存/添加/移除/清空/判断；损坏回退）；重启/force-stop 保留。
- `ControlServer`/`ReceiverService`：被屏蔽 IP 的非只读 UPnP 控制动作返回 HTTP 403 JSON，不修改播放会话/队列/历史/音量；GET desc/health/player-prefs 保持可用；解除立即恢复。
- 首页「最近投屏设备」区域新增「屏蔽名单/管理」：弹窗列出最近未屏蔽来源与已屏蔽 IP（单项解除）＋清空名单；确认框+中文 Toast；本机地址防误封；已屏蔽来源标注「· 已屏蔽」；诊断追加 `blockedSendersCount=`/`blockedSenders:` 脱敏列表。
- 新增 `SenderBlockPolicyTest` 46 项；`:domain:test` **430 tests / 0 failures / 0 errors / 0 skipped**（37 XML；旧 384 项零回归）。

## 真机 E2E（V2055A 接收端 1.0.38/39，KBUS 3.5.175，音量 0）

- `block_e2e.py` **40 PASS / 0 FAIL**（`artifacts/castreceiver-1.0.38/device/block-e2e.log`）：
  - 播放 `clip.mp4` 时屏蔽最近来源 192.168.0.4；播放保持 PLAYING、位置前进、`volume=0`。
  - Seek(+15000ms) 与暂停：发送端本地 API HTTP 502 中文屏蔽提示；发送端状态 `lastError/seekError` 带提示；接收端实时 logcat `403 sender_blocked action=Seek/Pause`。
  - 新投屏：发送端 UI 显示中断+完整中文屏蔽提示，`interrupted=true`；接收端 logcat `403 sender_blocked action=SetAVTransportURI/Stop`；无新会话。
  - 解除后 Seek 立即成功（HTTP 200）；force-stop 重开名单保留、新投屏继续被拒并提示；清空名单后投屏成功。
  - 屏蔽前后 `/desc.xml` 200、`/__agentos/player-prefs` 200、`/__health`（健康头）200 可用。
- 截图见 `artifacts/castreceiver-1.0.38/device/22_a_*.png`–`34_*.png`；证据日志 `receiver-logcat-sender-blocked.log`。

## 设备升级（5 台物理在线；2020/d803 离线）

- KBUS / V2055A / PAD：接收端 1.0.38/39 `base.apk` SHA 匹配、权限 12 项、Muted+0、desc 200 → PASS。
- X500：仅接收端 1.0.38/39 SHA 匹配、权限 12 项、speaker0、desc 200 → PASS；主 App 保留 3.6.94/393 未触碰。
- PE-TL10：设备停留加密锁屏，`adb install`/`pm install` 返回 `INSTALL_CANCELED_BY_USER`，仍为 1.0.37/38（旧版 desc 200）；待解锁后补装 1.0.38，主 App 保留 3.6.78/377。
- 2020ba9a/d803a8e7：ADB 离线，未升级；d803 LAN desc 200（旧服务在线），待上线补。
- 证据：`artifacts/3.5.175-main/final-verify-3.5.175.log`。

## 清理与历史保护

- 仅删除 `castreceiver-v1.0.37` 旧 2 附件与主仓 `v3.5.174` 旧 13 附件（本地备份保留）；`lib=1`、`tpl=19`、`rootfs=3` 未动，匿名下载逐字节校验通过（`FINAL_OK=True`）。
- 最终计数：`v3.5.175=13`、`v3.5.174=0`、`castreceiver-v1.0.38=2`、`castreceiver-v1.0.37=0`、`lib=1`、`tpl=19`、`rootfs=3`（`artifacts/3.5.175-main/release-counts.log`）。

## 提交

- cast-receiver `master`：`feat(cast): 1.0.38 sender block list with 403 explicit rejection`、`docs: 1.0.38 release notes and verify`；tag `castreceiver-v1.0.38` 已推送。
- 主仓 `master`：`feat(cast): 3.5.175/466 接收端屏蔽 403 识别与中文提示`、`docs: 3.5.175/466 与接收端 1.0.38 发版记录`；tag `v3.5.175` 已推送。
