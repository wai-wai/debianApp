# 夜间回归记录：主 App 3.5.166/457 + 接收端 1.0.33/34（投屏来源设备可观测）

日期：2027-01-01（Asia/Shanghai）
范围：主 App 3.5.166/457 与接收端 1.0.33/34；全程媒体音量 0/静音。

## 1) 主机测试（纯 JVM）
- 发送端 `CastSenderIdentityHarness`：**25 PASS / 0 FAIL**（`artifacts/3.5.166-main/cast-sender-identity-harness.log`）。
- 接收端 `:domain:test`：**284 tests / 0 failures / 0 errors**（32 XML；新增 `SenderIdentityPolicyTest` 20 例，旧 264 项零回归；`artifacts/3.5.166-main/receiver-domain-test.log`、`receiver-domaintest-summary.log`）。

## 2) 构建/权限/分卷
- 主 App clean 离线构建：`gradlew.bat --offline --init-script artifacts/_build35166.gradle clean :app:assembleDebug --no-daemon --console=plain` → **BUILD SUCCESSFUL in 1m 35s**（`artifacts/3.5.166-main/build.log`）。
- 主 App APK：192,370,130 B；SHA-256 `0be866b31c9f3f4ee97f90cc24cbfaae393a0950caf519fe23a48b5b462d11a4`；MD5 `8c1bc0daa1e210e56ea4c287ded53b73`；versionCode 457 / versionName 3.5.166，minSdk 26 / targetSdk 28。
- 主 App 权限：aapt 与 3.5.165 完全一致（`PERM_DIFF=EMPTY`，14 项 uses-permission，无新增危险权限、无 `.so`）。
- 主 App 分卷：`artifacts/apk-parts-3.5.166/` manifest + part0..11（16MiB/卷，末卷 7,820,754 B），本地重组 SHA-256 一致。
- 接收端 clean 离线构建：`clean :domain:test :app:assembleRelease --offline --no-build-cache --no-daemon --console=plain` → **BUILD SUCCESSFUL in 2m 50s**（`artifacts/castreceiver-1.0.33/build.log`）。
- 接收端 APK：5,731,712 B；SHA-256 `3d4be210d51eb990a6c6d2bc635e825cb38540b3c26c8ccbb8e20d1e407f18aa`；MD5 `f947f70a1f20e43105fdcb0bc628a15e`；versionCode 34 / versionName 1.0.33；`SHA256SUMS` 98 B（LF）SHA-256 `8a6d0ec40ea54eb7f6f31e899d7afbcd727e64626e08c8200f9d3c3515cf5008`。
- 接收端权限：aapt 12 项（11 个 `android.permission` + 动态接收权限）与 1.0.32 完全一致，无危险权限、无 `.so`（`artifacts/3.5.166-main/receiver-permissions.txt`、`artifacts/castreceiver-1.0.33/permissions.txt`）。

## 3) 真机来源功能回归（2020ba9a → d803a8e7，`sender_identity_e2e3.py` 28 PASS / 0 FAIL）
### 3.1 真实发送端来源展示与重启保留
- 2020ba9a 主 App 3.5.166 投屏到 d803a8e7 接收端 1.0.33：d803 播放 OSD 显示 `来自：V1921A（192.168.0.7）`（`01_d803_player_osd_from_2020.png`），SOAP `PLAYING`。
- 停止并重启接收端后首页待机最近来源卡显示 `来自：V1921A（192.168.0.7）`（`02_d803_home_standby_recent_2020.png`、`03_d803_home_after_restart_2020.png`）。
- 诊断导出包含 `senderName=V1921A`、`senderIp=192.168.0.7`、`senderDisplay=V1921A（192.168.0.7）`、`senderKnown=true`、`recentSenderName=V1921A`、`recentSenderIp=192.168.0.7`（`diag_real_cast_2020.log`、`diag_after_restart_2020.log`）。

### 3.2 无头发送端降级（PC 原始 SOAP）
- PC `192.168.0.63` 原始 SOAP `SetAVTransportURI` 不带 `X-AgentOS-Sender`：200 + `PLAYING`；OSD 显示 `来自：未知设备（192.168.0.63）`（`04_d803_player_osd_noheader.png`）；首页待机卡/重启后仍显示 `来自：未知设备（192.168.0.63）`（`05_d803_home_standby_unknown.png`、`06_d803_home_restart_unknown.png`）；诊断 `senderDisplay=未知设备（192.168.0.63）`、`senderKnown=false`、`recentSenderIp=192.168.0.63`（`diag_noheader_sender.log`）。

