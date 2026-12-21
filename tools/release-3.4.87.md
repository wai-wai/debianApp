# 3.4.87 发版说明

- 版本：versionCode 279 / versionName 3.4.87
- APK：app-debug.apk，152,716,051 B，sha256 7edd325d5b1886d2617c68b0419df2f65f8cf6cb55a899dabf81839d7a27853c（clean 构建，双机已装 + 分卷上传的同一份）
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.87/apk.part0（83886080 B，sha256 cf88a6bb8a8c2fa462f9b33417b3c42ad42634a60da3cc8ba33dd3d22b12cea7）、apk.part1（68829971 B，sha256 7f0aab7771f2c8adedce9f18ebde77f9ddbbe017905d73514bcd078d3f0665a2）、apk-manifest.json

## 变更

1. **全页面滚动保持加固**（`MainActivity.java`）：
   - 新增共享静态方法 `restoreScrollOnLayout(ScrollView sv, int y)`（`sp()` 之后）：`y<=0` 直接返回；挂 `OnGlobalLayoutListener`，等视图 attach 且 `getChildCount()>0 && getHeight()>0` 后，移除监听并 `scrollTo(0, min(y, max(0, child0.height - sv.height)))`，避免重建后布局未完成时 `scrollTo` 被夹到 0。
   - 服务商店：3.4.86 内联的恢复逻辑替换为 `restoreScrollOnLayout(storeListSv, keepY)`，保留状态指纹 `storeSig()` 不重画优化。
   - 任务列表：记录 `taskScroll`；搜索、清空搜索、切筛选设置 `taskScrollTopPending=true` 才主动回顶；`refreshList()` 开头记录当前 `scrollY`，`listContainer.removeAllViews()` 后保位恢复。后台任务开始/结束触发刷新不再把用户拉回顶部。
   - 概览页：记录 `homeScroll`；`refreshHomeServices()` 30 秒定时刷新重建 `homeSvcBox` 时保位。
   - 包管理：`refreshUpgradableSilently()` 静默检查完成前标 `pkgKeepScrollOnce=true`，`renderPkgRows()` 重建 `pkgList` 时保位；用户手动操作仍按原逻辑。
   - 服务详情：`openService()` 前置 `svcOpenTop=true` 让进入新服务回顶；同一服务内切开关、改端口、刷新状态触发 `renderSvcPage()` 时按 `svcScroll.getScrollY()` 保位。
   - 周期任务弹窗：`openCronList()` 4 秒自动重画前记录 `sc.getScrollY()`，重画后恢复。
2. **真机验证（一号机 2020ba9a，Android 10，3.4.87 / 279）**：
   - 安装 `lastUpdateTime` 14:13:52，启动显示 v3.4.87。
   - 任务列表：提交 `sleep 20` 任务后返回列表，收起软键盘，向下滑到底部（可见「定时 · 采集当天入库（红牛）5 m 13 s exit 0」）；等待 24 秒任务完成触发列表刷新，仍停在底部原位置，未回顶（`tasks-bottom-before.png` / `tasks-bottom-after.png`）。
   - 服务商店：滑到底部等待 9 秒位置不变（`store-bottom-after.png`）。
3. **二号机（KBUSQGGE998HH6R4，Android 12，3.4.87 / 279）**：
   - 安装 `lastUpdateTime` 14:14:13，`dumpsys package` 确认 versionName=3.4.87；启动进概览正常，进服务商店滑到底部等待 9 秒停在「Gotify 消息推送 :5255」一带不回顶（`phone2-store-bottom-before.png` / `phone2-store-bottom-after.png`）。

## Gitee

- 新建 Release v3.4.87（id 1478034），上传 apk-manifest.json（附件 4232327）/ apk.part0（4232330）/ apk.part1（4232339）。
- 删除 v3.4.85（id 1477702）的 APK 附件（4231391 / 4231396 / 4231400），保持只留最近两版 APK：v3.4.86 与 v3.4.87。
- `dist/app-update.json` 现为 3.4.87 / 279（apkUrl 指向 v3.4.87 发布页）。
- 注意：Gitee API 偶发 500，删除附件时用 `Authorization: token` 头比 query token 更稳。