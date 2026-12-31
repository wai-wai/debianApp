# v3.5.155（versionCode 446）主 App + 接收端 1.0.26（vc27）UI 视觉与交互升级

设备本轮仍离线，以下为纯软件/主机验证结果；真机安装、UI 视觉验收与业务回归项已写入 `tools/night-regression-3.5.155.md`，未虚报真机通过。

## 主 App 3.5.155 / 446

### 统一设计系统（纯 Framework，无新依赖）
- 新增 `UiDesign.java`：集中浅/深双主题色板（背景 / 卡片 / 次级面板 / 描边 / 主次文字 / 强调 / 成功 / 警告 / 错误 / 软色底），间距 `S1..S5`、圆角（卡片 18dp、小卡 14dp、按钮 12dp、Sheet 22dp、胶囊 999）、最小触控 48dp。
- 圆角卡片、分组标题、状态胶囊、软色图标底座统一；状态栏/导航栏继续跟随主题；新增 44 个 `ic_ui_*` vector drawable + `ic_stat_agentos` 通知小图标，图标由 `UiDesign.icon` 运行时上色；不再用 emoji 代图标；不引入 Material / 新离线依赖。

### 首页、导航与信息层级
- 顶栏改为卡片化底色（品牌标 + 状态胶囊）；首页新增「设备与运行状态」Hero 卡、「快捷入口」四宫格（终端 / 服务商店 / 文件 / 更多）与「正在投屏与最近使用」卡（实时显示设备名、标题、链状态，点击打开投屏控制面板）。
- 底部导航保留原五项（概览 / 功能 / 任务 / 文件 / 我的），改用 vector 图标 + 文字、选中态软色圆角底、未选中透明；任务 tab 增加运行中+排队数角标（>99 显示 99+）。宽屏侧栏条目图标同步 vector、最小高度 48dp；保留原有手机单列 / 平板 / 宽屏（>=1000dp 侧栏 + 多列）布局逻辑。
- 按钮 / 输入框 / 空状态全面统一：`ghostBtn` / `primaryBtn` 最小高 48dp、圆角 12dp、按中文标签自动前置图标；空状态 72dp 图标容器 + 中文引导；`smallCard` / `bigCard` 18dp 圆角 + elevation + 40/44dp 图标容器 + chevron。

### 菜单、弹窗与页面统一
- 新增统一圆角 BottomSheet 菜单 `UiDesign.showSheet`（拖拽把手、分组标题、图标软底、主/副文案、危险项红色底、禁用态、底部「取消」，大屏限宽）与居中圆角确认框 `UiDesign.confirm`（危险操作红色主按钮）。
- 已迁移：更多菜单（终端 / 软件包 / 环境与备份 / 设置与诊断）、任务操作菜单（复制命令/输出、重跑/填入、存成卡片、删除二次确认）、清空任务历史（按结果清理 + 全部清空二次确认）、服务菜单（详情/复制地址/移除二次确认）、外观主题（跟随系统/浅色/深色）、瘦身确认、模板安装确认/不可用提示；保留原动作、关键中文文案与点击路径。
- 服务详情页：状态卡（服务名 + 状态 + 改端口 + 低电/资源信息）+ 圆角操作按钮区（启动/停止/重启/自检/日志等，48dp、自带图标）+ 端口/凭据卡（复制按钮带图标）+ 日志/终端入口 14dp 信息行（可点击项带 chevron）。
- 服务商店与安装队列：卡片 18dp 圆角 + elevation，突出图标箱、名称、简介、状态边框/徽标（警告/强调/普通），操作按钮带图标；任务列表统一进度条 tint 与状态 chip（排队 / 安装中 / 已完成 / 失败中断可重试）。
- 设置页新增「外观」分组卡片入口（当前主题 + 说明）；投屏迷你条整条胶囊化（24dp 圆角 + 描边 + elevation）：可视化进度条、暂停/打开/停止药丸、音量−/静音/音量+/下一集独立一行（48dp 触控）、−10s/+10s 与进度文案保留；通知栏使用 vector 动作图标、大文本样式、品牌小图标与配色；普通通知统一图标/分类/颜色。
- LanPortal Web 端最近投屏与投屏控制面板 CSS 圆角/阴影/按钮/深色适配同步升级，所有 JS 逻辑、元素 ID 与文案未改。