### 3.3 收尾恢复
- 用 2020 重新投一次再停止并重启接收端，d803 首页待机卡恢复 `来自：V1921A（192.168.0.7）`（`07_d803_restored_2020.png`、`diag_final_restored.log`）。

## 4) 五机升级与最终一致状态（`final-verify.log/json` 45 PASS / 0 FAIL）
| 设备 | 主 App | 主 base.apk SHA-256 | 接收端 | 接收端 base.apk SHA-256 | desc.xml friendlyName | 媒体音量 | 前台/首页 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 2020ba9a (.7) | 3.5.166/457 | 0be866b3…d11a4 | 1.0.33/34 | 3d4be210…f18aa | 200 V1921A | 0 | 接收端首页（主 App 已 force-stop） |
| d803a8e7 (.3) | 3.5.166/457 | 同上 | 1.0.33/34 | 同上 | 200 vivo X21A | 0（Muted=true，speaker 0） | 接收端首页 |
| KBUS (.4) | 3.5.166/457 | 同上 | 1.0.33/34 | 同上 | 200 AgentOS-V1986A（自定义保留） | 0 | 接收端首页 |
| V2055A (.141) | 3.5.166/457 | 同上 | 1.0.33/34 | 同上 | 200 V2055A | 0 | 接收端首页 |
| 平板 HEY2-W09 (.142) | 3.5.166/457 | 同上 | 1.0.33/34 | 同上 | 200 AgentOS-HEY2（自定义保留） | 0 | 接收端首页 |

- 五台安装后设备内主 App 与接收端 `base.apk` 均拉取核对 SHA-256 与本地发布包一致。
- 权限：APK 清单 aapt 对比主 App `PERM_DIFF=EMPTY`、接收端 `DIFF=EMPTY`；运行态额外项均为 Android 平台按系统版本自动注入（2020/平板 `ACCESS_MEDIA_LOCATION`；V2055A `READ_MEDIA_AUDIO/VIDEO/IMAGES/VISUAL_USER_SELECTED`；平板 `com.android.permission.GET_INSTALLED_APPS`）。
- 五台最终截图：`final_2020_recv_1.0.33.png`、`final_d803_recv_1.0.33.png`、`final_KBUS_recv_1.0.33.png`、`final_V2055A_recv_1.0.33.png`、`final_PAD_recv_1.0.33.png`；脚本已执行 `svc power stayon false`。
- 设备处理记录：V2055A 启动时锁屏，等待/解锁后完成安装；KBUS 通过 `settings put system screen_off_timeout 600000` 后按坐标输入 PIN `891212` 解锁安装，收尾已恢复 `1800000`；2020 接收端图标标签截断为 `AgentOS…`，固定坐标 `(170,1722)` 可启动。

## 5) Gitee Release 与清理
1. 主 App `v3.5.166`（Release ID `1558077`）13 附件匿名逐卷校验通过：`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192370130 manifest_sha256=0be866b3…d11a4`（manifest `4506067` + parts `4506073..4506105`；`artifacts/3.5.166-main/release-verify.log`）；已清理 v3.5.165 旧 13 附件（Release 页面/源码包保留）。
2. 接收端 `castreceiver-v1.0.33`（Release ID `1558051`）2 附件匿名逐字节校验通过：`ALL_ATTACHMENTS_MATCH=True count=2`（APK attach `4506006`、SHA256SUMS attach `4506007`；`artifacts/castreceiver-1.0.33/release-verify.log`）；已清理 v1.0.32 旧 2 附件（Release 页面/源码包保留）。
3. 发版后清理过期 `build-35165/`（约 560 MB）与旧分卷 `artifacts/apk-parts-3.5.165/`（约 184 MB），保留当前 `build-35166/` 与 `artifacts/apk-parts-3.5.166/`；清理后 D 盘剩余约 52.47 GB。

## 6) 剩余项/说明
1. 中文名称/控制字符/零宽/双向/超长/畸形编码/无头等边界由两端纯 JVM 单测覆盖；真机覆盖真实发送端、无头原始 SOAP、重启保留与五台升级一致。
2. 来源 IP 为 socket 远端地址（NAT 环境为最近一跳），不信任自报 IP。
3. 媒体播放中 `uiautomator dump` 易超时/读到旧 XML，播放 OSD 以截图为准；停止后 force-stop 并重启接收端恢复竖屏首页再导出诊断。
4. `v3.5.166` / `castreceiver-v1.0.33` 由 Gitee 新建页面自动创建的 tag 将在文档 commit 后按需 force push 对齐到最终提交。
