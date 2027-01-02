# 3.5.172 / 463 夜间真机回归：主 App 原生「画面与字幕」远程控制 + Gitee 历史附件配额恢复

日期：2027-01-02。主 App 3.5.172/463；接收端保持 1.0.37/38 不改。全程媒体音量 0/静音。

## 1. 主机测试与构建

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| `CastReceiverPrefsHarness`（含 3.5.172 原生 helper） | **218 PASS / 0 FAIL** | `artifacts/3.5.172-main/CastReceiverPrefsHarness.log` |
| 回归 `CastSleepTimerHarness` | 275 PASS / 0 FAIL | `artifacts/3.5.172-main/CastSleepTimerHarness.log` |
| 回归 `CastDeviceSwitchHarness` | 63 / 0 | 同上目录 |
| 回归 `CastInterruptedSwitchHarness` | 116 / 0 | 同上 |
| 回归 `CastHistorySwitchHarness` | 107 / 0 | 同上 |
| 回归 `CastFailureHintPolicyHarness` | 168 / 0 | 同上 |
| 回归 `CastSenderIdentityHarness` | 25 / 0 | 同上 |
| 主 App clean 离线构建 | 成功（`main-build.log`） | `AgentOS-3.5.172-debug.apk` |
| 主 App APK | 192,419,282 B；SHA-256 `11b5bc5a0554a6e2460de0f5a76c34546edd1884cb01e25d23e47e44d9791ca1`；MD5 `519608eaa3ee8388315ba7765d12a50e`；463/3.5.172；14 权限不变 | APK、manifest |
| 12 分卷 | `artifacts/apk-parts-3.5.172/` manifest + part0..11 | — |
| Gitee `v3.5.172` 13 附件 | 匿名逐卷 HTTP 200 / size / sha256 全匹配；重组 SHA-256 = APK SHA-256 | `artifacts/3.5.172-main/release-verify.log` |
| Gitee 历史资源核对 | `lib=1`（哈希/匿名 200）、`tpl/pairdrop`（哈希/匿名 200）、`rootfs=3`（重组哈希/匿名 200）、`v3.5.171=0`、`tpl=19` | `release-verify.log`、`rootfs-verify.log`、`release-counts.log` |
| 接收端 | 保持 1.0.37/38：APK 5,764,686 B，SHA-256 `5dff065ae27ec352ffd36cc02d8935774968bab533fd38c19f981bd7703abc5e`；MD5 `96ba1c7e9cc497a1a750bb00a5ddffe9`；12 权限不变 | 上一轮 `artifacts/castreceiver-1.0.37/`（未重编） |

## 2. 真机 E2E（KBUS 3.5.172/463 → V2055A 接收端 1.0.37/38，音量 0）

