# 3.5.27 代理后台守护与回前台刷新规划

## 现状与问题
3.5.25/3.5.26 的「故障自动切换」只在代理详情页可见时生效：`miDelayCheck` 要求 `miSpeedOut.isShown()` 才执行静默测速；一旦离开详情页或把 App 退到后台，定时测速就停下，当前节点超时后代理会一直卡在失效节点上，直到底层页面再被打开。

## 方案
- **后台守护条件**：`miDelayCheck` 仍按 `delay_auto` 开关与 10 分钟周期执行，但把触发范围从「详情页可见」扩展为：
  - 详情页可见：沿用原逻辑，静默测速并刷新页面摘要/当前节点行；
  - 详情页不可见（切到别的页面或 App 退到后台）：只要 `auto_failover` 开着且代理总开关 `power` 开着，也执行同一套静默测速；当前节点延迟 <= 0 时自动切到最快可用节点（沿用 3.5.26 跳过已屏蔽节点、按延迟排序的逻辑）。
- **调度入口**：`onResume` 里调用 `scheduleMiDelayTick()`，App 启动/回到前台后 20 秒做首次巡检，之后每 10 分钟一次；代理总开关打开时也重新排一次 20 秒首检。进程被系统清掉后不再运行（不依赖前台服务）。
- **后台切换提示**：后台自动切换时照常落盘 `delays`、更新 `miDelays`/`miDelaysAt`，并 toast 提示「后台巡检：当前节点超时，已自动切到最快节点：…（N ms）」；不强行改未显示的页面控件。
- **回前台刷新**：后台切换标记 `miGuardSwitchedInBg`，回到前台 1.5 秒后若置位，则刷新测速摘要（`miSpeedOut`）并重新读取 `PROXY.now` 更新「当前节点」行。
- **文案**：`miDelayToggleText`、`miFailoverToggleText`、开关 toast 与详情说明补充「离开详情页 / 后台也守护故障切换」。
- `versionCode 319` / `versionName 3.5.27`。

## 验证要点
- 五号机 `2020ba9a` 安装 3.5.27 / 319：
  - 打开代理详情页（代理总开关开、定时测速开、故障自动切换开），通过控制端 `PUT /proxies/PROXY` 把当前节点设为已测超时的 `🇨🇳 中国_01 - nichec.com`。
  - 回到桌面使 App 退后台（可先切回 App 触发 onResume 重排 20 秒首检，再立刻按 Home），等待静默测速完成（约 30–50 秒）。
  - 控制端查询 `PROXY.now` 应自动变为最快可用节点（非超时/非屏蔽节点），无需打开详情页。
  - 重新打开 App 回到详情页，当前节点行与测速摘要同步显示新节点/新时间，说明回前台刷新生效。
- 一号机、三号机安装并复核 versionCode 319 / versionName 3.5.27；WiFi 机跳过；frp 保持暂停。
## 实施结果（2026-12-21）
- 代码已落地 `MainActivity.java`：`miDelayCheck` 用 `uiVisible && miSpeedOut.isShown()` 判定面板是否真的可见（首版只用 `isShown()`，退后台仍返回 true 导致误走前台分支）；面板不可见且 `auto_failover`、`power` 都开时走 `bgGuard` 分支调用 `autoMeasureMihomo(null, null)`；后台切换置 `miGuardSwitchedInBg`，toast 前缀「后台巡检：」且不更新不可见控件；`onResume` 重排 20 秒首检并延时 1.5 秒执行 `refreshMihomoAfterGuard` 刷新摘要与当前节点行；代理总开关打开时也重排首检。
- 最终包：`build-3527/app/outputs/apk/debug/app-debug.apk`，191,630,475 B，sha256 `25f0d4f34011a2e01c80f472cde167e8f0540b488547257fc86d940fe22a2d61`，versionCode 319 / versionName 3.5.27；分卷 `artifacts/apk-parts-3.5.27/`（manifest：part0/part1 各 83,886,080 B，part2 23,858,315 B）。
- 五号机 `2020ba9a` 真机验证：
  - 通过控制端 `PUT /proxies/PROXY` 把当前节点设为刚测速确认超时的 `🇸🇪 瑞典_04 - nichec.com`（本轮 `🇨🇳 中国_01` 返回 1823 ms 未超时，不触发切换），切回 App 触发 `onResume` 后立刻按 Home 退后台：20 秒后（00:07:28）`PROXY.now` 自动从瑞典_04 变为最快可用 `🇩🇪 德国_02 - nichec.com`，全程 App 在桌面后台。
  - 复测两次（00:08:42→00:09:02、00:09:35→00:09:55）均在退后台静默测速后自动切换；`mihomo.xml` 的 `delays_at` 落盘更新。
  - 回前台（00:10 左右）详情页自动刷新：「当前节点：🇩🇪 德国_02 - nichec.com · 383ms」，「上次测速：12-21 00:09 · 可用 79/120 · 最快 德国_02 383 ms」，两个开关文案含「离开页面/后台也守护」「后台也生效」。
- 安装：五号机 `2020ba9a`、一号机 `KBUSQGGE998HH6R4`、三号机 `d803a8e7` 均安装最终版 3.5.27 / 319 并复核 `dumpsys package`；四号机离线充电未安装；WiFi 机按说明跳过；frp 保持暂停。