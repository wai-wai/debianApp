# v3.5.156（versionCode 447）主 App + 接收端 1.0.27（vc28）真机验收修复

基于 3.5.155/446 与接收端 1.0.26/27 的 UI 视觉升级，本轮完成 vivo V1986A、vivo X21A、荣耀 HEY2-W09 平板与 vivo V1921A 真机安装、浅/深色 UI 目检和功能补测，修复发现的问题后重新 clean 构建、发版并完成正式包 SHA-256 核对。

## 主 App 3.5.156 / 447
- 首页 Hero 卡副文案与投屏卡副文案：由单行截断改为最多两行，解决 `vivo V1986A · Android 12 · …` 被状态胶囊/右侧挤压截断的问题（`homeHeroSub`、`homeCastSub`）。
- 服务详情 `svcLine`：当组合文本已自带 `›` 时先去掉尾部箭头再设置统一 vector chevron，消除目录行双箭头。
- 版本号 `447 / 3.5.156`；其余功能、协议与文案不变。

## 接收端 1.0.27 / vc28
- 首页 `addCard` 由横向 `icon + 文本列 + 胶囊` 改为纵向结构：顶行 icon+标题(weight)、说明通栏 13sp、底行右侧胶囊按钮；解决手机竖屏文字被挤成 4–6 字窄列的问题，保留 `tag=title`、点击/焦点/文案。
- 自检对话框 `checkRow` 改为纵向：顶行 icon+标题(weight)、状态说明通栏、action 胶囊右对齐；`showSelfCheckDialog` 宽度改为 0.94 屏宽，底部四个按钮改为 2×2 等宽两行（复制诊断/分享、导出诊断/关闭），解决「导出诊断」换行与内容挤压。
- 版本号 `28 / 1.0.27`；权限保持 10 项、无 `.so`。

## clean 离线构建与产物
- 主 App：`gradlew.bat :app:assembleDebug --offline -I artifacts/_build35156.gradle --console=plain`（独立 `build-35156` 空目录）**BUILD SUCCESSFUL in 1m 12s**。
  - `artifacts/3.5.156-main/AgentOS-3.5.156-debug.apk`，**192,304,594 B**，SHA-256 `1708361ef99e9913dcfe894f78c912cb576ffe5c8bed5589e5931fd541afe5ee`，MD5 `fae2f2a783ccc6579e74bb17909c8234`；aapt：`com.agentos.vmprobe` versionCode **447** / versionName **3.5.156**。
  - 分卷 `artifacts/apk-parts-3.5.156/`：manifest + `apk.part0..11`（12 卷 / 16MiB），重组大小与 SHA-256 一致。
- 接收端：`gradlew.bat :app:assembleDebug --offline -I artifacts/_build_recv1027.gradle --console=plain`（独立 `build-recv1027` 空目录）**BUILD SUCCESSFUL in 18s**。
  - `artifacts/castreceiver-1.0.27/AgentOS-CastReceiver-1.0.27.apk`，**7,103,347 B**，SHA-256 `43111fedc3c11831975298d2689f421ac938f8bc8372278e75274ba71a274a88`，MD5 `83573f71de7f2d97442193156614e705`；aapt：`com.agentos.castreceiver` versionCode **28** / versionName **1.0.27**。

