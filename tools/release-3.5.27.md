# 3.5.27 发版记录

- 版本：`3.5.27` / versionCode `319`
- APK：`build-3527/app/outputs/apk/debug/app-debug.apk`，191,630,475 B，sha256 `25f0d4f34011a2e01c80f472cde167e8f0540b488547257fc86d940fe22a2d61`
- 规划：`tools/plan-3.5.27-proxy-bg-guard.md`
- 真机：五号机 `2020ba9a`（vivo V1921A Android 10，安装并验证后台守护自动切换与回前台刷新）、一号机 `KBUSQGGE998HH6R4`（vivo V1986A，安装并复核 3.5.27 / 319）、三号机 `d803a8e7`（vivo X21A，安装并复核 3.5.27 / 319）；四号机离线充电未安装；WiFi 机按用户说明跳过；frp 保持暂停。
- 功能：
  - `miDelayCheck` 的面板可见判定由 `miSpeedOut.isShown()` 改为 `uiVisible && miSpeedOut.isShown()`：修复首版构建退后台后 `isShown()` 仍为 true 导致误走前台分支的问题。
  - 详情页不可见（切到别的页面或 App 退到后台）时，只要 `auto_failover` 与 `power` 开着，仍按 `delay_auto` + 10 分钟周期执行静默测速；当前节点超时自动切到最快可用节点（沿用跳过已屏蔽节点逻辑）。
  - 后台切换时置 `miGuardSwitchedInBg`，toast 前缀「后台巡检：」且不更新不可见控件；`onResume` 重排 20 秒首检并延时 1.5 秒执行 `refreshMihomoAfterGuard`，刷新测速摘要与「当前节点」行；代理总开关打开时也重排 20 秒首检。
  - 详情页开关与说明文案更新：「节点延迟定时刷新：已开（每 10 分钟静默测一次，离开页面/后台也守护故障切换 · 点一下关）」「故障自动切换：已开（当前节点超时自动切到最快可用节点 · 后台也生效 · 点一下关）」。
- 验证结果：
  - 五号机 `2020ba9a`：控制端把 `PROXY` 设为刚测速确认超时的 `🇸🇪 瑞典_04 - nichec.com`，切回 App 触发 `onResume` 后立刻按 Home 退后台；20 秒后（00:07:28）`PROXY.now` 自动变为最快可用 `🇩🇪 德国_02 - nichec.com`，全程 App 在桌面后台，无需打开详情页。
  - 复测两次（00:08:42→00:09:02、00:09:35→00:09:55）均在退后台静默测速后自动切换；`mihomo.xml` 的 `delays_at` 落盘更新。
  - 重新回到 App 详情页：「当前节点：🇩🇪 德国_02 - nichec.com · 383ms」「上次测速：12-21 00:09 · 可用 79/120 · 最快 德国_02 383 ms」，说明回前台刷新生效；两个开关文案含「后台也守护 / 后台也生效」。
  - 一号机、三号机 `dumpsys package` 均为 versionCode 319 / versionName 3.5.27。
- 截图：`artifacts/3.5.27/bg-refresh.png`
- 附件：Gitee Release `v3.5.27`（id `1485796`，tag peeled 指向提交 `1492a5e`）：`apk-manifest.json`（附件 id `4255305`，662 B）、`apk.part0`（`4255308`，83,886,080 B）、`apk.part1`（`4255311`，83,886,080 B）、`apk.part2`（`4255314`，23,858,315 B）。上传前已删除 v3.5.25 Release `1485613` 旧附件 `4254795 / 4254801 / 4254810 / 4254811`（均 204），仓库保留最近两版 APK 附件 v3.5.26 / v3.5.27。匿名下载 `releases/download/v3.5.27/apk-manifest.json` 返回 HTTP 200 / 662 B，内容 size 191,630,475 / sha256 `25f0d4f3…` 与本地一致。