## 接收端 1.0.26 / vc27

- 新增 `colors.xml` / `dimens.xml` 电视端深色设计系统（背景 / 卡片 / 次级卡片 / OSD / 描边 / 三级文字 / 强调 / 成功 / 警告 / 错误 / 圆角 / 间距 / 字号）。
- 首页状态卡 / 引导卡 / 自检卡统一 24dp 矢量图标与分类着色（去 emoji 前缀），聚焦态强调色描边；自检结果按成功 / 警告 / 错误 / 信息分组图标与颜色；根容器接入系统栏/刘海安全区。
- 播放页底色 / 上下渐变遮罩 / 居中浮层 / 音量 HUD / 音频卡片 / 音轨面板统一深色卡片风格，顶底栏安全区适配；通知保持既有渠道与 Builder。
- 保留全部既有控件 ID（`btn_save` / `btn_cancel`）、中文文案、点击/遥控器焦点路径、错误码与播放 / DLNA / AutoNext / 恢复交接 / 队列 / 字幕音轨 / 音量静音语义；未新增依赖、未新增危险权限、无 `.so`。

## 主机验证

- 新增 `UiDesignHarness`：**66/66 PASS**（设计系统 token 与浅/深主题、文字对比度计算、卡片/圆角/触控、Sheet/确认框、首页卡片、导航角标、服务详情/商店/队列、迷你条接口与控件、通知样式、vector 资源存在与合法性、无 Material/新依赖、版本断言、兼容文案）。
- 回归：`BackgroundNextChainHarness` **116/116**、`BackgroundNextHarness` 52、`SessionRecoveryHarness` **107/107**、`SenderRecoveryHarness` **117/117**、`CastQueueHarness` 95/95、`AudioResumeHarness` 75/0、`CastVolumeHarness` 114/0、`CastSeekHarness` 106/0、`RestoreBoundaryHarness` 62/62，全部 0 FAIL。
- LanPortal 导出 `recent.js` / `castui.js`：`node --check` 均 exit 0。
- 主 App clean 离线构建：`gradlew.bat -I artifacts/_build35155.gradle clean :app:assembleDebug --offline --console=plain --no-daemon`，**BUILD SUCCESSFUL**。
  - APK：`artifacts/3.5.155-main/AgentOS-3.5.155-debug.apk`，**192,304,594 B**，SHA-256 `3120c03e491c9d2845d2288ef5c350994f366c53e4a8bc8508222c639be3aed1`，MD5 `2B62656B676D934F773EA439BB9FFE12`；aapt 复核 `com.agentos.vmprobe` versionCode **446** / versionName **3.5.155**，minSdk 26 / targetSdk 28 / compileSdk 35。
  - 分卷：`artifacts/apk-parts-3.5.155/`（manifest + `apk.part0..11`，12 卷 / 16MiB），重组 `192,304,594 B` 且 SHA-256 与整包一致。
- 接收端 `:domain:test --offline --console=plain --no-daemon`：**195 tests / 0 failures / 0 errors**（domain 代码零改动，旧基线全部通过）；`:app:clean :app:assembleDebug --offline` BUILD SUCCESSFUL。
  - APK `artifacts/castreceiver-1.0.26/AgentOS-CastReceiver-1.0.26.apk`：**7,102,659 B**，SHA-256 `79d30b40bab9ad6a62c1676201767e6a1ceeeabd72b56aa03d1037f6b1ba949a`，MD5 `521573441e466bbaf23b5b0aa772702d`；包名 `com.agentos.castreceiver` versionCode **27** / versionName **1.0.26**，权限与 1.0.25 逐项一致（10 项）无新增危险权限、无 `.so`。

## 发布与未完成真机项

- 发布校验：主仓 https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.155 13 附件匿名逐卷下载校验；接收端 https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.26 附件匿名下载校验；旧 `v3.5.154` 13 附件清理。具体附件 ID 与校验结果见 `artifacts/3.5.155-main/release-verify.log`、`artifacts/castreceiver-1.0.26/release-verify.log`。
- 本轮设备离线，未做 adb 安装 / 截图 / 真机视觉验收；待真机项见 `tools/night-regression-3.5.155.md`（手机/平板、浅/深色、各页面/菜单/弹窗视觉验收与既有业务回归）。