## 真机安装与校验（正式 clean 包）
- KBUSQGGE998HH6R4（vivo V1986A）：主 App 升到 3.5.156/447（lastUpdateTime 20:47:41），接收端升到 1.0.27（20:50:56）；`base.apk` SHA-256 逐一匹配完整包。
- d803a8e7（vivo X21A）：主 App 3.5.156/447（20:48:18），接收端 1.0.27（20:51:52）；`base.apk` SHA-256 匹配。
- 192.168.0.142:5555（HONOR HEY2-W09 平板，固定无线连接，未用 USB 并发）：主 App 3.5.156/447（20:50:42），接收端 1.0.27（20:53:15）；荣耀确认页按「勾选风险复选框 → 继续安装 → 输入 250601」完成；`base.apk` SHA-256 匹配。
- 2020ba9a（vivo V1921A）：补装主 App 3.5.156/447（20:53:57）与接收端 1.0.27（20:54:19）；`base.apk` SHA-256 匹配。
- 192.168.0.141:5555（V2055A）：仍被 `com.pdfreader.lite` 占用且保持旧版 3.5.145/1.0.16；未强行打断用户，正式包未安装成功（唯一未完成安装设备）。
- 所有参与投屏测试的在线机安装后媒体音量已压到 0/静音（`cmd media_session volume --stream 3 --set 0` 或 `media volume --stream 3 --set 0` + `input keyevent 164`），接收端 SOAP 显式 `SetVolume 0` + `SetMute 1`。

## 真机 UI 与功能验收
- 主 App：KBUS 深色首页（Hero/投屏卡两行修复生效）、d803 浅色首页、平板横屏深/浅色首页+服务商店（侧栏+双列卡片+右侧详情栏）目检通过；KBUS 既有 3.5.155 浅/深色截图清单保留在 `artifacts/3.5.155-real/ui/`。
- 接收端：KBUS 1.0.27 首页纵向卡片与自检 2×2 按钮复测通过；d803 1.0.27 首页修复后布局与播放页 OSD 正常。
- KBUS 接收端 SOAP API 核心 E2E **20/20 PASS**（`artifacts/3.5.155-real/api-e2e-kbus.log`）：SetAVTransportURI/Play/PLAYING、远程 SetVolume 35→0、SetMute、Seek 与位置推进、TrackDuration、Pause/Play、AutoNext 标记切集、Previous 返回并清空 queuedNext、SetNextAVTransportURI/Next、Stop、音量保持 0；OSD/AutoNext 标题截图正常。
- d803（Android 9）轨道面板焦点复测 PASS：长按 MENU 打开音轨/字幕面板，按 DOWN 后焦点高亮从 `en` 移动到 `字幕：关闭`，截图 `D803_127_track_panel_paused.png` / `D803_127_track_panel_down.png`；另留存暂停态播放 OSD 与选中截图。
- 平板：横屏 2560×1600 宽屏布局（左侧栏 + 双列模板卡片 + 右侧详情占位）在深/浅色下正常，服务商店/概览/我的/主题 Sheet 截图留存。
- 主机回归（3.5.156 源码/版本断言）：`UiDesignHarness` **66/66**、`SessionRecoveryHarness` 107/0、`SenderRecoveryHarness` 117/0、`CastQueueHarness` 95/0、`AudioResumeHarness` 75/0、`CastVolumeHarness` 114/0、`CastSeekHarness` 106/0、`RestoreBoundaryHarness` 62/0、`BackgroundNextHarness`、`BackgroundNextChainHarness` 全 PASS（日志 `artifacts/3.5.156-integration/hostmatch/`）。
- 未完成/未覆盖：LanPortal 8086/8446 在在线机未监听（未开启 LanPortal/机内无完整 maccms），守卫体检/一键修复及 8086/8446 自启恢复未实测；接收端 86 项全量 E2E（本轮实际 20 项 API 核心 + 截图/轨道面板补测）、字幕 16 项、音频续播、队列编辑专用项未逐条跑；平板安装队列恢复/多模板仅目检现有中断任务，未做杀进程恢复重放。

## 发布与附件
- 主 App Release：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.156 （13 附件：manifest + 12 分卷，匿名逐卷校验结果见 `artifacts/3.5.156-main/release-verify.log`）。
- 接收端 Release：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.27 （APK + SHA256SUMS，匿名校验见 `artifacts/castreceiver-1.0.27/release-verify.log`）。
- 详细真机证据与遗留项见 `tools/night-regression-3.5.156.md`。
