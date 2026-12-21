# 3.4.80 发版说明

- 版本：versionCode 272 / versionName 3.4.80
- APK：app-debug.apk，152,644,613 B，sha256 c2d22235d6a354883c6123befd070108a358ad4e1df3950bd3a02751ab4cfb3d（clean 构建，双机已装 + 分卷上传的同一份）
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.80/apk.part0（83886080 B，sha256 2f4a74fe0ecd30374ecb7dccfceb94c7eae9652c1ba2d02ad4b54e80b9aa8c45）、apk.part1（68758533 B，sha256 3c9a648195ca71cbb820bd78e9687f88a05ce7ef1465471e0eaaadc9a9ecf903）、apk-manifest.json

## 变更

1. **应用内一键更新（3.4.80-A）**：
   - 新增只读 `ApkProvider`（framework-only ContentProvider，authority `com.agentos.vmprobe.apkprovider`，只暴露 filesDir/update/ 下的文件）；`AndroidManifest.xml` 加 `REQUEST_INSTALL_PACKAGES` 权限与 provider 声明。
   - `checkAppUpdate()` 发现新版时按钮改为「立即更新」(positive) / 「复制下载页链接」(neutral) / 「稍后」(negative)，文案说明点「立即更新」App 会自己从 Gitee 下载新版（约 152 MB，建议连 WiFi），校验通过后打开系统安装器。
   - 新增 `startInAppUpdate()`：先检查「安装未知应用」权限（`canRequestPackageInstalls()`），没有就弹「先允许安装更新」引导弹层，点「去设置」跳到系统「安装未知应用 → Debian 环境」页面；已有权限则直接开下。
   - `updDownload()`：清空 `filesDir/update` → 读 manifest → 逐卷下载 `apk.part0 / apk.part1`（64KB 缓冲，进度弹层每 300ms 更新「正在下载 apk.partX… N%（a / b MB）」）→ 逐卷校验 sha256 → 合并成 `agentos-update-<tag>.apk` 并删除分卷 → 整包大小与 sha256 再与 manifest 比对 → `updLaunchInstaller()` 用 content:// URI + `FLAG_GRANT_READ_URI_PERMISSION` 拉起系统 `ACTION_VIEW` 安装器。
   - 下载中点「取消」抛 `UpdCancelled`：关弹层、清空临时目录、Toast「已取消更新下载」；失败弹 `updFailDialog()`「更新没下成」提供「重试 / 打开下载页 / 稍后」。

## 真机验证

- 一号机 2020ba9a（装 3.4.80 / 272）：
  - 临时把远端 `dist/app-update.json` 写成 3.4.81 / 273（commit `2ad164e`，apkUrl 指向 v3.4.80 发布）→「我的 → 检查更新」弹「发现新版本 3.4.81」，三按钮「复制下载页链接 / 稍后 / 立即更新」。
  - 点「立即更新」：`appops` 初始为 default → 弹「先允许安装更新」→「去设置」进入 vivo「安装未知应用」页 → 手动打开开关（`appops` 变 allow）→ 返回重试。
  - 下载进度弹层「正在下载更新 v3.4.81 / 正在下载 apk.part0… 7%（10.7 / 145.6 MB）」+ 进度条 + 取消，约 40 秒下完并自动校验合并，Toast「更新包已就绪，正在打开安装器…」→ 拉起系统安装器。
  - `run-as com.agentos.vmprobe ls -l files/update` + `sha256sum`：合包 `agentos-update-v3.4.80.apk` 152,644,613 B，sha256 `c2d22235…4cfb3d`，与 Release `apk-manifest.json` 完全一致。
  - 系统安装器显示「已安装相同版本『Debian 环境（3.4.80）』可直接打开应用，或重新安装当前版本」→ 点「重新安装」→ vivo 未备案风险页（勾选「已了解应用的风险检测结果」后出现「继续安装」）→ 点「继续安装」→ 跳 `com.bbk.account` 账号验证页，要求输入 vivo 账号密码才能安装（系统级门槛，已点取消退出）。也就是说：应用内下载、逐卷校验、合并、整包校验、交给系统安装器全链路成立，唯一的拦路是 vivo 对「同版本重装 / 未备案来源」的账号验证。
  - 取消下载分支：重新触发「立即更新」，下到 23%（34.3 / 145.6 MB）时点「取消」→ 弹层关闭、Toast「已取消更新下载」，`run-as ls -la files/update` 目录为空（临时分卷已清理）。
  - 验完把 `dist/app-update.json` 还原为 3.4.80 / 272（commit `04f3349`，随后 `b3a57dc` 如实修订说明文字），等 Gitee raw 刷新后复测「我的 → 检查更新」→「已是最新版：本机 v3.4.80（272），Gitee 上最新也是 v3.4.80（272）」。
- 双机用 `android-apk-install` 技能脚本无人值守装 3.4.80 clean 包成功（一号机 2020ba9a、二号机 KBUSQGGE998HH6R4 均 3.4.80 / 272）。
- 二号机 KBUSQGGE998HH6R4：3.4.79 → 3.4.80 升级后概览正常（v3.4.80），影视站 8091 返回 200；一号机 8091 / 门户 8090 均 200。

## Gitee

- 新建 Release v3.4.80（id 1476735），上传 apk-manifest.json / apk.part0 / apk.part1（附件 id 4228109 / 4228110 / 4228111）；Release 说明按实测结果如实修订。
- 删除 v3.4.78（id 1476587）的 APK 附件（4227529 / 4227530 / 4227531），保持只留最近两版 APK：v3.4.79 与 v3.4.80。
- `dist/app-update.json` 现为 3.4.80 / 272（apkUrl 指向 v3.4.80 发布页）。