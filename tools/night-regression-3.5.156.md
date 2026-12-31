# 夜间回归真机证据 — 3.5.156/447 + 接收端 1.0.27/28

日期：2026-12-31 20:15–21:00（Asia/Shanghai）。本轮正式包均为 clean 离线构建（`build-35156` / `build-recv1027` 新目录）。

## 安装矩阵（正式 clean 包）
| 设备 | serial | 系统/分辨率 | 主 App 3.5.156/447 | 接收端 1.0.27/28 | base.apk SHA-256 匹配 | 媒体音量 |
|---|---|---|---|---|---|---|
| vivo V1986A | KBUSQGGE998HH6R4 | Android 12 / 1080×2408 | ✅ 20:47:41（旧 3.5.155/446） | ✅ 20:50:56（旧 1.0.26） | ✅ 主 `1708361e…e5ee` / 端 `43111fed…4a88` | 0 + 静音；SOAP 0/mute1 |
| vivo X21A | d803a8e7 | Android 9 / 2400×1080 | ✅ 20:48:18（旧 3.5.155/446） | ✅ 20:51:52（旧 1.0.27 pre1） | ✅ 同上 | 0 + 静音；SOAP 0 实测 GetVolume=0 |
| HONOR HEY2-W09 平板 | 192.168.0.142:5555（固定无线；USB 同名设备未并发） | Android 14 / 1600×2560 | ✅ 20:50:42（旧 3.5.155/446） | ✅ 20:53:15（旧 1.0.26/27） | ✅ 同上 | 0 + 静音 |
| vivo V1921A | 2020ba9a | — | ✅ 20:53:57（新装） | ✅ 20:54:19（新装） | ✅ 同上 | 0 + 静音 |
| vivo V2055A | 192.168.0.141:5555 | — | ❌ 未安装（仍 3.5.145/436；前台 `com.pdfreader.lite` 占用） | ❌ 未安装（仍 1.0.16/17） | — | 已设 0/静音，未强行打断使用 |
| X500 | — | — | 未触碰（旧版） | — | — | — |

- 荣耀平板安装确认顺序：勾选「已了解此应用未经荣耀应用市场检测，可能存在风险」→「继续安装」→ 锁屏密码框输入 `250601` → 回车。主 App 与接收端均按此完成。
- 平板首次调用 `install-apk.ps1` 因脚本重复点「继续安装」未勾选复选框而 stall 失败；随后按上述人工/UI 顺序完成，版本与 lastUpdateTime 核对通过。

## UI 截图清单（`artifacts/3.5.155-real/ui/`）
### 主 App 3.5.156（正式包）
- `KBUS_main_156_home_dark.png`：深色首页，Hero 副文案两行完整、投屏卡副文案两行完整（P2-a 修复验证）。
- `D803_156_main_home_light.png`：X21A 浅色首页，Hero/快捷入口/投屏卡/底部导航/状态卡对比与热区正常。
- `PAD_156_home_light_landscape.png`、`PAD_156_store_light_landscape.png`、`PAD_156_me_light_landscape.png`：平板横屏 2560×1600 浅色首页/服务商店（侧栏 + 双列卡片 + 右侧详情栏）/我的。
- `PAD_156_home_dark_landscape.png`、`PAD_156_store_dark_landscape.png`、`PAD_156_me_dark_landscape.png`、`PAD_156_theme_sheet_dark_landscape.png`：平板横屏深色同组页面与外观 Sheet。
- `PAD_main_home_light_landscape.png`：平板首次横屏旧 3.5.155 记录（界面实际深色）。
- 复用上一轮 3.5.155 手机端逐页截图（界面结构/设计系统相同，仅两处文字/箭头修复）：`KBUS_main_home_top.png`、`KBUS_main_store_dark.png`、`KBUS_main_svc_detail_dark.png`、`KBUS_main_tasks_dark.png`、`KBUS_main_task_sheet_dark.png`、`KBUS_main_confirm_delete_dark.png`、`KBUS_main_more_sheet_light.png`、`KBUS_main_settings_light.png`、`KBUS_main_theme_sheet_light.png`、`KBUS_main_settings_dark.png`、`KBUS_main_settings_dark_landscape.png`。

### 接收端 1.0.27 / 1.0.26 问题与修复
- `KBUS_receiver_home.png`、`KBUS_receiver_home_scrolled.png`、`KBUS_recv127_selfcheck.png`：修复前 1.0.26 首页/自检横向挤压窄列（P1-b 证据）。
- `KBUS_recv127_home_fixed.png`、`KBUS_recv127_midcards.png`、`KBUS_recv127_selfcheck_fixed.png`：1.0.27 纵向卡片与 2×2 按钮修复后。
- `D803_156_home_light.png`：X21A 正式 1.0.27 首页纵向卡片正常（画面为深色电视端风格）。
- `KBUS_recv127_player_osd.png`、`KBUS_recv127_autonext_osd.png`：KBUS 播放页 OSD、AutoNext 标题。
- `D803_127_player_osd.png`、`D803_127_track_panel_paused.png`、`D803_127_track_panel_down.png`、`D803_127_track_panel_selected.png`：X21A 横屏播放 OSD、长按 MENU 轨道面板、DOWN 后焦点移动。

