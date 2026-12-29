# 夜间真机回归清单与结果（3.5.132 模板安装任务队列 / 守卫收口 / 商店性能）

> 执行时间：2026-12-29 22:10–22:45（本地）
> 版本：主 App `3.5.132 / versionCode 423`；未改接收端（沿用 1.0.5 / vc6）。
> 当前状态：**本版重点真机验证已执行并回填；部分平板队列真机 / 旧累积项仍待补**。不得用 AVD 结果冒充真机；已执行项见下。

## 0. 物料

- 主 App clean 离线构建：`D:\work\virtual\build-35132\app\outputs\apk\debug\app-debug.apk`，`192,128,316 B`，SHA-256 `3bc88223fdb67cd31f151a9aa66b4a1ff06361439b1c4ae8ef8e0ba6f83388e3`，MD5 `16c2983b16bacbd7d660b7586ba3d11a`。
- 分卷：`artifacts\apk-parts-3.5.132\`（manifest + part0~part11，12 卷），本地重组 `192128316 True`。
- Gitee Release：`v3.5.132`（id `1539873`），13 个附件（附件 id `4437102/4437104/4437110/4437111/4437115/4437117/4437122/4437126/4437129/4437131/4437133/4437134/4437135`）。匿名逐卷/整包校验 `total 192128316 full_sha_ok True all_ok True`（`artifacts\3.5.132-real\release-verify.log`）。旧 `v3.5.131` 13 个 APK 分卷附件已清理（API 确认剩余 `v3.5.131.zip` / `v3.5.131.tar.gz` 源码包 2 项；日志 `cleanup-35131.log`）。
- 设备：`2020ba9a`（vivo V1921A Android10）、`A3FEUN4104H03842`（荣耀 HEY2-W09 平板 Android14，安装密码 250601）、`d803a8e7`（vivo X21A Android9）、`192.168.0.141:5555`（V2055A Android14 无线）、`emulator-5554`（AVD Android15 x86_64）；KBUSQGGE998HH6R4 离线未测；未触碰 X500。

## 1. 安装 / 版本校验（四台物理机 + AVD）

- [x] `2020ba9a` 安装新 clean APK 成功：`versionCode=423 / versionName=3.5.132`，lastUpdateTime 22:14:54。
- [x] `d803a8e7` 安装成功：423 / 3.5.132，lastUpdateTime 22:15:54。
- [x] `192.168.0.141:5555`（V2055A）安装成功：423 / 3.5.132，lastUpdateTime 22:16:48；新 build 落盘 `files/agentos-perf.log` 可读，证明安装包含最新 PagePerf。
- [x] `A3FEUN4104H03842` 荣耀平板安装成功：423 / 3.5.132，lastUpdateTime 22:18:27（风险页「继续」→ 勾选已知风险 →「继续安装」→ 锁屏密码 250601）；装后平板短暂离线，未完成本版队列复测。
- [ ] `base.apk` 哈希逐机核对（本轮已核对版本/更新时间；AVD 同源码 pre-clean 已完成队列测试）。
- [ ] KBUSQGGE998HH6R4 上线后补装 3.5.132 并补测。

## 2. 3.5.132 高优 Bug：模板安装持久化任务列表 + 串行队列（AVD + 真机）

- [x] AVD `emulator-5554`（Android 15 x86_64，3.5.132 同源码）：OpenList「安装→放后台」任务列表出现「安装中 4%」；FileBrowser「安装→放后台」弹「已加入安装队列 · FileBrowser 文件管理 / 排队中（前面还有 1 项）」且任务列表显示「安装中 1 · 排队 1」，未覆盖前一个任务。
- [x] AVD 取消：取消 FileBrowser 确认后任务显示「已停止 / 重试」，不误伤运行中的 OpenList。
- [x] AVD Activity 重建：返回销毁 Activity 后重新进入商店，任务列表恢复。
- [x] AVD 进程重启：`am force-stop` 后重启，任务列表恢复为「失败 1 · 已停止 1」，OpenList 显示中文中断原因并可「重试」。
- [x] 商店去闪烁代码验证：`storeTick` 改为固定 6s + 状态指纹变化才重绘，状态不变不刷新；AVD 操作中无 1.3s 整页重绘。
- [ ] 平板（A3FEUN）连续点 3~4 个模板放后台全部入列表的真机复测（平板安装后离线，待上线补）。
- [ ] 平板横屏任务列表展示复测（待上线补）。
- [ ] 失败任务真实网络失败路径（下载/apt 失败）与重复点同一模板/已装模板提示真机复测（AVD 已覆盖取消/重启恢复；防重逻辑已在源码实现）。

## 3. maccms 网站守卫收口（2020ba9a 真机）

- [x] 2020ba9a maccms 8091 运行中，服务详情「网站守卫体检报告」可达；最终状态 **「状态：已通过 · 通过 13 项」**。
- [x] 新增检查「VIP 文案清理」「分享锚点清理」均 ✓；会员入口清理/会员路由 302/模板缓存/`mac_group` 3 用户组/`mac_type` 24 分类/PHP-FPM/nginx 运行态均验证通过（`guard132-results.json`、`guard-export-35132-final.txt`）。
- [x] 完整日志弹窗显示「网站守卫完整记录」「网站守卫体检报告」；复制/导出通过（导出 `/sdcard/Download/agentos-site-guard-20261229-223523.txt` 16,644 B、11,284 字符；`token/sid/passwd` 命中 0）。
- [x] `heal busy`（「正在修复网站…」/按钮禁用）在较早一轮真机运行中捕获并截图 `guard-healing.png`；最终一轮因修复过快 dump 未赶上，不视为功能失败。
- [x] 脱敏规则单测 `TestRedact.java` PASS：`token/sid/access_token/password/passwd/pwd` 与 `Authorization: Bearer/Basic` 全部替换 `***`（`redact-test.log`）。
- [x] 前台 HTML 核验（前序构建，源码清理逻辑相同）：`home-guard.html`、`detail-guard.html`、`play-guard.html` 中详情/播放页 `VIP 0`、`分享 0`、`邀请 0`，`open-share/play_share/play-but-item--share/playbtn/am-share/mac_vip_badge` 均 0；仅剩注释与 JSON 配置路径中的 `vip` 字符串。

## 4. V2055A 服务商店性能（真机）

- [x] `PagePerf` 私有文件落盘 `files/agentos-perf.log` 在 V2055A 可读取（vivo user 机型 logcat 第三方日志为空）。
- [x] 实测：`store_render ms=43 / 29 / 33 / 36`（match=77）；点开已装 Gitea 模板卡片 `template_detail key=gitea view=phone ms=128`；均 ≤1.5s（证据 `artifacts\3.5.132-real\v2055-agentos-perf.log`）。
- [x] 商店 77 模板 · 6 类 · 已装 4 · 在跑 4，筛选项/卡片正常；V2055A 之前误装 OpenList（:5244）仍在运行并保留。
- [ ] 商店滚动/搜索/筛选全量回归与横屏详情补测（时间窗口未执行）。

## 5. 2020ba9a 3.5.127 非标准/DASH 自动跳 ep2 端到端（真机）

- [x] 页面 `http://192.168.0.63:8766/page127/fallback-ep1.html` 加载；设备列表可见 PC-Mock-DMR（192.168.0.63:49170）；EP1 手动选设备后开始投屏。
- [x] 模拟 DMR 播完（`http://192.168.0.63:49170/debug/finish`）后，App 自动跳 `127 兜底自动下一集 EP2 DASH`、显示 `自动连播下一集 · 00:12 / 01:20`，mock DMR 日志出现第二次 `SetAVTransportURI`；脚本 `dash_ep2_2020ba9a.py` **6/6 PASS**（`dash-ep2-e2e.log`）。
- 说明：最初 `/debug/finish` 打到 49155 手动 mock（非投屏目标 49170）因此未跳转；改打 49170 后通过。证据 `artifacts\3.5.132-real\2020ba9a\dash-*`。

## 6. 其他回归

- [x] 现有服务安装 / 启动回归：2020ba9a maccms 8091 重启后返回 200，守卫 13 项通过；V2055A 现有 Gitea/苹果CMS/OpenList/Memos 运行中未受影响。
- [ ] 旧 3.5.111~3.5.119 五号机真机累计项（仍沿用 `tools\night-regression-3.5.131.md` 历史清单跟踪）。
- [ ] Android 8/API<28 接收端 GIF 降级、平板横屏、V2055A 接收端互投、KBUS 离线未测。

## 7. 发版与文档

- [x] clean 离线构建 423/3.5.132，12 卷 + manifest，本地重组一致。
- [x] Gitee Release `v3.5.132`（id `1539873`）发布，更正标题为「v3.5.132 模板安装任务队列、网站守卫收口与商店性能优化」；13 个附件匿名逐卷/整包校验 `all_ok True`。
- [x] 清理 `v3.5.131` 旧 13 个 APK 分卷附件（保留 Release 说明/tag/本地备份 `apk-parts-3.5.131`）。
- [x] 回填 README、roadmap、release-3.5.132、app-update、本文件；commit/tag/push。
