# 夜间真机回归 3.5.155（主 App 446）+ 接收端 1.0.26（vc 27）+ 3.5.154 遗留

时间：2026-12-31 起（含 3.5.154 及更早遗留）；当前 **adb devices 全部离线**，按约定只做纯软件推进与主机验证，以下真机项留待设备上线逐项销账。测试期间若设备上线，继续按媒体音量 0/静音执行。

## 3.5.155 主机验证结果（本轮）

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 设计系统与 UI 静态验证：浅/深色色板与文字对比度、圆角/间距/48dp 触控、统一 Sheet/确认框、首页 Hero/快捷/投屏卡、导航 vector 与任务角标、服务详情状态卡+操作区+凭据卡、商店/队列 chip、设置外观、迷你条胶囊/进度/音量行与公开接口、通知图标/样式、44+ 个 vector 合法存在、无 Material/新依赖、兼容文案与版本 446/3.5.155 | PASS **66/66**（`UiDesignHarness`，0 FAIL） | `artifacts/3.5.155-integration/hostmatch/ui-design.log` |
| 既有后台连播/恢复/队列/音量/进度回归：`BackgroundNextChainHarness` **116/116**、`BackgroundNextHarness` 52、`SessionRecoveryHarness` **107/107**、`SenderRecoveryHarness` **117/117**、`CastQueueHarness` 95/95、`AudioResumeHarness` 75/0、`CastVolumeHarness` 114/0、`CastSeekHarness` 106/0、`RestoreBoundaryHarness` 62/62 | PASS（全部 0 FAIL） | `artifacts/3.5.155-integration/hostmatch/{background-next-chain,background-next-regression,session-recovery-regression,sender-recovery,cast-queue-regression,AudioResumeHarness,CastVolumeHarness,CastSeekHarness,restore-boundary}.log` |
| LanPortal 导出 JS（`recent.js` / `castui.js`）`node --check` | PASS（均 exit 0） | `artifacts/3.5.155-integration/hostmatch/{js-check-recent,js-check-castui}.log`、`export.log` |
| 主 App clean 离线构建 | PASS 446/3.5.155；192,304,594 B；SHA-256 `3120c03e491c9d2845d2288ef5c350994f366c53e4a8bc8508222c639be3aed1`；MD5 `2B62656B676D934F773EA439BB9FFE12`；aapt 446/3.5.155，minSdk 26/targetSdk 28/compileSdk 35；分卷 12 卷重组一致 | `artifacts/3.5.155-main/{build.log,badging.txt,split.log}` |
| 接收端 1.0.26 单测/构建 | PASS：`:domain:test --offline` **195 tests / 0 failures / 0 errors**（domain 零改动，旧基线无回归）；`:app:clean :app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` 27 / 1.0.26，权限 10 项与 1.0.25 逐项一致无新增危险权限、无 `.so`；APK 7,102,659 B / SHA-256 `79d30b40bab9ad6a62c1676201767e6a1ceeeabd72b56aa03d1037f6b1ba949a` / MD5 `521573441e466bbaf23b5b0aa772702d` | `artifacts/castreceiver-1.0.26/{domain-test.log,app-assemble-debug.log,badging.txt,SHA256SUMS.txt,hashes.txt}` |
| 主 Release 13 附件逐卷匿名校验 / 清 v3.5.154 旧附件 | PASS：主 Release `v3.5.155` 13 附件匿名逐卷 SHA-256 全一致；旧 `v3.5.154` 13 附件已清理 `left 0` | `artifacts/3.5.155-main/{release-verify.log,cleanup-35154.log}` |
| 接收端 1.0.26 Release 匿名校验 | PASS：接收端 Release `castreceiver-v1.0.26` 附件匿名下载校验通过 | `artifacts/castreceiver-1.0.26/release-verify.log` |

## 3.5.155 UI 真机视觉验收（设备上线后执行，未执行）

> 主机未做离线截图/布局渲染；以下均为待真机目检项，不构成真机通过。

