# v3.5.176（versionCode 467）— 投屏播放速度远程控制、旧接收端降级提示与 1.0.39 联调发版

## 包信息

- 包名 `com.agentos.vmprobe`，versionName `3.5.176` / versionCode `467`，minSdk 26 / targetSdk 28；主 App 保持 14 项权限（aapt 统计无新增危险权限）。
- 单 APK：`AgentOS-3.5.176-debug.apk`，**192,452,050 B**，SHA-256 `079c23c4ab04055037354259532a836b144e2b89052e399608ea7192797cc0aa`，MD5 `dfb2d721b0d7c22f47bb0765aaef4483`。
- Gitee Release 采用 12 分卷 + 清单：`apk-manifest.json`（SHA-256 `07d9d6f49def2dbb756de4d1b78fe7c6750a792c807164af105286dbb2ca9f8c`）+ `apk.part0..10` 各 16,777,216 B + `apk.part11` 7,902,674 B；拼接后 SHA-256 与 APK 一致。
- 接收端同步版本 `1.0.39 / 40`（播放速度 0.5x–2.0x）；主 App 负责远程读取/提交偏好与降级提示，不改 UPnP 协议/端口。

## 新增能力（主 App 3.5.176）

- **纯 JVM `CastReceiverPrefsPolicy` 扩展**：新增 `FIELD_SPEED`、`SPEEDS`（六档 `0.5x/0.75x/1.0x/1.25x/1.5x/2.0x`）、`OLD_SPEED_HINT`（「接收端 1.0.39+ 支持播放速度，请在电视端调整」）；新增 `speedSupported/speedNeedsUpgrade/playbackSpeed/normalizeSpeed/nextSpeed/nativeSpeedButton/nativeSpeedHint`。要求接收端能力列表与合法 `playbackSpeed` 字段同时存在才启用速度控制；旧端（1.0.38 及更早）仅提示升级并保持画面比例/字幕大小/字幕背景可用。
- **`LanCastBridge` 远程桥接**：读取 `/__agentos/player-prefs` 传递速度能力与当前档位；POST 提交 `playbackSpeed` 到旧端返回 404/不支持或网络失败时仅报速度专属升级/失败提示，不破坏已确认的画面/字幕状态；支持 `skipSpeedOnOld` 语义。
- **原生「画面与字幕」弹窗（`MainActivity`）**：有视频投屏时在卡片显示入口；弹窗新增「播放速度：1.25x」按钮与底部升级提示行；`castPrefsStateFromResult/updateCastPrefsUi/cycleCastPrefs/submitCastPrefs` 全链路接入：点击循环切换、即时中文反馈、成功按接收端返回值刷新、失败回滚并提示、轮询同步电视端本地修改（不覆盖正在提交的字段）；旧端 `enabled=false` 且点击不误报。
- **LanPortal 后端/前端**：`/api/cast/player-prefs` 返回 `speedSupported/speedNeedsUpgrade/playbackSpeed/playbackSpeedLabel`，POST 支持 `field=playbackSpeed` 与非法值 400；共享视频预览页 `/files/preview?path=...` 的接收端设置区新增「播放速度」下拉，旧端单独禁用速度并显示统一中文提示，其余画面/字幕控件不受影响；JS 轮询同步、提交失败回滚。
- **兼容性**：保持通知动作（暂停/下一项/定时加时取消/停止）、换设备/中断续播/历史续播/睡眠定时/屏蔽提示/收藏排序/诊断报告全部不变；无协议必改。

## 测试与 clean 构建

- **`CastReceiverPrefsHarness` 扩展至 319 PASS / 0 FAIL**（`artifacts/3.5.176-main/CastReceiverPrefsHarness.log`；`artifacts/3.5.176-main/CastReceiverPrefsHarness.java`）。
- **全部旧 harness 回归通过，合计 1467 PASS / 0 FAIL**：
  - `CastBlockedHintHarness` 81
  - `CastDeviceSwitchHarness` 63
  - `CastDiagnosticsHarness` 213（含 manifest permission count stays 14）
  - `CastFailureHintPolicyHarness` 168
  - `CastFavoriteHarness` 100
  - `CastHistorySwitchHarness` 107
  - `CastInterruptedSwitchHarness` 116
  - `CastReceiverPrefsHarness` 319
  - `CastSenderIdentityHarness` 25
  - `CastSleepTimerHarness` 275
- **clean 离线构建**：`gradlew.bat clean :app:assembleDebug --console=plain` 约 43 秒 BUILD SUCCESSFUL（`clean-build.log`、`compile.log`）；APK 14 权限、12 分卷与清单已生成（`artifacts/apk-parts-3.5.176/`）。

## 真机验证（KBUS 3.5.176/467 发送端；V2055A/PAD 接收端 1.0.39/40；X500 旧 1.0.38 降级；音量 0）

证据目录：`artifacts/3.5.176-main/device/`（`speed-e2e-*.log`、`local-tap-probe.log`、`persist-speed-probe.log`、`upgrade-verify.log` 与截图）。

