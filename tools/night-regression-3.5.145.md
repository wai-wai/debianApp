# 夜间真机回归 3.5.145（主 App 436）+ 接收端 1.0.16（vc 17）

时间：2026-12-30 22:34 ~ 23:20；测试期间各设备媒体音量 0/静音。
在线设备：d803a8e7、V2055A（192.168.0.141:5555）、X500（ZSSWOR59U8TCSKNF，仅接收端，未动 vmprobe）；平板 A3FEUN4104H03842 22:50 左右掉线；2020ba9a（192.168.0.7/USB）离线。

## 结果总表

| 项目 | 设备 | 结果 | 证据 |
| --- | --- | --- | --- |
| 接收端 1.0.16 安装/hash | 平板、d803、V2055A、X500 | PASS：vc17/1.0.16，前三台 sha256 = B957DFB8…AB2AE3，X500 md5 一致 | `artifacts/3.5.145-real/install/recv-1016-install.log`、`artifacts/castreceiver-1.0.16/AgentOS-CastReceiver-1.0.16.apk` |
| 接收端自检/导出 | d803（已授权） | PASS：摘要 5 项全✓，自检 5 行，导出日志含权限/播放器/sink/errorHistory | `artifacts/3.5.145-real/recv-selfcheck/d803-*` |
| 接收端未授权引导/不误报 | 平板（未授权） | PASS：首页未授权卡+冻结提示；自检 8 行含后台弹出✗/通知✓/前台✓/IP/SSDP✓；跳系统上层显示页；返回未授权卡仍在 | `recv-selfcheck/tablet-*` |
| 平板授权后后台投屏自动显示 | 平板 | 未完成：Honor `appops` 改不动 SYSTEM_ALERT_WINDOW，无法自动授权实拍 | `recv-selfcheck/tablet-overlay-settings.png` |
| 接收端 E2E 86 项 | X500 / d803 / V2055A | PASS：86/0/0 三台均全绿 | `X500-e2e`、`d803-e2e`、`V2055A-e2e` |
| 字幕 16 项 | X500 / d803 / V2055A | PASS：16/16 matched 三台 | `X500-sub`、`d803-sub`、`V2055A-sub` |
| 队列/OSD/待处理 Seek | d803 / V2055A | PASS：11/11（SetNext、Next 切 B、OSD 截图、Seek 0:00:12→立即下发 0:00:14） | `d803-queue/`、`V2055A-queue/`、`queue_probe.py` |
| 轨道面板/跨源偏好 | V2055A / X500 | PASS（音轨/字幕面板、关闭字幕、A/B/C 源恢复） | `V2055A-panel/panel-evidence.json`、`X500-panel/panel-evidence.json` |
| 轨道面板按键 | d803 | FAIL/环境：panel2 焦点落在主 App 首页，未拉出面板；记为遗留 | `d803-panel2/panel-evidence.json` |
| 网络重试/断网恢复、错误历史非空导出 | — | 未执行，保留清单 | — |
| maccms 索引表 CHECK/REPAIR/安全重建 | 本地 fixture + harness | PASS：fixture 11/11；旧 Fix35144Harness 39/39 | `artifacts/3.5.145-integration/table-fixture/fixture.log`、`hostmatch-35144-rerun.log` |
| maccms ajax 500→200 真根因修复 | V2055A 真机 | PASS：`date()` TypeError 修复并 reload 后 ajax 200/34206 B（total 118763）、`/` 200、搜索 200、后台 200；app_debug 已复原 | `artifacts/3.5.145-real/V2055A-Ajax*/common*/config*` |
| 主 App 3.5.145/436 安装 | 首轮平板/d803/V2055A；最终 clean（含 ajax fix，SHA `933a1d81…4322f93`，192,179,785 B）重装 d803/V2055A | PASS：d803 与 V2055A 均 `base.apk` SHA-256 `933a1d81…4322f93`；平板掉线待重装最终包；已装 2020 离线 | `artifacts/3.5.145-main/clean-build2.log`、`install/main-install.log` |
| 平板安装队列 4 项/商店不闪 | 平板 | 部分：重试苹果CMS后进入安装中 3%，未等完最终结果；掉线未做多次采样 | `tablet-store.png` |
| LanPortal 续播 | d803→V2055A | PASS 6 项：immediate/landed/history/replay-immediate/replay-landed（resumedFromMs=15000） | `resume-recheck.log` |
| LanPortal 续播（平板/V2055A 源） | 平板/V2055A | 环境失败：平板 8086 超时、V2055A 8086 refused，4 项 source/page FAIL（d803 8087 正常） | `resume-recheck.log` |
| 3.5.139 切 Tab 保活、3.5.140 迷你条/重连、3.5.142 回本地续接 WebView UI | — | 未执行，保留清单 | — |
| 四机跨机互投矩阵 | — | 未执行（平板/2020 离线、V2055A LanPortal 未起），保留清单 | — |
| 2020 上线补测（1.0.16/主 App 最终包、maccms 自动 heal、3.5.141 后台下一集、3.5.139/140/142） | 2020ba9a | 设备离线，跳过不阻塞 | — |

## 关键结论
- 接收端 1.0.16 核心闭环通过：3 台在线（含 X500）86 项 + 字幕 16 项全 PASS；d803/V2055A 队列/OSD/待处理 Seek 11/11；自检/导出中文状态正确，未授权不误报。
- maccms P1 发现「表 crashed」之外的真实直接根因是 `application/common.php` 的 `date()` 字符串 TypeError；代码资产 `maccms-fix-ajax-date.php` + guard 自动执行 + 本地 fixture 已交付，V2055A 真机用等价补丁证实 ajax 200 且片库/搜索/后台均 200。
- 本阶段环境缺口：2020 离线、平板后半段掉线、V2055A/平板 LanPortal 8086 未起、d803 面板焦点异常；以上不阻塞发布但保留夜间清单。