| 场景 | 结果 | 证据 |
| --- | --- | --- |
| 投屏准备 | KBUS LanPortal `/api/cast/start` 投 `casttest/clip.mp4`，队列 clip/clip2/clip3；KBUS volume=0/muted=1；V2055A `cmd media_session volume --stream 3 --set 0` + Muted=true | 运行记录、`10_kbus_main_home.png` |
| 原生入口 | 迷你条显示「画面与字幕」按钮与状态行；首页「正在投屏」卡片有独立「画面与字幕」按钮 | `10_kbus_main_home.png` |
| 原生弹窗 | 标题「接收端画面与字幕」、副标题「接收端 1.0.37 · 可远程调节画面与字幕」；三行「画面比例/字幕大小/字幕背景」+ 刷新/关闭 | `11_kbus_prefs_dialog.png` |
| 画面比例循环 | ZOOM→16:9→4:3→FIT(适应)→FILL(铺满)，接收端 `/__agentos/player-prefs` 即时返回对应值；铺满后接收端画面裁切 | `12_kbus_prefs_aspect_16x9.png`、`13_kbus_aspect_fill_feedback.png`、`13b_kbus_aspect_fill_dialog.png`、`20_v2055a_after_remote_fill_large_off.png` |
| 字幕大小/背景 | 大小 EXTRA_LARGE→SMALL→STANDARD→LARGE(大)；背景 OFF→ON(开)→OFF(关)；Toast 中文反馈「已更新字幕背景：关」，弹窗值「铺满/大/关」，关闭后迷你条「画面：铺满 · 字幕：大 · 背景：关」 | `14_kbus_subtitle_feedback.png`、`15_kbus_bg_feedback_on.png`、`16_kbus_final_feedback_off.png`、`17_kbus_dialog_final.png`、`ui_*` XML |
| 轮询同步（电视端修改） | 直接 POST 接收端 JSON `videoAspect=ZOOM, subtitleSize=STANDARD, subtitleBackground=true`；4 秒内 KBUS 状态行更新「画面：裁剪 · 字幕：标准 · 背景：开」 | `21_kbus_poll_sync_from_receiver.png`、`22_v2055a_receiver_side_zoom_standard_on.png` |
| 旧端/离线降级 | 打开弹窗后 force-stop V2055A 接收端，点「刷新」：弹窗关闭、迷你条黄色提示「接收端 1.0.36+ 支持，请在电视端调整」，无崩溃，投屏与通知动作未被破坏；之后已重启接收端并确认 `/__agentos/player-prefs` HTTP 200 | `30_degrade_after_refresh.png`、`ui_degrade_dialog.xml` |
| 通知动作回归 | KBUS `dumpsys notification` id=1002 channel=agentos-cast 仍含「暂停」「定时停止」「停止投屏」 | 通知 dump |
| 既有能力 | 音量/Seek/队列/睡眠定时/换设备/中断/历史/上一项/失败提示 harness 全绿；真机投屏播放/队列正常，未修改相关代码路径 | 7 个 harness 日志 |

说明：
- 接收端 `/__agentos/player-prefs` POST 接受 JSON 字段 `videoAspect/subtitleSize/subtitleBackground`；直接 form `field=value` 在接收端 400（LanPortal 代理层用 field+value），主 App 原生桥复用 3.5.170 的 JSON 提交策略，已验证一致。
- 兼容预期：`PE-TL10`（API 23，armeabi-v7a）与乐视 X500（API 23，arm64-v8a）不装主 App（minSdk 26），仅接收端 1.0.37；X500 的 `com.agentos.vmprobe 3.6.94` 保持未触碰，PE-TL10 主 App 保持 3.6.78。

## 3. Gitee 配额与历史资源处理

| 步骤 | 结果 | 证据 |
| --- | --- | --- |
| 仓库 GC + 全量扫描 | 仓库页 debianApp 86 MB / receiver 6 MB；主仓 210 release、receiver 41 release，仅 tpl/lib/rootfs/v3.5.172 等有附件 | `probe_repo_size.mjs` 输出、`all-attach-scan-fast.json`、`cast-receiver-attach-scan-fast.json` |
| 清理历史孤儿 | 顺序删除 4 个历史 manifest 小附件（4515908、4427850、4436841、4437081）+ 探针 4518270；591 个历史候选其余 403 已不存在 | `orphan-delete-result.json`、`delete-orphan-candidates-seq.log` |
| 配额阻塞定位 | 5 MiB 探针可传、16 MiB `apk.part8` 仍报 1 GB 超限；确认约 220 MB 隐藏占用，无账户级附件管理页 | `upload-d4.log` |
| 先备份再删 3 个可选模板 | 本地备份 `legacy_tpl_backup/`（frp 15,830,976 B SHA-256 `fdb976…94bfe`；gotify 15,179,213 B `953b76…63ad0`；ntfy 31,569,576 B `1e381f…354a7`），删除 Gitee `tpl` id 4259065/4259066/4259099 释放 62,579,765 B；三者 `Templates.java` 均有 GitHub 兜底 | `legacy_tpl_backup.log`、`tpl_delete_3.log`、`SHA256SUMS.txt` |
| 补传并绑定 | part8..11 依次上传成功（4518480、4518484、4518486、4518489），绑定 13 附件保存 | `upload-d5.log`、`upload-e.log`、`bind13.log` |
| 最终核验 | `v3.5.172` 13 附件匿名逐卷全匹配；`v3.5.171` 0；`lib` 1（46,607,425 B，SHA-256 `391aec…f2b3526`）；`tpl` 19（pairdrop 12,686,850 B `98c5a6…3dd58a6`，匿名 200 匹配）；`rootfs` 3（重组 148,121,806 B `00fd10…cb90c5` 匹配） | `release-verify.log`、`rootfs-verify.log`、`release-counts.log`、`update-notes.log` |
| 本地备份 | lib `artifacts/3.4.60/maccms10-clean.sql.gz`；pairdrop `artifacts/3.5.171-main/legacy_backup/pairdrop-1.11.5-bundle.tar.gz`；frp/gotify/ntfy `artifacts/3.5.172-main/legacy_tpl_backup/`（均保留） | 本地文件 |

