# 3.5.172 / 463 发布说明：主 App 原生界面远程控制接收端「画面与字幕」+ Gitee 历史附件恢复

日期：2027-01-02。主 App `3.5.172 / 463`；接收端保持 `1.0.37 / 38` 不改协议/不重编。

## 一、包信息

- 主 App `com.agentos.vmprobe`，versionName `3.5.172` / versionCode `463`，minSdk 26 / targetSdk 28。
- `AgentOS-3.5.172-debug.apk`：**192,419,282 B**，SHA-256 `11b5bc5a0554a6e2460de0f5a76c34546edd1884cb01e25d23e47e44d9791ca1`，MD5 `519608eaa3ee8388315ba7765d12a50e`。
- 12 分卷（16 MiB/卷）+ `apk-manifest.json`（`artifacts/apk-parts-3.5.172/`）；clean 离线构建日志 `artifacts/3.5.172-main/main-build.log`。
- 权限与 3.5.171 一致：aapt manifest 14 项 uses-permission（无新增危险权限、无 `.so`）；接收端权限 12 项不变。
- 接收端保持 1.0.37/38：APK 5,764,686 B，SHA-256 `5dff065ae27ec352ffd36cc02d8935774968bab533fd38c19f981bd7703abc5e`，MD5 `96ba1c7e9cc497a1a750bb00a5ddffe9`。

## 二、主 App 改动（3.5.172）

1. **`CastReceiverPrefsPolicy`**：新增原生界面 helper：`nextAspect/nextSize/nextBackground` 循环切换；`nativeStatusLine`（`画面：… · 字幕：… · 背景：…`）、`nativeHint`（旧端/离线降级「接收端 1.0.36+ 支持，请在电视端调整」）、`native*Button` 文案；提交 busy 防轮询覆盖，失败保持原值不误报。
2. **`LanCastBridge.receiverPrefs`**：对 maccms 与 LanPortal 直连的活动视频投屏统一读取/提交 `http://<接收端IP>:49152/__agentos/player-prefs`（短超时）；旧端 404/405/501 或连接失败返回 `supported=false / needsUpgrade=true` 及中文降级提示；POST 失败中文提示不误报成功；音频/图片/无会话保持 `NO_VIDEO_SESSION`。
3. **`CastMiniBar`**：活动视频投屏时新增「画面与字幕」入口与状态行，点击打开原生弹窗；音频/图片/无会话隐藏。
4. **`MainActivity`**：
   - 首页「正在投屏与最近使用」视频投屏卡片新增独立「画面与字幕」按钮（不触发整卡打开 LanPortal）。
   - 原生弹窗标题「接收端画面与字幕」，副标题显示「接收端 1.0.37 · 可远程调节画面与字幕」；三行可点击循环：画面比例（适应→铺满→裁剪→16:9→4:3→适应）、字幕大小（小→标准→大→特大→小）、字幕背景（开/关）；底部「刷新/关闭」。
   - 每次提交后即时 Toast 中文反馈并刷新弹窗/迷你条/卡片状态；`CAST_PREFS_POLL_MS=2600L` 轮询同步电视端本地按钮/OSD 修改，提交中不应用轮询结果覆盖本地值；失败保持原值。
   - 旧接收端/离线时禁用三项选择并显示「接收端 1.0.36+ 支持，请在电视端调整」，不自动关闭弹窗、不影响原投屏控制/通知动作/轮询。
   - 不破坏通知栏动作（暂停/下一项/定时加时取消/停止）、换设备续播、中断续播、历史续播、睡眠定时、音量/Seek/队列。
5. **`app/build.gradle.kts`**：`versionCode=463`、`versionName="3.5.172"`。

## 三、主机测试与回归

- `CastReceiverPrefsHarness`：**218 PASS / 0 FAIL**（新增原生 helper/循环/状态行/降级提示/轮询 busy/失败回滚断言；`artifacts/3.5.172-main/CastReceiverPrefsHarness.log`）。
- 回归全绿（`artifacts/3.5.172-main/`）：
  - `CastSleepTimerHarness` 275/0
  - `CastDeviceSwitchHarness` 63/0
  - `CastInterruptedSwitchHarness` 116/0
  - `CastHistorySwitchHarness` 107/0
  - `CastFailureHintPolicyHarness` 168/0
  - `CastSenderIdentityHarness` 25/0
- 接收端保持 1.0.37/38，无改动。
- aapt：主 App 14 项权限、minSdk 26/targetSdk 28、versionCode 463/versionName 3.5.172；接收端 12 项权限不变。

