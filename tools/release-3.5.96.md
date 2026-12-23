# Release 3.5.96 · 应用内更新支持断点续传与小分卷下载

- 日期：2026-12-23
- 版本：`versionName 3.5.96` / `versionCode 388`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.96`（ID `1500321`，tag `v3.5.96` 指向 `703b88a`）
- APK：191,130,217 B，sha256 `a1a99709bde8651971d161f5bcc1af20f454e2702e70642ffae3bb65f50d55ad`
- 在线验证机：V1986A `KBUSQGGE998HH6R4`（vivo V1986A Android 12，包名 `com.agentos.vmprobe`），升级安装 3.5.96 / 388，lastUpdateTime `2026-12-23 16:35:50`

## 变更

1. **断点续传与 16 MB 小分卷**：Gitee 附件下载不支持 HTTP Range（`releases/download` 302 跳到 `foruda.gitee.com` 后仍 HTTP 200 全量、无 `Accept-Ranges`/`Content-Range`），改用 16 MB 小分卷（3.5.96 起 `apk.part0` ~ `apk.part11` 共 12 卷）：已完成分卷保留并跳过，中断时最多重下当前 16 MB 小分卷；若下载源支持 Range 则直接对半截分卷续传。
2. **按版本隔离的续传目录与恢复逻辑**：下载目录改为 `files/update/<tag>/`，`startInAppUpdate()` / `updDownload()` 支持已有分卷统计 `updSavedBytes()`、已合并 APK `updReadyApk()` 检测，下载中 `updDownloading` 防并发，已有整包再次点击直接拉起系统安装器；合并通过 sha256 校验后删除分卷、保留最终 APK 供再次安装；启动清理只保留当前版本目录。
3. **下载期间防息屏与暂停保留进度**：`AndroidManifest.xml` 新增 `WAKE_LOCK` 权限，下载期间持有 30 分钟 `PARTIAL_WAKE_LOCK` 防息屏/黑屏把下载拖断；弹层按钮「取消」改为「暂停」，暂停/失败保留已下载分卷，失败弹层说明进度已保留并提供重试。
4. **续传弹层与提示**：发现新版本弹层检测到已完成分卷时正文顶部加粗显示「检测到上次已下载 xx MB，点「继续更新」会跳过已完成的分卷接着下。」，已合并整包提示点「立即安装」直接拉起安装器；主按钮自动变为「继续更新」/「立即安装」。
5. **安装器 URI 修复**：`ApkProvider` 支持解析 `files/update/<tag>/<apk>` 多级路径（逐段校验禁止 `..`/穿越并用 `getCanonicalPath` 限制在 `update` 目录内），`updLaunchInstaller()` 构造 `content://com.agentos.vmprobe.apkprovider/<tag>/<apk>` URI；修复首次真机安装时系统安装器报「解析软件包时出现问题」的问题。
6. **版本与构建**：`app/build.gradle.kts` 升至 `versionCode 388` / `versionName "3.5.96"`；`artifacts/_split.py` 改为 build-3596 / apk-parts-3.5.96 / 3.5.96 / 388 / `CH=16777216`；新增 `artifacts/_build3596.gradle`（构建目录 `build-3596`）。

## 真机验证

- 用临时降版本测试包 `3.5.95-test / 387`（其余代码与最终 3.5.96 相同）在 V1986A 上验证：点击「立即更新」下载到 `apk.part0` 完整 16,777,216 B、`apk.part1` 半截 1,309,990 B 时 `am force-stop com.agentos.vmprobe` 模拟黑屏/杀进程中断。
- 重新启动 App 约 14 秒后弹层显示「发现新版本 3.5.96」，正文顶部加粗「检测到上次已下载 17.2 MB，点「继续更新」会跳过已完成的分卷接着下。」，按钮变为「继续更新」（截图 `artifacts/3.5.96/resume-dialog.png`）。
- 点击「继续更新」后 1.5 秒截图 `artifacts/3.5.96/resuming.png`（正在下载 `apk.part1… 9% (16.5 / 182.3 MB)`）；`apk.part0` mtime 保持 `2026-12-23 16:33:19.228045484 +0800` 未变化，未重下已完成分卷。
- 约 67 秒后整包合并校验通过，12 个分卷全部清理仅保留 `files/update/v3.5.96/agentos-update-v3.5.96.apk`（191,130,217 B），系统安装器正常拉起（vivo 安全确认页勾选「已了解应用的风险检测结果」→「继续安装」→ 锁屏密码验证后安装成功）。
- 安装完成核对 `dumpsys package com.agentos.vmprobe`：`versionName=3.5.96`、`versionCode=388`、`lastUpdateTime=2026-12-23 16:35:50`；启动 App 概览页显示「Debian 环境 · arm64 用户态 · v3.5.96」（截图 `artifacts/3.5.96/home-3596.png`）。
- 五号机 `2020ba9a` 离线，本版未在五号机验证；其他在线手机晚上统一回归。