- **远程控制（V2055A）**：原生「画面与字幕」弹窗显示「接收端 1.0.39 · 可远程调节画面、字幕与播放速度」；`1.0x→1.25x→1.5x→2.0x` 即时生效（接收端 OSD 截图 `03`–`05`），`2.0x` 位置推进实测 `1.91x`、`0.5x` 实测 `0.37x`、`1.0x` 实测 `0.84x`；循环 `2.0x→0.5x→0.75x→1.0x` 全部正常；队列 3 项、字幕 `auto/ready`、音量 0 保持。
- **切下一项/自动连播**：设置 `1.5x` 后自然播完 `clip.mp4` 自动连播 `clip2.mp4`、`clip3.mp4`，接收端 `playbackSpeed=1.5x`、`volume=0`、队列 3 项；原生弹窗轮询显示 `播放速度：1.5x`；`clip3` 无自动字幕文件故字幕状态 `none`（内容行为）。`clip2` 实测速度 `1.62x`（初瞬采样 0.82x 为切换瞬态，复测正常）。
- **force-stop 重启**：接收端 `1.5x` 持久化跨 force-stop；重启重投屏后 prefs 仍 `1.5x`、弹窗轮询 `1.5x`；补充探针 `persist-speed-probe.log` 显示重启后新投屏位置推进 `1.33x`（高于 1.0x，说明 1.5x 已应用）；随后循环恢复 `1.0x`。
- **接收端本地按钮 + 轮询同步**：V2055A 横屏 D-pad 上键显示底部控件，点击独立居中「播放速度」按钮 `2.0x→0.5x`，本地 OSD 截图与 prefs `播放速度：0.5x`，播放不中断、`volume=0`；KBUS 原生弹窗轮询同步为 `播放速度：0.5x`（`19`、`19a`、`20` 截图）。
- **PAD（HEY2-W09）**：接收端 1.0.39 远程全档位 `1.0→1.25→1.5→2.0→0.5→0.75→1.0`，prefs/OSD 同步，`2.0x` 实测 `1.63x`，`volume=0`（`21`–`27` 截图）。
- **旧接收端 1.0.38 降级（X500）**：投屏 `PLAYING` 时原生弹窗速度按钮 `enabled=false`，标题与提示行均显示「接收端 1.0.39+ 支持播放速度，请在电视端调整」，画面比例按钮仍 `enabled=true`；点击禁用按钮不改变 X500 prefs、不误报（`29`、`30` 截图）。LanPortal 视频预览页含播放速度下拉与升级提示；`/api/cast/player-prefs` 返回 `speedSupported=false, speedNeedsUpgrade=true, playbackSpeed=1.0x`。
- **声音**：所有测试 `volume=0`、`muted=false`；测试结束静音。
- **脚本备注**：`speed-e2e-remote.log` 末项调用不存在的 `/api/cast/next` 产生 1 个脚本级 FAIL，后续改由自然连播/队列实际验证；`speed-e2e-autonext.log` 1 个瞬态测速 FAIL 已复测 `1.62x`；`speed-e2e-restart.log` 1 个启动瞬间测速 FAIL 已由 `persist-speed-probe.log` `1.33x` 复核；产品功能断言有效 PASS 110+。

## 在线设备升级与最终核对

证据：`artifacts/3.5.176-main/device/upgrade-verify.log`。

| 设备 | 系统/ABI | 结果 |
| --- | --- | --- |
| KBUS（V1986A） | Android 12 / API31 / arm64-v8a | 主 App 3.5.176/467 SHA 匹配；接收端 1.0.39/40 SHA 匹配；媒体音量 0（PASS；E2E 发送端） |
| V2055A | Android 14 / API34 / arm64-v8a | 主 App 3.5.176/467 SHA 匹配；接收端 1.0.39/40 SHA 匹配；音量 0（PASS） |
| PAD HEY2-W09 | Android 14 / API34 / arm64-v8a | 主 App 3.5.176/467 SHA 匹配；接收端 1.0.39/40 SHA 匹配；音量 0（PASS） |
| 乐视 X500 | Android 6 / API23 / arm64-v8a | 先以接收端 1.0.38 完成旧端降级验证，再升级接收端 1.0.39/40（SHA 匹配、desc 200）；主 App 3.6.94/393 未触碰（PASS） |
| PE-TL10 | Android 6 / API23 / armeabi-v7a | 仍为接收端 1.0.37/38（加密锁屏无法安装；仅接收端，不装主 App，主 App 3.6.78/377 保持） |
| 2020ba9a / d803a8e7 | — | ADB 离线，未升级；待上线补核对 |

## 已知限制

- PE-TL10 锁屏密码未知，仍停留接收端 1.0.37（无播放速度控制）；2020ba9a/d803a8e7 ADB 离线未升级。
- 接收端 1.0.38 及更早无播放速度能力，主 App 弹窗/LanPortal 仅给出统一升级提示并禁用速度控件，不影响画面与字幕控制。
- 位置上报按秒粒度，短窗口速率采样存在抖动；以 OSD/按钮/较长采样为准。
- 旧端切下一项时若新条目无自动字幕文件，字幕状态 `none` 为内容行为，非本次改动回归。
