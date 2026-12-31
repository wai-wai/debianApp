# 夜间真机回归 3.5.146（主 App 437）+ 接收端 1.0.17（vc 18）

时间：2026-12-31 08:44 起；当前 **adb devices 全部离线**，按约定只做纯软件推进与主机验证，以下真机项留待设备上线逐项销账。测试期间若设备上线，继续按媒体音量 0/静音执行。

## 本轮主机验证结果

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| maccms 守卫 14 项体检 + PHP ajax 修复项 | PASS（源码编译通过；`MaccmsSiteGuard` 14 项含「PHP ajax 日期修复」「索引表健康」） | `artifacts/3.5.146-integration/hostmatch/hostmatch.log` |
| 站点守卫面板（一键修复/重建搜索索引/导出体检日志/耗时） | PASS（编译 + harness 断言 UI 标题/按钮/耗时文案） | `hostmatch.log`；`MainActivity.java` |
| LanPortal maccms API + 首页卡片 + hero 状态 | PASS（harness 断言 3 条路由、卡片按钮、运行状态端口） | `hostmatch.log`；`LanPortal.java` |
| 搜索索引重建同步入口 + 幂等 heal | PASS（`rebuildSearchIndex` 防重入/中文消息/日志；fixture 二次 heal OK） | `artifacts/3.5.146-integration/table-fixture/fixture.log` |
| fixture：crashed 表→REPAIR→ajax 200 | PASS **17/17**（新增 crashed+ajax 修复后假 curl `/index.php/ajax/data?mid=1&limit=2` 返回 `code:1,total:118763`；二次 heal 幂等） | `table-fixture/fixture.log`、`state/calls.log` |
| LanPortal 默认关闭/持久化/开机恢复/回收恢复/低电不拉起 | PASS（`LanPortalPolicy` 纯 JVM 10 项 + `BootReceiver`/`MainActivity`/`LanPortalKeepAliveService`/Manifest 接线断言，共 29/29） | `artifacts/3.5.146-integration/hostmatch/Fix35146Harness.java`、`hostmatch.log` |
| 旧 harness 回归 | PASS 39/39（`Fix35144Harness` 在 3.5.146 classes 上重跑） | `artifacts/3.5.146-integration/hostmatch/hostmatch-35144-rerun.log` |
| 主 App clean 离线构建 | PASS 437/3.5.146；192,179,821 B；SHA-256 `0a1aa312…8831ee`；aapt 437/3.5.146；ajax 资产在包内；12 分卷重组一致 | `artifacts/3.5.146-main/clean-build.log`、`split.log` |
| 接收端 1.0.17 单测/构建 | PASS：`:domain:test --offline` **90 tests / 0 failures / 0 errors**（`SubtitleTextCodecTest` 18 例，新增 Big5/UTF-16 7 例）；`:app:assembleDebug --offline` BUILD SUCCESSFUL，aapt 复核 `com.agentos.castreceiver` 18 / 1.0.17，APK 7,175,339 B / SHA-256 `6e946dc7…a33d95`，无新增危险权限 | `artifacts/castreceiver-1.0.17/domain-test.log`、`app-assemble-debug.log`、`SHA256SUMS.txt` |
| 主 Release 13 附件逐卷校验 / 清 3.5.145 旧附件 | PASS：主 Release v3.5.146 13 附件（manifest `4473418` + parts `4473442/4473447/4473448/4473450/4473456/4473458/4473460/4473461/4473463/4473467/4473468/4473470`）匿名逐卷下载 SHA-256 全一致 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192179821`；旧 v3.5.145 13 附件已删 `left 0`；接收端 Release castreceiver-v1.0.17 附件 `4473396`/`4473397` 匿名下载 APK SHA-256 一致 | `release-verify.log`、`cleanup-35145.log` |

## 保留真机清单（设备上线后补测）

### 1) maccms / 2020ba9a（离线）
- [ ] 安装主 App 3.5.146/437 + 接收端 1.0.17/vc18，核对 `base.apk` SHA-256/MD5。
- [ ] 服务详情「maccms 网站守卫 · 14 项体检」：确认 14 行（含 PHP ajax 日期修复、索引表健康）、中文状态、最近操作耗时。
- [ ] 点「一键修复」两次验证幂等、结果与耗时；点「重建搜索索引」验证后台 init+step 与日志；点「导出体检日志」验证下载 txt。
- [ ] 2020 真机 maccms 自动 heal 链路（`SITE-GUARD-AJAX-DATE-FIXED` / `SITE-GUARD-TABLE-REPAIR` / `REBUILD`）及 `/index.php/ajax/data?mid=1&limit=2` 200、`/`/搜索/后台 200；体检报告「索引表健康」「PHP ajax 日期修复」截图。
- [ ] 保留：3.5.141 后台自动下一集、3.5.139 切 Tab 保活、3.5.140 迷你条/断线重连、3.5.142 回本地续接。

### 2) LanPortal 8086 / 8446 恢复闭环
- [ ] 首次全新安装/清数据后默认关闭（不强制开启），概览/弹层显示 `未开启（默认关闭 · 点这里开启）`。
- [ ] 手动开启成功 → 显示 `运行中 · HTTP :8086 · HTTPS :8446 · 端口监听正常`；LanPortal 首页 hero 显示 `运行状态：运行中 · HTTP 端口 8086 · HTTPS 端口 8446`；电脑访问 8086/8446 正常。
- [ ] 关闭开关 → 监听停止、守护通知消失、重开 App 保持关闭。
- [ ] 开启后 `adb shell am force-stop com.agentos.vmprobe` / 划掉任务/系统回收 → 守护恢复 8086；重启设备 → 开机恢复 8086；重开 App → 8086 自动恢复且切回主 Host。
- [ ] 低电保护触发后不拉起 LanPortal；充电恢复后自动拉起（含滞回）。
- [ ] 平板/V2055A 拉起 8086 后重跑 `resume_recheck_3dev.py` 10 项全 PASS（解决 3.5.145 的 4 项失败）。
- [ ] 平板队列 4 模板最终逐个完成/失败明确状态、任务不丢、商店不闪；平板授权后后台投屏实拍。

### 3) 接收端 1.0.17 真机
- [ ] 四台安装 1.0.17 核对哈希；`adb devices` 上线后逐台执行。
- [ ] 开机自启开关：默认开启、关闭后重启不自动起前台服务、开启后重启自动起接收服务；中文说明与权限不新增危险权限。
- [ ] 自检卡/诊断页：「复制诊断」写入剪贴板、「分享/导出诊断」调起分享；导出 header 含权限/电池/通知/错误历史/近期网络重试记录。
- [ ] 断网重试与待处理 Seek UI：显示 `重试 x/3`、`待处理 Seek` 中文提示与手动重试按钮；断网→恢复后重试计数重置。
- [ ] 重跑 E2E 86 项、字幕 16 项（含 Big5/UTF-16 样本单测在主机已过）与队列/OSD/待处理 Seek 11 项，确认协议兼容。

### 4) 其它遗留
- [ ] d803 面板焦点/按键复测（确保接收端在前台）、网络重试、Big5 清晰帧、错误历史非空诊断。
- [ ] 主 App 3.5.139/140/142 真实 WebView UI 项；四机跨机互投矩阵（视频/音频/图片/字幕/连播/续播/离开页面保活/新投屏替换/停止）。
- [ ] 2020/平板/ d803/V2055A 上线后补装最终包并核对哈希；X500 只碰接收端（勿动 vmprobe）。