### 主 App（手机 + 平板；浅色 + 深色各一轮）
- [ ] 顶栏：品牌标、状态胶囊（检查中/环境就绪/待初始化/运行中）颜色对比、留白，深色模式状态栏/导航栏跟随主题。
- [ ] 首页：Hero 卡（设备/运行状态）、快捷入口四宫格（终端/服务商店/文件/更多）点击跳转正确、正在投屏卡有/无投屏两种文案与点击打开控制面板；长标题/设备名截断不挤爆。
- [ ] 底部导航：五项 vector 图标 + 文字、选中态软色圆角底、未选中态，任务角标显示运行+排队数（0 隐藏，>99 显示 99+）；平板竖屏/横屏（>=1000dp）左侧栏条目选中态与 48dp 触控、无拉伸。
- [ ] 服务页：卡片 18dp 圆角/图标/chevron；服务详情状态卡 + 操作按钮区（48dp，图标随状态）+ 端口/凭据卡复制成功 toast + 日志/终端入口；动态错误卡/低电卡/目录卡/日志卡在浅/深色下可读。
- [ ] 服务商店：卡片图标/名称/简介/状态徽标/安装进度/操作按钮；安装队列进度条 tint 与状态 chip（排队/安装中/已完成/失败中断可重试）；空态/加载态/错误态图标与中文引导。
- [ ] 设置页「外观」卡：跟随系统/浅色/深色切换立即生效并保留当前选中勾；分组卡片与开关/选择项对齐。
- [ ] 菜单与弹窗：更多菜单、任务操作菜单（运行时禁用项 alpha/toast）、清空任务历史（只清跑通/只清失败/全部清空二次确认）、服务菜单（移除二次确认）、瘦身确认、模板安装确认/不可用提示；Sheet 小屏高度可滚动、大屏限宽居中、危险项红色且取消可回退、旋转/切后台后不泄漏。
- [ ] 迷你条：胶囊圆角/描边/阴影，进度条可视且随播放推进，暂停/继续/打开/停止、音量−/静音/音量+/下一集、−10s/+10s/进度文案均易点（48dp）；浅/深色与通知栏/普通通知图标颜色正常。
- [ ] LanPortal Web 端（手机 + 电脑浏览器）：最近投屏卡片、投屏控制面板圆角/阴影/按钮/深色模式；原有按钮功能与 JS 交互不回归。

### 接收端（TV 盒子 / 手机横屏；深色电视端）
- [ ] 首页：状态卡 / 未授权引导卡 / 自检卡图标、分组层级、聚焦态强调色描边、安全区 insets 不遮挡。
- [ ] 自检对话框：成功绿 / 警告琥珀 / 错误红 / 信息灰 状态图标与文案分组着色。
- [ ] 播放页 / OSD / 音量 HUD / 音频卡片 / 音轨面板：深色卡片、文字对比度、顶底栏安全区、遥控器方向键焦点与点击路径。
- [ ] 通知栏：渠道、图标、颜色与既有动作；`btn_save` / `btn_cancel` ID 与中文文案、点击路径兼容真机自动化脚本。

## 3.5.154 遗留真机项（历史）

- 连续后台自动连播多集链（EP2→EP3/EP4… 不重开 WebView、每集 completed/历史/标题/进度、去重/50 集上限/10s 超时/失败终止、Stop/低电/新投屏/关自动连播取消、token 清理）。
- 接收端 AutoNext 标记：旧当前项入历史栈且 Previous 可达、音量/静音/字幕音轨偏好保留、无标记新投屏仍清队列/历史、交接期带标记源取消旧恢复、OSD/通知「自动连播：新标题」。

## 3.5.153 及更早遗留（历史）

- `RestoreBoundaryHarness` 对应的发送端未及时附着 Next 预载恢复、LanPortal 直连恢复降级与 30s 恢复窗口真机回归。
- 86 项控制点 E2E、字幕 16 项、断网恢复、投屏最低音量边界、通知栏/队列模式、DLNA 多设备并行回归。


## 3.5.156 真机验收回填（2026-12-31 20:15–21:00）

- 3.5.155 夜间清单的 UI 验收在真机发现 2 个主 App P2（Hero/投屏卡文案截断、详情目录双箭头）和 2 个接收端 P1（首页/自检卡片横向挤压、按钮换行），均已修复并合入 3.5.156/447 与接收端 1.0.27/28。
- 正式 clean 包已在 KBUS(V1986A)、d803(X21A)、平板 HEY2-W09(.142:5555) 与 2020(V1921A) 安装并核对 base.apk SHA-256；V2055A 因 PDF 阅读器占用未安装成功。
- 完整真机 PASS/FAIL、截图清单、未覆盖项与遗留见 `tools/night-regression-3.5.156.md`；release 变更见 `tools/release-3.5.156.md`。