## 四、Gitee 历史附件恢复与 v3.5.172 发布（配额处理）

1. **恢复历史资源**：
   - `lib/maccms10-clean.sql.gz`（id 4517827）：46,607,425 B，SHA-256 `391aec141b0287e09d321f62f319c48650506c179cfd972475ba9b6f6f2b3526`，MD5 `f85126e92ef62cd7f85c1140418af163`，匿名 HTTP 200 且哈希一致。
   - `tpl/pairdrop-1.11.5-bundle.tar.gz`（id 4517819）：12,686,850 B，SHA-256 `98c5a6efd3ebcb9c261adaaf0e82a3aff23ff3ea991f8de187e0eff803dd58a6`，MD5 `203a067ae91fa6e3f0c85c4570e27db2`，匿名 HTTP 200 且哈希一致。
   - `rootfs` 3 附件（manifest + part0 + part1）匿名 HTTP 200，重组 148,121,806 B，SHA-256 `00fd108bb18072f5537426354c33cdd2cf61a42488310efd2f32928445cb90c5` 匹配 manifest（`rootfs-verify.log`）。
2. **配额排查**：执行 Gitee 仓库 GC（仓库页显示 debianApp 86 MB、cast receiver 6 MB）；扫描全部 210+41 个发行版确认无其它残留；顺序清理历史孤儿 manifest 4 个（4515908、4427850、4436841、4437081）与探针 4518270；5 MiB 探针可上传，但 16 MiB `apk.part8` 仍报 1 GB 配额超限，确认约 220 MB 未释放占用且无账户级附件管理页。
3. **先备份再最小删除**：`v3.5.171` 旧 13 附件已清理（0 附件）；为解除 v3.5.172 上传阻塞，先匿名下载并本地备份 3 个可选服务模板包（`artifacts/3.5.172-main/legacy_tpl_backup/` + `SHA256SUMS.txt`），再删除对应 `tpl` 附件，释放 62,579,765 B：
   - `frp_0.62.1_linux_arm64.tar.gz.b64`（id 4259065，15,830,976 B，SHA-256 `fdb9766b58fa2cda5235ffa10c1a61b06c222d4d035f8a987d0db556f6c94bfe`；frp 当前暂未启用，GitHub 兜底 `fatedier/frp v0.62.1`）
   - `gotify-3.2.0-linux-arm64.zip`（id 4259066，15,179,213 B，SHA-256 `953b76241fc1a8994eedb03418de5cd840683b7316a891e42d71651419263ad0`；GitHub 兜底 `gotify/server v3.2.0`）
   - `ntfy_2.38.4_linux_arm64.tar.gz`（id 4259099，31,569,576 B，SHA-256 `1e381f852f231a08e6f989dc9a6c6450017bbc092bf53da4b915a4ee68a354a7`；GitHub 兜底 `binwiederhier/ntfy v2.38.4`）
   - 三项在 `Templates.java` 均有 GitHub `preferGitee` 兜底；本地备份完整不丢；`tpl` 现为 19 附件（pairdrop 等其余保留），`lib` 1，`rootfs` 3 均不受影响。
4. **13 附件绑定与逐卷校验**：`v3.5.172` 13 附件 IDs `4517856,4517857,4517864,4517870,4517875,4517879,4517882,4517895,4517900,4518480,4518484,4518486,4518489`；匿名下载全部 HTTP 200，逐卷 size/sha256 匹配，下载字节重组 SHA-256 = `11b5bc5a…d9791ca1`（192,419,282 B）；`release-verify.log` `ALL_ATTACHMENTS_MATCH=True count=13`；`release-counts.log` 统计 `v3.5.172=13, v3.5.171=0, lib=1, tpl=19, rootfs=3`。
5. Release 说明已回填上述真实处理结果（`artifacts/_release-3.5.172-notes.md`）。

## 五、真机验证（KBUS 3.5.172 → V2055A 接收端 1.0.37，音量 0/静音）

