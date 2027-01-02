# AgentOS 投屏接收端 1.0.37（versionCode 38）发版与验收记录

日期：2027-01-02
主 App：保持 `3.5.171/462`（无代码改动、未重发）
接收端：`castreceiver-v1.0.37`（versionCode 38）

## 产物与构建

- APK：`artifacts/castreceiver-1.0.37/AgentOS-CastReceiver-1.0.37.apk`，**5,764,686 B**，SHA-256 `5dff065ae27ec352ffd36cc02d8935774968bab533fd38c19f981bd7703abc5e`，MD5 `96ba1c7e9cc497a1a750bb00a5ddffe9`。
- `SHA256SUMS`：99 B，SHA-256 `b52439a87884083c72b73fec7d17923d1144bee78c7e3bea7c4341bb6708f69e`。
- 包名 `com.agentos.castreceiver`，versionName `1.0.37` / versionCode `38`，minSdk 21 / targetSdk 28 / compileSdk 34；纯 Kotlin，无 `.so`。
- 权限：aapt 12 项（11 个 `android.permission` + 1 个包级动态接收权限），与 1.0.36 完全一致，无新增/危险权限（`artifacts/castreceiver-1.0.37/permissions.txt`）。
- clean 离线构建：`gradlew.bat clean :domain:test assembleRelease --offline --console=plain` → **BUILD SUCCESSFUL in 42s**（`artifacts/castreceiver-1.0.37/receiver-build.log`）。
- 单测：`:domain:test` **384 tests / 0 failures / 0 errors / 0 skipped**（36 XML）；新增 `RecentSendersPolicyTest` **38 项**，旧 346 项零回归。

## 改动

- 新增纯 JVM `RecentSendersPolicy`：最近最多 5 个来源记录（设备名、IP、首次/最后时间、累计次数）；同名+IP（忽略 IP 大小写）合并计数、首次保持、最近更新；按最近降序、超 5 淘汰最旧；设备名/IP 清洗；旧单条快照迁移 `count=1`；v2 存储 `v2\nname|ip|first|last|count`（字段 UTF-8 百分号编码，不保存媒体 URL）；损坏/畸形/坏时间戳/坏次数/非法 UTF-8/超长安全回退。
- `Settings` 增 `recent_senders_v2`，`recentSenders()` 兼容回退并迁移旧 `recent_sender_*`，`saveRecentSender` 同步旧单条字段，`clearRecentSenders` 仅清记录不触碰当前会话。
- 首页保留当前/最近来源卡；新增可折叠「最近投屏设备（N）▴/▾」列表和同行「清空记录」按钮（活跃播放+多条记录时可见可点）；确认框标题「清空最近投屏记录」、说明「将清空最近投屏设备列表，不影响当前正在播放与来源显示。」、取消/清空，确认后 Toast「已清空最近投屏记录」；列表项显示设备（IP）· 共 N 次 · 首次/最近时间；签名避免轮询重建；诊断导出 `recentSendersCount=`/`recentSenders:`。
- Android 6（API 23）兼容修复：`DiagLog` 的 `ThreadLocal.withInitial` 改为匿名 `ThreadLocal<SimpleDateFormat>`，修复 `DiagLog$$ExternalSyntheticLambda3` `NoClassDefFoundError` 启动崩溃（PE-TL10、乐视 X500 可正常启动首页）。

## 真机验证（V2055A 接收端 1.0.37，音量 0；KBUS / 2020 主 App 3.5.171）

- 最终 clean APK 完整 E2E **23 PASS / 0 FAIL**（`artifacts/castreceiver-1.0.37/recent-senders-e2e.log`，阶段 JSON `recent-senders-e2e-*.json`）。
- 首次投屏自升级后接收端刚重启出现一次连接拒绝（`RESTART_WAIT`），稳定后清空重跑全部阶段通过。
- KBUS 连续两次投屏：`共 1 次` → `共 2 次`，首次保持、最近刷新；
- 2020 投屏 `matrix/v1.mp4`/`v2.mp4`：列表 2 条，新来源 `V1921A（192.168.0.7）` 置顶；
- PC 无头 SOAP（无 `X-AgentOS-Sender`）：`未知设备（192.168.0.63）` 置顶，列表 3 条；
- force-stop 重开：进程 pid 空，列表 3 条排序/次数/时间保留，待机卡显示最近来源；
- 活跃播放中清空：确认框后列表/按钮消失，当前 `v1.mp4` 播放、`来自：V1921A（192.168.0.7）`、停止按钮、发送端 `PLAYING`、队列 `nextPrefetched=true`、音量 0 保持；停止并 force-stop 重启后列表保持空；
- 旧单条快照迁移截图 `01_home_initial_migrated.png`（初版升级时）；最终重建只改 `DiagLog`，迁移逻辑有 38 项单测覆盖；
- 截图：`artifacts/castreceiver-1.0.37/01_*.png`–`07_*.png`、`final_verify/*_home.png`。

