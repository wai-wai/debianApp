# 3.5.158 夜间回归记录（2026-12-31）

## 本轮已完成
- 主 App 3.5.158 / 449 clean 构建（`artifacts/3.5.158-main/AgentOS-3.5.158-debug.apk`，192,304,594 B，SHA-256 `f7c7126fa85cecd93dadc3d0f6d42cb8d300a7a44da77edb9535869ebc1cad54`，MD5 `7469881f83faaa9c47a1d08d24a6d621`）；aapt versionCode 449 / versionName 3.5.158；分卷 `artifacts/apk-parts-3.5.158/`（manifest + 12 卷）。
- 主机 harness `artifacts/3.5.158-integration/hostmatch/HttpsPortalHarness.java` 25 PASS / 0 FAIL（PortalHttpsPolicy 真值表 + MainActivity HTTPS 接线断言）。
- Gitee Release `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.158`：13 附件 `4490609,4490632,4490638,4490643,4490646,4490655,4490661,4490669,4490676,4490682,4490687,4490692,4490694`；匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192304594 manifest_sha256=f7c7126f...ad54`；已清 v3.5.157 旧附件（11 个删除成功，剩 0）；仓库保留 v3.5.157 / v3.5.158 两版发布记录。
- 平板 `192.168.0.142:5555`（HONOR HEY2-W09）3.5.158 / 449 安装成功：lastUpdateTime `2026-12-31 22:56:09`，`base.apk` SHA-256 `f7c7126f...ad54` 与发布包一致；确认页按「继续 → 勾选风险 → 继续安装 → 250601 → 回车」。
- 平板 LanPortal：HTTP 8087 / HTTPS 8446 Basic auth 200（无认证 401）、HTTPS 8443/8444 200、HTTP 8090/8091 200；`openssl s_client -CAfile` 校验 8443/8446 `Verification: OK`。关闭→重开 HTTPS：8443/8444/8090 停听后恢复；8446/8087 保持可用；`force-stop` 重启后 8087/8446/8443/8091 自动恢复。我的卡「已开启（已探测）· 影视站 8444」、HTTPS 弹窗「已开启（已探测 HTTPS 入口可用）· 门户 8443/影视站 8444」、首页电脑访问卡「运行中 · HTTP :8087 · HTTPS :8446 · 端口监听正常」。
- 平板 maccms 自检修复：服务详情显示 pid 18416、内存 124.1 MB/CPU 2%/10 进程；自检 `✓ 目录在`、`✓ 端口 8091 有人听（pid 18416…）`；无 `Syntax error "fi"`、无端口假告警。守卫 14 项：启动自动修 `22:56:35 changed=1 ok=true`，重新体检 23:01:08 通过，手动一键修复 23:01:24 `changed=1 ok=true`（SITE-GUARD-* 全链通过），列表全 ✓（模板缓存已清空）。
- 截图：`artifacts/3.5.155-real/ui/PAD_158_me_https_probe_ok.png`、`PAD_158_https_dialog_probe_ok.png`、`PAD_158_home_ok_cards2.png`、`PAD_158_lanportal_dialog_https_ok.png`、`PAD_158_https_after_off.png`、`PAD_158_https_after_on.png`、`PAD_158_maccms_selfcheck_fixed.png`、`PAD_158_guard_repair_done.png`。
- 文档：`tools/release-3.5.158.md`、`dist/app-update.json`、README P274、roadmap 130。

## 本轮追加（23:11–23:20）
- 2020ba9a（V1921A）：3.5.158/449 安装成功（lastUpdateTime 23:11:15）；自检 ✓ 目录/✓ 端口 8091 pid 5964、日志 0 字节，无 Syntax error；详情 pid 5964/193.2MB/5%/14 进程；守卫重新检查/一键修复 toast「网站会员入口已是最新；用户组/分类授权已恢复，路由已重载，缓存已清（耗时 4034 ms）」、日志 23:14:59 [manual] changed=0 ok=true SITE-GUARD-* 全过；导出体检日志成功 `下载/agentos-site-guard-20261231-231554.txt`；maccms 首页/ajax(mid=1, limit=2, total 51)/搜索 200、admin8 302；HTTPS 卡「已开启（已探测 HTTPS 入口可用）· 门户 8443/影视站 8444」。截图 `V2020_158_maccms_selfcheck_fixed.png`、`V2020_158_guard_repaired.png`、`V2020_158_guard_14_after.png`、`V2020_158_guard_export_log.png`。
- KBUSQGGE998HH6R4（V1986A）：3.5.158/449 安装成功（lastUpdateTime 23:17:28）。
- d803a8e7（X21A）：3.5.158/449 安装成功（lastUpdateTime 23:19:17）。
- V2055A：仍为 PDF 阅读器前台，未打断未升级。

## 本轮追加（23:20–23:35）
- **KBUSQGGE998HH6R4（V1986A，V1.0.27/28）**：接收端全量控制点 E2E `86 PASS / 0 FAIL / 0 WARN`（`artifacts/3.5.158-real/receiver-kbus/e2e-86.log`、`e2e-results.{json,md}`）；字幕 E2E `16/16 matched`（`subtitle-run.log`）；API 20 项（远程 SetVolume/GetVolume、静音、Seek、Pause/Play、AutoNext ep2、Previous 回 ep1、SetNextAVTransportURI ep3→Next、NextURI 清理、Stop、音量保持 0/mute 1）`pass=20 fail=0`（`api-e2e-kbus.log`、`api_e2e_kbus.py`）。
- **主 App 3.5.158 源码复跑主机 harness**：`BackgroundNextChainHarness` 116 PASS/0 FAIL、`BackgroundNextHarness` 全 PASS、`AudioResumeHarness` 75 PASS/0 FAIL、`CastQueueHarness` 94 PASS/1 FAIL（唯一失败是旧断言固定版本 3.5.156/446 的版本号检查，非功能回归；其余队列/预载/清除逻辑全过）。
- **2020ba9a 浅/深色 UI 截图**：外观主题切换（跟随系统/浅色/深色，`ui_theme`，`recreate()` 生效）实测正常；深色：`V2020_158_dark_home.png`、`V2020_158_dark_me.png`、`V2020_158_dark_store.png`、`V2020_158_dark_more_sheet.png`、`V2020_158_dark_service_detail.png`、`V2020_158_dark_settings.png`；浅色：`V2020_158_light_home.png`、`V2020_158_me_light.png`、`V2020_158_light_store.png`、`V2020_158_light_more_sheet.png`、`V2020_158_light_service_detail.png`；另 `V2020_158_dark_cast_panel.png`。首页/详情/商店/更多菜单 Sheet/设置/我的均有深色证据，浅色有首页/我的/商店/更多菜单 Sheet/详情；服务详情深色回显 `端口 8091 · 运行中 · 已跑 19 分钟`、浅色正常；截图后主题已切回浅色（音量保持 0）。
- **设备电量/占用**：d803a8e7 电量 21%（充电中，仍 Asleep，禁止唤醒/测试直到 ≥50%）；V2055A 仍在 `com.pdfreader.lite/.MainActivity`，未打断未升级；2020/KBUS/平板电量充足继续。

## 本轮未完成 / 下轮待办
- 2020 仍待真机跑：maccms 离页后 EP2→EP3→EP4 连续后台自动连播全链路（策略与音频续播已由主机 harness 覆盖：BackgroundNextChain 116 PASS、AudioResume 75 PASS；KBUS API 20 项已覆盖远程音量/Seek/AutoNext/Previous/Next/队列预载/Stop）。
- 平板安装队列杀进程恢复/重试、宽屏浅/深色 UI 补充截图本轮未重做；历史 3.5.157 已装成 maccms 的失败证据保留在 `artifacts/3.5.157-real/pad-maccms-failure/`。
- d803 暂停到电量 ≥50%；V2055A 待退出 PDF 后升级 3.5.158/449 + 接收端 1.0.27。
- 已知：`/tmp/agentos-svc-8091.log` 残留升级前重复拉起 nginx 的 `bind() Address already in use` 历史片段，服务运行与自检已正常；后续可在服务成功重启后截断历史日志。