## 分卷与上传

- `apk-manifest.json`：4303472，2,031 B，sha256 `d041fcdc158f912fbf7ef09755654edeb870d202c3874bf1926eb974a3fcdf35`
- `apk.part0`：4303474，16,777,216 B，sha256 `9d1ea8aa37e27dcc06c7aed5d3798e140f3c85b79e00307960fbc2505f50e062`
- `apk.part1`：4303476，16,777,216 B，sha256 `bc26f20e95e5988c66ea0b428bffd508907e0e1ccebd62a6d9edee27a5a3389e`
- `apk.part2`：4303478，16,777,216 B，sha256 `698a3393596d6bfa2268f7aa9d35eb60358ae3e6dd2ba17ca3cfa4e47bd1e7bc`
- `apk.part3`：4303479，16,777,216 B，sha256 `b75fb9a8a13133df9b96d0d9519dbb36b3f21edfb63eb8c69b51b66000540aa7`
- `apk.part4`：4303484，16,777,216 B，sha256 `3a00bc3e6ed22e656efc58001f9ef05576a65be54c043002276b3c9828236907`
- `apk.part5`：4303486，16,777,216 B，sha256 `20d612d11f0eee27c7184a68f545b74a1e1d8823e589c850786ce0ae88e29b07`
- `apk.part6`：4303510，16,777,216 B，sha256 `8ba9316d6865563f263e3f9f4f7120eeea7972f5ca152efd95a28bdd0374cfdb`
- `apk.part7`：4303516，16,777,216 B，sha256 `e28356be19d0c058469886bab2ed3edcd586b41c5e54df0ed0da007677761910`
- `apk.part8`：4303519，16,777,216 B，sha256 `9d34c4e3c568d56df7fab042ff84fe8fe09dfa40a9b32cf92cff600b4ffa8732`
- `apk.part9`：4303521，16,777,216 B，sha256 `57eeb27afc8a60af4b7d40e6b75c3e541c230450a03d358964f732f2d277dfa9`
- `apk.part10`：4303523，16,777,216 B，sha256 `84c1b6748dba5a329acd7e279e9dba6d04fbb6b3023adff911547b8ee7a1dd38`
- `apk.part11`：4303524，6,580,841 B，sha256 `73c1bfff78c4a70f7ca5754125fb0d7c174551f5375ac99d0a97047d8703e52a`

匿名 HEAD 校验 13 个附件均 302→302→200 且 Content-Length 与本地分卷一致。仓库附件配额 1 GB，发版过程中已删除 `v3.5.96` 旧测试附件和 `v3.5.95` 的 5 个旧 APK 附件（4302209 / 4302236 / 4302244 / 4302261 / 4302265），当前仓库 APK 附件仅保留最新 `v3.5.96` 的 13 个分卷。临时 CORS 上传服务已停止并清理脚本。

## 截图

- `artifacts/3.5.96/resume-dialog.png`：重启后弹层顶部加粗显示「检测到上次已下载 17.2 MB…」，按钮为「继续更新」
- `artifacts/3.5.96/resuming.png`：点击「继续更新」后 1.5 秒正在下载 `apk.part1… 9% (16.5 / 182.3 MB)`
- `artifacts/3.5.96/home-3596.png`：升级完成启动 3.5.96 后的概览页（arm64 用户态 · v3.5.96）