## 六台在线设备最终核对（全部最终包）

| 设备 | 系统/ABI | 安装结果 | base.apk SHA-256 | 权限 | 音量 | 备注 |
| --- | --- | --- | --- | --- | --- | --- |
| 2020ba9a | Android 10/arm64 | 1.0.37/38 | `5dff065a…03abc5e` 一致 | 12 项不变 | Muted true/0 | 首页截图 `final_verify/2020ba9a_home.png` |
| KBUSQGGE998HH6R4 | Android 12/arm64 | 1.0.37/38 | 一致 | 12 项不变 | Muted true/0 | 首页截图 |
| V2055A `192.168.0.141:5555` | Android 14/arm64 | 1.0.37/38 | 一致 | 12 项不变 | Muted true/0 | E2E 主机 |
| 平板 HEY2-W09 `192.168.0.142:5555` | Android 14/arm64 | 1.0.37/38 | 一致 | 12 项不变 | Muted true/0 | 荣耀确认+风险勾选+密码 250601 |
| PE-TL10 `T8D3B61560177008` | Android 6/armeabi-v7a | 仅 receiver 1.0.37/38 | 一致 | 12 项不变 | Muted true/0 | API 23 修复后首页正常；未改主 App（保留 3.6.78） |
| 乐视 X500 `ZSSWOR59U8TCSKNF` | Android 6/arm64-v8a | 仅 receiver 1.0.37/38 | 一致 | 12 项不变 | speaker 0 | API 23 修复后首页正常；未触碰 `com.agentos.vmprobe`（保留 3.6.94） |

- 证据：`artifacts/castreceiver-1.0.37/final_verify/verify-final.txt`、六台 `*_home.png`。
- d803a8e7：ADB 仍离线，未升级 1.0.37，待在线后补主 App 3.5.171 + 接收端 1.0.37 核对。

## Gitee Release 与清理

- 接收端仓 `smalleryuan/debian-app-cast-receiver`：tag `castreceiver-v1.0.37`，Release `castreceiver-v1.0.37`；附件 `AgentOS-CastReceiver-1.0.37.apk`（attach `4517264`）+ `SHA256SUMS`（attach `4517267`）。
- 匿名逐字节校验：**ALL_ATTACHMENTS_MATCH=True count=2**（`artifacts/castreceiver-1.0.37/release-verify.log`）；APK HTTP 200 / 5,764,686 B / SHA-256 匹配，SUMS HTTP 200 / 99 B / SHA-256 匹配。
- 旧 `castreceiver-v1.0.36` 2 附件已删除（attach `4514552`、`4514553`，`cleanup-1.0.36.log`；Release 页面保留）。
- 文档：cast-receiver `README.md`、`RELEASE_NOTES.md`、`docs/VERIFY.md` 已更新 1.0.37；主仓 `README.md`、`tools/roadmap-remaining.md`、`tools/release-1.0.37-receiver.md`、`tools/night-regression-1.0.37-receiver.md` 已更新。

## Gitee 历史附件恢复（最高优先，仍受阻）

- `lib/maccms10-clean.sql.gz`：本地备份 `artifacts/3.4.60/maccms10-clean.sql.gz`（46,607,425 B，MD5 `f85126e92ef62cd7f85c1140418af163`）完整；当前 `lib` Release 0 附件，公开下载未恢复。
- `tpl/pairdrop-1.11.5-bundle.tar.gz`：本地备份 `artifacts/3.5.171-main/legacy_backup/pairdrop-1.11.5-bundle.tar.gz`（12,686,850 B，SHA-256 `98c5a6efd3ebcb9c261adaaf0e82a3aff23ff3ea991f8de187e0eff803dd58a6`）完整；当前 `tpl` Release 保持 21 附件，pairdrop 不在其中。
- 本轮重试日志 `restore-lib-now4.log`、`restore-pairdrop-now6.log` 仍被 Gitee 拒绝「文件大小已超出仓库附件配额：1 GB」；未做任何可能丢失 tpl 21 附件的保存，也未宣称恢复成功。待仓库配额释放后需用安全脚本（校验现有附件数量后再提交）补传并核对大小/SHA-256/公开匿名 GET 200。
