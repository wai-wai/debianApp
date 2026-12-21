# 3.4.78 发版说明

- 版本：versionCode 270 / versionName 3.4.78
- APK：app-debug.apk，152,628,101 B，sha256 5ead1fd7cfea3e53b47173c6cb172d68cd12d65e403311de3ef9011560c1b15c
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.78/apk.part0（sha256 f4e5cc2973a39d600ddf2791c6b21b673a6aa71d5e1f1725eb9c6443086e757a）、apk.part1（sha256 cf925806d09a0f6e47f9be73fc62abe3a3c293118b72e3bf7f117bb1f12b894f）、apk-manifest.json

## 变更

1. 「我的 → 关于」新增「检查更新」卡片（`checkAppUpdate()`）：后台拉 `https://gitee.com/smalleryuan/debian-app/raw/master/dist/app-update.json`（读 versionName/versionCode/apkUrl/notes），与 PackageManager 读到的本机 versionCode 比对。远端更大 → 弹层「发现新版本 X」，正文「你现在是 vX（code），最新是 vX（code）。」+ 更新说明 +「打开下载页」（ACTION_VIEW apkUrl，打不开则复制地址）/「稍后」；不大于 → 弹层「已是最新版」+「知道了」；失败 → 弹层「检查更新失败」+ 原因。
2. 代理节点选择列表里当前节点标 ✓ 并加「（当前）」，点当前节点直接关闭不重复切换。

## 真机验证

- 一号机 2020ba9a：安装 3.4.78 / 270；「我的 → 检查更新」弹层「已是最新版：本机 v3.4.78（270），Gitee 上最新也是 v3.4.78（270）」。
- 临时把远端 dist/app-update.json 写成 3.4.79 / 271 推到 master 验证新版分支：点检查更新弹「发现新版本 3.4.79」，正文含版本对比、更新说明和「打开下载页 / 稍后」（临时提交 c0b7751）；验完 commit 872f813 还原为 3.4.78 / 270，等 Gitee raw 刷新后复测回「已是最新版」。
- 代理详情点当前节点行 → 列表显示「✓ MOCK-TWO-B（当前）」，另两节点原样。
- 双机用 android-apk-install 技能脚本无人值守装 clean 包成功。
- 二号机 KBUSQGGE998HH6R4：3.4.77 → 3.4.78 升级后概览正常（v3.4.78），影视站 8091 返回 200；一号机 8091 / 门户 8090 均 200。

## Gitee

- 新建 Release v3.4.78（id 1476587），上传 apk-manifest.json / apk.part0 / apk.part1。
- 删除 v3.4.76（id 1475736）的 APK 附件（保持只留最近两版 APK：v3.4.77 与 v3.4.78）。