# 3.5.166 / 457 发布与收口记录（2027-01-01）

## 主 App 3.5.166（versionCode 457）+ 接收端 1.0.33（versionCode 34）：投屏来源设备可观测

### 新功能
- **发送端标识透传（主 App 3.5.166）**：
  - 新增纯 JVM `CastSenderIdentityPolicy`：名称清洗（去控制/换行/制表/零宽/双向/代理项/替换符，空白折叠，去首尾空白，最多 64 个 Unicode 码点，输入上限 1024 字符）、系统/用户设备名优先并回退 `Build.MODEL`、空则 `Android`；线上传输采用 percent-encoded UTF-8（RFC 3986 unreserved），中文安全且不依赖 `HttpURLConnection` 平台头编码。
  - `DlnaSender.callRaw` 统一为所有 SOAP 控制请求附带 `X-AgentOS-Sender: <清洗编码后的设备名>`，覆盖普通投屏、队列预载/Next、自动连播、音频、换设备续播、中断续播等所有新源路径；旧接收端忽略未知头无影响；失败/重启不影响原有协议。
  - `MainActivity` 与 `CastService` 在 `onCreate` 配置发送端名称（`configureSenderName`/`setLocalSenderName`）。
- **接收端来源解析与展示（1.0.33）**：
  - domain 新增 `SenderIdentityPolicy`：识别可选 SOAP 头 `X-AgentOS-Sender`（大小写不敏感，兼容 percent-encoded UTF-8 与原始中文），畸形 `%` 字面保留、非法 UTF-8 替换符丢弃；清洗控制/换行/零宽/双向/代理项/替换符，折叠空白、限长 64 码点、输入上限 1024；空/全非法回退 `未知设备`；来源 IP 仅取 socket 远端地址（不信任自报 IP），限长 64 且仅允许字母数字 `. : % [] - _`。
  - `CastSession`/`CastSessionSnapshot` 透传 `SenderIdentity(name, ip, atMs)`，快照 round-trip 保留；旧快照/缺字段安全降级。
  - `ControlServer`/`SoapRouter` 在 `SetAVTransportURI` 解析头 + 取 socket 来源 IP；`Settings` 持久化最近来源（名称 + IP + 时间），重启/进程重建保留；播放 OSD、首页「待机 / 正在播放」卡展示「来自：<设备名>（<IP>）」（中英文 `来自：%1$s` / `From: %1$s`）；诊断 header/导出新增 `senderName/senderIp/senderDisplay/senderKnown/recentSenderName/recentSenderIp/recentSenderAt`。
  - 无头或旧发送端显示「未知设备（IP）」或「未知设备」不报错；不改协议/端口/权限清单，无新增危险权限、无 `.so`。

### 主机测试（纯 JVM）
- 发送端 `CastSenderIdentityHarness`：**25 PASS / 0 FAIL**（`artifacts/3.5.166-main/cast-sender-identity-harness.log`）——名称清洗、空白折叠、双向/零宽字符、64 码点截断、空回退、系统名优先 Build.MODEL 回退、中文百分号编码/解码往返、header 常量。
- 接收端 `:domain:test`：**284 tests / 0 failures / 0 errors**（32 XML；新增 `SenderIdentityPolicyTest` 20 例，旧 264 项零回归，`artifacts/3.5.166-main/receiver-domain-test.log`、`receiver-domaintest-summary.log`）。