- 投屏准备：KBUS 经 LanPortal `POST /api/cast/start` 投 `casttest/clip.mp4`，队列 clip/clip2/clip3；LanPortal `/api/cast/volume` 设 `volume=0` + `muted=1`；V2055A `cmd media_session volume --stream 3 --set 0`、`Muted=true`。
- 原生入口：KBUS 迷你条显示「画面与字幕」与状态行，首页「正在投屏」卡片显示同按钮（`10_kbus_main_home.png`）。
- 原生 UI 切换：弹窗三行，画面比例循环至铺满（`13_kbus_aspect_fill_feedback.png`/`13b_kbus_aspect_fill_dialog.png`）、字幕大小切至大（`14_kbus_subtitle_feedback.png`）、字幕背景切至关（`15_kbus_bg_feedback_on.png`、`16_kbus_final_feedback_off.png`、`17_kbus_dialog_final.png` Toast「已更新字幕背景：关」）；接收端 `/__agentos/player-prefs` 即时返回对应值，画面截图 `20_v2055a_after_remote_fill_large_off.png` 为铺满裁切；最终迷你条状态「画面：铺满 · 字幕：大 · 背景：关」。
- 轮询同步：直接 POST 接收端 `{"videoAspect":"ZOOM","subtitleSize":"STANDARD","subtitleBackground":true}`，4 秒内 KBUS 状态行更新为「画面：裁剪 · 字幕：标准 · 背景：开」（`21_kbus_poll_sync_from_receiver.png`、`22_v2055a_receiver_side_zoom_standard_on.png`）。
- 旧端/离线降级：打开弹窗后对 V2055A `force-stop com.agentos.castreceiver` 再点「刷新」，弹窗关闭、迷你条黄色提示「接收端 1.0.36+ 支持，请在电视端调整」，无崩溃，原投屏控制/轮询不破坏（`30_degrade_after_refresh.png`）。测试后已重新启动 V2055A 接收端并恢复 HTTP 200。
- 通知动作保持：KBUS `dumpsys notification` 投屏通知 id=1002 channel=agentos-cast 仍含「暂停」「定时停止」「停止投屏」。
- 证据目录：`artifacts/3.5.172-main/`（截图 10–30、UI XML、`CastReceiverPrefsHarness.log` 等 7 个 harness 日志）。

## 六、设备升级与最终核对

| 设备 | API/ABI | 主 App | 接收端 | 最终核对 |
| --- | --- | --- | --- | --- |
| KBUSQGGE998HH6R4 | 31 / arm64-v8a | 3.5.172/463（已升级） | 1.0.37/38 | **PASS**：main SHA 匹配、14 权限无缺项、recv SHA 匹配、12 权限、Muted+speaker 0、desc 200 |
| V2055A `192.168.0.141:5555` | 34 / arm64-v8a | 3.5.172/463（已升级） | 1.0.37/38 | **PASS**：main/recv SHA 匹配、权限 14/12 无缺项、Muted+speaker 0、desc 200；测试后接收端已恢复 |
| 平板 HEY2-W09 `192.168.0.142:5555` | 34 / arm64-v8a | 3.5.172/463（已升级，密码 250601 流程） | 1.0.37/38 | **PASS**：main/recv SHA 匹配、权限 14/12 无缺项、Muted+speaker 0、desc 200 |
| 2020ba9a | 29 / arm64-v8a | 3.5.172/463（本轮早前已升级并核对 SHA 一致） | 1.0.37/38 | **上轮已 PASS**；本轮最终核对时 ADB 离线（`192.168.0.7:5555` 拒绝连接），如实记录未重复采集 |
| PE-TL10 `T8D3B61560177008` | 23 / armeabi-v7a | 保留 3.6.78（API<26 不装主 App） | 1.0.37/38 | **PASS（仅接收端）**：APK 5,764,686 B、MD5 `96ba…ffe9` 匹配发布包、12 权限无缺项、Muted+speaker 0、IP 192.168.0.21 desc 200 |
| 乐视 X500 `ZSSWOR59U8TCSKNF` | 23 / arm64-v8a | 保留 `com.agentos.vmprobe 3.6.94` 未触碰 | 1.0.37/38 | **PASS（仅接收端）**：APK 5,764,686 B、MD5 `96ba…ffe9` 一致、12 权限无缺项、speaker 0、IP 192.168.0.9 desc 200 |
| d803a8e7 | — | 离线 | 离线 | 本轮 ADB 未出现，未计 PASS，待恢复后补装 3.5.172/463 + 1.0.37/38 并核对 |

- 最终核对脚本 `artifacts/3.5.172-main/_final_verify_35172.ps1`，日志 `final-verify-3.5.172.log`。
- 清理：已删除过期 `build-35171/`、`artifacts/apk-parts-3.5.171/`；保留当前 `build-35172/`、`artifacts/apk-parts-3.5.172/`、`artifacts/3.5.172-main/`（含 `legacy_tpl_backup/` 备份）。