## 4. 设备升级与最终核对（当前在线 5 台 PASS；2020 上轮已 PASS 但本轮离线；d803 离线）

| 设备 | 主 App 3.5.172/463 | 接收端 1.0.37/38 | 最终核对 |
| --- | --- | --- | --- |
| KBUS（Android 12） | SHA `11b5bc5a…d9791ca1` 匹配 | SHA `5dff065a…3abc5e` 匹配 | PASS：main 14 权限无缺项（系统列 15）、recv 12 权限、Muted+speaker 0、启动后 desc 200 |
| V2055A（Android 14） | SHA 匹配 | SHA 匹配 | PASS：main/recv 权限、Muted+speaker 0、desc 200；已重新启动接收端 |
| PAD HEY2-W09（Android 14） | SHA 匹配 | SHA 匹配 | PASS：main/recv 权限、Muted+speaker 0、desc 200 |
| PE-TL10（API 23 / armeabi-v7a） | 保留 3.6.78 未触碰 | 5,764,686 B / MD5 匹配 | PASS（仅接收端）：12 权限、Muted+speaker 0、IP 192.168.0.21 desc 200 |
| 乐视 X500（API 23 / arm64-v8a） | 保留 3.6.94 未触碰 | 5,764,686 B / MD5 匹配 | PASS（仅接收端）：12 权限、speaker 0、IP 192.168.0.9 desc 200 |
| 2020ba9a（API 29） | 本轮早前已升级 3.5.172 并核对 SHA 一致 | 1.0.37 | 本轮最终核对时离线，未重复采集；如实记录 |
| d803a8e7 | 离线 | 离线 | 未计 PASS，待上线补装 3.5.172/463 + 1.0.37/38 并核对 |

- 日志：`artifacts/3.5.172-main/final-verify-3.5.172.log`；脚本 `_final_verify_35172.ps1`。
- 清理：删除过期 `build-35171/`、`artifacts/apk-parts-3.5.171/`；保留 `build-35172/`、`artifacts/apk-parts-3.5.172/`、`artifacts/3.5.172-main/`。

## 5. 遗留

1. d803a8e7 ADB 仍离线：上线后补装主 App 3.5.172/463 + 接收端 1.0.37/38，核对 SHA/权限 14/12/音量 0/首页。
2. 2020ba9a 本轮最终核对时离线；其 3.5.172/463 安装与 SHA 在本轮早前已验证，待重新在线补做 desc 200/音量 0 截图。
3. Gitee 1 GB 附件配额仍存在约 220 MB 未释放占用（系统侧不可见）；当前已清除 3 个有 GitHub 兜底的可选模板包并本地备份，后续版本发布前需继续评估附件空间或联系 Gitee 清理隐藏占用。