### 真机验证（2027-01-01，全程媒体音量 0/静音）
1. **来源展示与无头降级（2020ba9a 主 App 3.5.166 → d803a8e7 接收端 1.0.33）**：`sender_identity_e2e3.py` **28 PASS / 0 FAIL**（`sender-identity-e2e3.log/json`）。
   - 真实投屏：d803 播放 OSD 显示 `来自：V1921A（192.168.0.7）`（`01_d803_player_osd_from_2020.png`），SOAP `PLAYING`；停止并重启接收端后首页待机最近来源卡显示 `来自：V1921A（192.168.0.7）`（`02_d803_home_standby_recent_2020.png`、`03_d803_home_after_restart_2020.png`）；导出诊断含 `senderName=V1921A`、`senderIp=192.168.0.7`、`senderDisplay=V1921A（192.168.0.7）`、`senderKnown=true`、`recentSenderName=V1921A`、`recentSenderIp=192.168.0.7`（`diag_real_cast_2020.log`、`diag_after_restart_2020.log`）。
   - 无头发送端（PC `192.168.0.63` 原始 SOAP 不带 `X-AgentOS-Sender`）：返回 200 且 `PLAYING`；OSD 显示 `来自：未知设备（192.168.0.63）`（`04_d803_player_osd_noheader.png`）；首页待机卡与重启后显示 `来自：未知设备（192.168.0.63）`（`05_d803_home_standby_unknown.png`、`06_d803_home_restart_unknown.png`）；诊断 `senderDisplay=未知设备（192.168.0.63）`、`senderKnown=false`、`recentSenderIp=192.168.0.63`（`diag_noheader_sender.log`）。
   - 收尾用 2020 重新投一次并停止重启后，待机卡恢复 `来自：V1921A（192.168.0.7）`（`07_d803_restored_2020.png`、`diag_final_restored.log`）。
2. **五台升级与最终核对（`verify_final_166.py`，45 PASS / 0 FAIL，`final-verify.log/json`）**：
   - 2020ba9a、d803a8e7、V2055A（固定无线 `192.168.0.141:5555`）、KBUS（`KBUSQGGE998HH6R4`）、平板（`A3FEUN4104H03842`）均升级主 App 3.5.166/457 与接收端 1.0.33/34；两端 `base.apk` SHA-256 全五台分别一致（主 `0be866b3…d11a4`、接收端 `3d4be210…f18aa`）。
   - 权限核对：APK 清单 aapt 对比无新增（主 App `PERM_DIFF=EMPTY` 14 项；接收端 12 项与 1.0.32 一致、无危险权限、无 `.so`）；运行态额外项为 Android 版本系统自动注入（2020/平板 `ACCESS_MEDIA_LOCATION`；V2055A 媒体读取权限；平板 `com.android.permission.GET_INSTALLED_APPS`）。
   - 五台媒体音量最终均 0/静音（d803 无 `streamVolume` 字段但 `STREAM_MUSIC Muted:true`、speaker 0、`volume_music=0`）。
   - 最终状态：五台主 App 已 force-stop，接收端 MainActivity 前台，`/desc.xml` HTTP 200，friendlyName 分别 `V1921A`、`vivo X21A`、`V2055A`、`AgentOS-V1986A`（KBUS 自定义保留）、`AgentOS-HEY2`（平板自定义保留）；截图 `final_2020_recv_1.0.33.png`、`final_d803_recv_1.0.33.png`、`final_KBUS_recv_1.0.33.png`、`final_V2055A_recv_1.0.33.png`、`final_PAD_recv_1.0.33.png`；脚本已执行 `svc power stayon false`。