## 真机功能补测结果
| 项目 | 设备 | 结果 | 证据/说明 |
|---|---|---|---|
| 接收端 SOAP API 核心 E2E 20 项（SetURI/Play/状态、SetVolume 35→0、SetMute 1、Seek+位置推进、TrackDuration、Pause/Play、AutoNext、Previous 清空 queuedNext、SetNext/Next、Stop、音量保持 0） | KBUS | ✅ 20/20 PASS | `artifacts/3.5.155-real/api-e2e-kbus.log` |
| 播放页 OSD / 发送端胶囊 / 静音徽标 / 安全区 | KBUS、d803 | ✅ PASS | 截图见上，无溢出 |
| AutoNext 标记标题历史 / OSD「自动连播：第二集」 | KBUS | ✅ PASS | 截图与 GetMediaInfo title 核对 |
| 远程音量/静音 | KBUS、d803 | ✅ PASS | KBUS 35→0，d803 SetVolume 0 GetVolume=0 + Mute；最终保持 0 |
| 远程进度/快进快退 | KBUS API | ✅ PASS | Seek 到 00:00:02 后位置推进；d803 面板暂停 00:01 进度正常 |
| 轨道面板焦点（Android 9） | d803 | ✅ PASS | 长按 MENU 打开，初始焦点 `en`，DOWN 后高亮移至 `字幕：关闭` |
| 平板宽屏侧栏/双列/右侧详情/主题切换 | 平板 | ✅ PASS | 横屏深/浅色截图，切换立即生效 |
| 平板安装队列恢复/中断任务展示 | 平板 | ✅ PASS（展示） | 服务商店顶栏「安装任务 · 4 项」显示「苹果CMS 影视站 已中断 · 可重试，停在 4%，已下载文件保留」；未重试/未验证杀进程重放 |
| LanPortal 守卫体检/一键修复、8086/8446 自启恢复 | KBUS/d803/平板 | ⏭ 未测 | 8086/8446 当前未监听（未开启 LanPortal；平板 maccms 仅装到 4%），不虚报通过 |
| 接收端 86 项全量 E2E / 字幕 16 项 / 音频续播 / 队列编辑 | — | ⚠ 部分 | 本轮跑 20 项 API 核心 + 轨道面板/播放 OSD；其余未逐条执行 |
| 3.5.151~154 会话恢复/连续后台自动连播专项 | — | ⚠ 主机通过，真机未全量 | 主机 harness 全 PASS；真机仅覆盖 AutoNext/Previous/Next/Stop API 核心 |

## 发现并修复
- P2-a 主 App 首页 Hero/投屏卡副文案单行截断 → 两行（已进 3.5.156，KBUS 截图确认）。
- P2-b 主 App 服务详情目录行双箭头 → 去尾 `›` 再统一 chevron（已进 3.5.156；复用上一轮截图定位，本轮未重截该页）。
- P1-a 接收端首页卡片横向挤压 → 纵向布局（已进 1.0.27，KBUS/d803 截图确认）。
- P1-b 接收端自检对话框横向挤压/按钮换行 → 纵向+2×2 按钮（已进 1.0.27，KBUS 截图确认）。

## 主机验证（3.5.156 断言）
- `UiDesignHarness` 66/0；`SessionRecoveryHarness` 107/0；`SenderRecoveryHarness` 117/0；`CastQueueHarness` 95/0；`AudioResumeHarness` 75/0；`CastVolumeHarness` 114/0；`CastSeekHarness` 106/0；`RestoreBoundaryHarness` 62/0；`BackgroundNextHarness` PASS；`BackgroundNextChainHarness` PASS。日志目录 `artifacts/3.5.156-integration/hostmatch/`。

## 遗留 / 下一步
1. V2055A：待 `com.pdfreader.lite` 释放后重装正式 3.5.156 + 1.0.27，并做手机竖屏 UI 截图与基础功能。
2. 机内启用 LanPortal 后补测守卫体检/一键修复与 8086/8446 自启恢复；平板补装 maccms 成功后再测。
3. 接收端 86 项全量 E2E、字幕 16 项、音频续播、队列编辑在后续夜间窗口逐项补齐。
4. X500 仍为旧版，待确认是否纳入。