### 构建与校验
- 主 App clean 离线构建：`gradlew.bat --offline --init-script artifacts/_build35166.gradle clean :app:assembleDebug --no-daemon --console=plain` → **BUILD SUCCESSFUL in 1m 35s**（`artifacts/3.5.166-main/build.log`）。
- 主 App APK：`AgentOS-3.5.166-debug.apk`，192,370,130 B；SHA-256 `0be866b31c9f3f4ee97f90cc24cbfaae393a0950caf519fe23a48b5b462d11a4`；MD5 `8c1bc0daa1e210e56ea4c287ded53b73`；versionCode 457 / versionName 3.5.166，minSdk 26 / targetSdk 28。
- 主 App 分卷：`artifacts/apk-parts-3.5.166/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，16MiB/卷，末卷 7,820,754 B），本地重组 SHA-256 一致。
- 接收端 clean 离线构建：`clean :domain:test :app:assembleRelease --offline --no-build-cache --no-daemon --console=plain` → **BUILD SUCCESSFUL in 2m 50s**（`artifacts/castreceiver-1.0.33/build.log`）。
- 接收端 APK：`AgentOS-CastReceiver-1.0.33.apk`，5,731,712 B；SHA-256 `3d4be210d51eb990a6c6d2bc635e825cb38540b3c26c8ccbb8e20d1e407f18aa`；MD5 `f947f70a1f20e43105fdcb0bc628a15e`；versionCode 34 / versionName 1.0.33，minSdk 21 / targetSdk 28；`SHA256SUMS` 98 B（LF），SHA-256 `8a6d0ec40ea54eb7f6f31e899d7afbcd727e64626e08c8200f9d3c3515cf5008`。
- 权限：主 App 清单与 3.5.165 完全一致（`PERM_DIFF=EMPTY`，14 项）；接收端 aapt 12 项与 1.0.32 完全一致（11 个 `android.permission` + 动态接收权限），无危险权限、无 `.so`。

### Gitee Release 与附件
- 主 App Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.166`（Release ID `1558077`，标题：`v3.5.166 投屏来源设备可观测（发送端标识透传 + 接收端 1.0.33 展示）发版`）。
  - v3.5.166 13 个附件：manifest `4506067` + part0..11 `4506073,4506076,4506078,4506082,4506087,4506091,4506093,4506095,4506098,4506100,4506103,4506105`（`release-submit.log`、`upload.log`、`finish.log`）。
  - 匿名逐卷校验：`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192370130 manifest_sha256=0be866b31c9f3f4ee97f90cc24cbfaae393a0950caf519fe23a48b5b462d11a4`（`artifacts/3.5.166-main/release-verify.log`）。
  - 清理 v3.5.165 旧 13 个 APK 附件（Release 页面与源码包保留；`artifacts/3.5.166-main/cleanup-35165.log` 剩 0）。
- 接收端 Release：`https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.33`（Release ID `1558051`，标题：`AgentOS 投屏 1.0.33：投屏来源设备可观测（发送端标识透传 + 接收端 OSD/待机/诊断展示）`）。
  - v1.0.33 2 个附件：APK attach `4506006` + SHA256SUMS attach `4506007`（`artifacts/castreceiver-1.0.33/release-submit.log`、`upload.log`、`finish.log`）。
  - 匿名逐字节校验：APK 5,731,712 B / SHA-256 `3d4be210…f18aa` match=True；SHA256SUMS 98 B / SHA-256 `8a6d0ec4…f5008` match=True；`ALL_ATTACHMENTS_MATCH=True count=2`（`artifacts/castreceiver-1.0.33/release-verify.log`）。
  - 清理 v1.0.32 旧 2 个附件（Release 页面与源码包保留；`artifacts/castreceiver-1.0.33/cleanup-1.0.32.log` 剩 0）。

### 发版后清理
- 清理过期 `build-35165/` 与旧分卷 `artifacts/apk-parts-3.5.165/`，保留当前 `build-35166/` 与 `artifacts/apk-parts-3.5.166/`；清理后 D 盘剩余空间约 52.47 GB。

### 已知限制
- 来源 IP 为 TCP socket 远端地址，NAT/代理环境下为最近一跳；不采用发送端自报 IP。
- 媒体播放中 `uiautomator dump` 易超时或读到旧 XML，播放 OSD 以截图为证据；停止后 force-stop 并重启接收端恢复竖屏首页再核对待机卡/导出诊断。
- 中文/控制字符/零宽/双向/超长/畸形编码/无头等边界由两端纯 JVM 单测覆盖；真机覆盖真实发送端、无头原始 SOAP、重启保留与五台升级一致。
