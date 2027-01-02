# AgentOS 投屏 1.0.39（versionCode 40）— 投屏播放速度 0.5x–2.0x 本地/远程控制

## 包信息

- 包名 `com.agentos.castreceiver`，versionName `1.0.39` / versionCode `40`，minSdk 21 / targetSdk 28 / compileSdk 34；纯 Kotlin，无 `.so`、无原生库，单 APK 覆盖全部 ABI；Media3 1.3.1。
- `AgentOS-CastReceiver-1.0.39.apk`：**7,252,938 B**，SHA-256 `edc0365017365d658d80a4f968c4f91de7d7e75e266420156b05299bf06af696`，MD5 `68f02e873941133457eff9c36ffc6a7f`。
- `SHA256SUMS`：99 B（LF），SHA-256 `d7679d8b24df260bad5ab2dc39db75edcd467dbe40a3fab38a4ce5b219e5ad9a`，内容 `<APK SHA-256>  AgentOS-CastReceiver-1.0.39.apk`。
- 权限：与 1.0.38 完全一致（aapt 12 项：11 个 `android.permission` + 1 个包级动态接收权限；无危险权限、无新增权限、无 `.so`）；APK 内 `.so` 数 0。
- 协议/端口/UPnP 控制点不变；`/__agentos/player-prefs` 兼容扩展 `playbackSpeed` 字段；主 App 升级到 3.5.176/467。

## 新增能力（播放速度策略与本地控制）

- **纯 JVM `PlaybackSpeedPolicy`（domain）**：合法档位 `0.5x / 0.75x / 1.0x / 1.25x / 1.5x / 2.0x`（默认/回退 `1.0x`）；严格解析、非法值回退默认；中文 OSD「播放速度：1.25x」、本地按钮标签「播放速度 1.25x」；循环切换顺序 `0.5 → 0.75 → 1.0 → 1.25 → 1.5 → 2.0 → 0.5`；提供直播约束与旧端兼容辅助。
- **`PlayerPrefsPolicy` 扩展**：新增 `playbackSpeed` 能力项与字段；JSON/表单解析（含数字 JSON）、非法值 400、别名与响应字段；未知字段/旧端缺少该字段安全忽略。
- **`CastSession` 播放器控制**：持久化偏好 `preferredPlaybackSpeed`；本地或远程设置立即 `port.setPlaybackSpeed(...)`，不重建播放器、不中断队列/字幕/音量/画面比例/历史；切下一项/自动连播/新会话沿用已持久化偏好；直播强制 `1.0x`（不改变存储偏好）；重启/force-stop 从 `Settings` 的 `playback_speed` 恢复。
- **`Settings` / `ReceiverService`**：`playback_speed` 持久化；启动恢复偏好；`POST /__agentos/player-prefs` 持久化并立即 apply；本地 sink 同样持久化；非法值保持 400 且不改变当前速度。
- **`PlayerActivity` 本地入口**：播放页增加视频独立居中的「播放速度」按钮（复用底部胶囊按钮布局，不挤压现有控件），音频面板同步速度按钮；点击循环切换并显示中文 OSD；D-pad 下键同步；远程 prefs 同步更新按钮标签与 OSD。
- **`/__agentos/player-prefs`**：响应新增 `playbackSpeed`、`playbackSpeedLabel`、`playbackSpeedOsd`、`playbackSpeeds`、`defaultPlaybackSpeed`，并在 `capabilities` 增加 `playbackSpeed`。

## 测试与构建

- **新增 `PlaybackSpeedPolicyTest` 7 项**：合法档位、解析/非法回退 1.0x、OSD/按钮标签、循环边界的下一档与默认回退、直播约束、旧端兼容。
- **`PlayerPrefsPolicyTest` 新增 4 项**：`playbackSpeed` 字段读取/能力项/表单与 JSON 解析/非法值 400 与旧字段兼容；旧 430 项零回归。
- **`:domain:test` 全绿**：**441 tests / 38 XML / 0 failures / 0 errors / 0 skipped**（`domain-test-1.log`、`domain-test-2.log`）。
- **clean 离线构建**：`gradlew.bat clean :domain:test :app:assembleDebug --offline --console=plain` → BUILD SUCCESSFUL（`receiver-build.log`、`compile.log`）。

## 真机验证（KBUS 主 App 3.5.176/467 → V2055A / PAD 接收端 1.0.39/40，音量 0）

自动化脚本 `../3.5.176-main/speed_e2e.py` 与探针日志/截图（`../3.5.176-main/device/`），有效功能断言 **110 PASS**；3 项为测试脚本自身问题（非产品失败，已逐一复核并在下方说明）：

- **远程改速即时生效（KBUS 原生「画面与字幕」弹窗）**：初始 `1.0x` → `1.25x` → `1.5x` → `2.0x`；每次点击后原生按钮文本即时更新、接收端 `playbackSpeed` 同步、接收端截图 OSD 显示「远程设置已生效 / 播放速度：1.25x、1.5x、2.0x」（`03_v2055a_osd_1.25x.png`、`04_v2055a_osd_1.5x.png`、`05_v2055a_osd_2.0x.png`）；`2.0x` 位置推进实测 `1.91x`（seek 0 后 2.4s 采样），`0.5x` 实测 `0.37x`，`1.0x` 实测 `0.84x`（位置上报按秒粒度，属测量误差范围）。
- **六档循环与回 1.0x**：`2.0x → 0.5x → 0.75x → 1.0x → 1.25x → 1.5x` 全部通过按钮/接收端 prefs 校验；队列 3 项、`subtitleMode=auto`（`clip2` 状态 `auto/ready`）、`volume=0`、`muted=false` 在变倍速后保持（`BEFORE_NEXT` 校验）。
- **切下一项/自动连播保持速度**：设置 `1.5x` 后，自然播完 `clip.mp4` 自动进入 `clip2.mp4`（`12_v2055a_next_item_1.5x_playing.png`、`12b_...`），状态 `PLAYING`、`playbackSpeed=1.5x`、`volume=0`、队列 3 项，`clip2` 字幕 `auto/ready`；打开原生弹窗轮询显示 `播放速度：1.5x`；后续自然连播至 `clip3.mp4` 时速度仍为 `1.5x`、位置实测推进 `1.62x`（`12c_v2055a_autonext_clip3.png`）；`clip3.mp4` 无自动字幕文件故字幕状态为 `none`（内容/旧行为，非本次速度改动）。
- **force-stop 重启保留与重投屏**：设置 `1.5x` 后 `am force-stop` 接收端再启动，`/__agentos/player-prefs` 仍 `playbackSpeed=1.5x`（`13_v2055a_home_after_restart.png`）；重新投屏 `clip.mp4` 后 `PLAYING`、prefs 仍 `1.5x`，原生弹窗轮询显示 `播放速度：1.5x`（`14_kbus_dialog_after_restart_1.5x.png`）；随后连续循环 `2.0x → 0.5x → 0.75x → 1.0x` 并回到 `1.0x`（`15`–`18` 截图）。补充探针 `persist-speed-probe.log` 在 force-stop 重启后新投屏、等待 6s 后 5s 采样位置推进 `1.33x`（位置秒级上报下显著高于 1.0x，证明 1.5x 已应用）；脚本首次在挂载后 2.5s 即采样得到 `0.78x` 属启动/定位延迟，非实际速度。
- **接收端本地按钮 + 远程轮询同步**：V2055A `PlayerActivity` 横屏 D-pad 上键显示底部胶囊控件 → 点击独立居中的「播放速度」按钮：`2.0x → 0.5x`，接收端 prefs `playbackSpeed=0.5x`、`playbackSpeedOsd=播放速度：0.5x`、本地截图 OSD 与顶部倍速徽标均为 `0.5x`（`19_v2055a_local_speed_osd.png`、`19a_v2055a_local_controls_visible.png`）；播放保持 `PLAYING`、`volume=0`；随后 KBUS 原生弹窗轮询同步显示 `播放速度：0.5x`（`20_kbus_dialog_polled_local_speed.png`）。
- **PAD（HONOR HEY2-W09）1.0.39 远程全档位**：`1.0x → 1.25x → 1.5x → 2.0x`，接收端 prefs 与 OSD 同步（`21_pad_osd_1.25x.png`、`22_pad_osd_1.5x.png`、`23_pad_osd_2.0x.png`）；`2.0x` 位置推进实测 `1.63x`（`24_pad_2.0x_playing.png`）；`0.5x → 0.75x → 1.0x` 恢复（`25`–`27` 截图）；全过程 `volume=0`，队列/字幕/播放状态正常。
- **旧接收端 1.0.38 降级（乐视 X500，仅接收端）**：KBUS 向 X500（1.0.38，无 `playbackSpeed` 能力）投屏 `PLAYING`；原生弹窗显示「接收端 1.0.38 · 可远程调节画面与字幕；接收端 1.0.39+ 支持播放速度，请在电视端调整」，速度按钮 `播放速度：1.0x` 为 `enabled=false`，下方升级提示「接收端 1.0.39+ 支持播放速度，请在电视端调整」；「画面比例：适应」仍 `enabled=true`；点击禁用速度按钮后 X500 prefs 无 `playbackSpeed` 且未变化（`29_kbus_old_receiver_speed_disabled.png`、`30_kbus_old_receiver_disabled_tap.png`）。LanPortal `/files/preview?path=casttest%2Fclip.mp4` 页面包含播放速度下拉与旧端提示文本；`/api/cast/player-prefs` 返回 `speedSupported=false, speedNeedsUpgrade=true, playbackSpeed=1.0x`。
- **旧端说明**：脚本表中原 `next` 使用了不存在的 `/api/cast/next`（已由真实自然连播/队列切换验证替代）；`autonext` 初次在自动切换后瞬间采样得到 `0.82x`，复测同一播放状态推进 `1.62x`；`restart` 首次采样 `0.78x` 已由 `persist-speed-probe.log` 复测为 `1.33x`。上述 3 个非产品级 FAIL 均未再复现。
- **声音**：所有投屏测试 `volume=0`、`muted=false`；测试结束静音。

## 在线设备升级与最终核对（5 台物理在线；2020/d803 离线）

证据：`../3.5.176-main/device/upgrade-verify.log`。

| 设备 | 系统/ABI | 结果 |
| --- | --- | --- |
| KBUS（V1986A） | Android 12 / API31 / arm64-v8a | 主 App 3.5.176/467 SHA-256 `079c23c4…7cc0aa` 匹配；接收端 1.0.39/40 SHA-256 `edc03650…6af696` 匹配；音量 0（PASS；发送端 E2E 主机） |
| V2055A | Android 14 / API34 / arm64-v8a | 主 App 3.5.176/467 SHA 匹配；接收端 1.0.39/40 SHA 匹配；音量 0（PASS；远程/本地/重启 E2E） |
| PAD HEY2-W09 | Android 14 / API34 / arm64-v8a | 主 App 3.5.176/467 SHA 匹配；接收端 1.0.39/40 SHA 匹配；音量 0（PASS；远程全档位 E2E；250601 安装） |
| 乐视 X500 | Android 6 / API23 / arm64-v8a | 先以 1.0.38 完成旧端降级验证，再升级接收端 1.0.39/40（SHA 匹配、desc 200）；主 App 保留 3.6.94/393 未触碰（PASS） |
| PE-TL10 | Android 6 / API23 / armeabi-v7a | **仍为旧接收端 1.0.37/38**（SHA `5dff065a…3abc5e`）：设备停留加密锁屏（Keyguard），无法解锁；不装主 App（保留 3.6.78/377） |
| 2020ba9a / d803a8e7 | — | ADB 离线，未升级；d803 在 LanPortal 设备列表中仍可探测（旧接收端服务在线），待上线补核对 |

## 已知限制

- PE-TL10 锁屏密码未知，未能升级 1.0.39（旧 1.0.37 可用但不支持播放速度）；2020ba9a/d803a8e7 ADB 离线待补。
- 播放速度偏好持久化但直播流始终强制 `1.0x`（避免时移/缓冲异常），退出直播后恢复已存储偏好。
- 状态位置上报按秒粒度，短窗口测速存在 ±0.3x 抖动；以更长采样/界面 OSD 与按钮状态为准。
- 旧接收端 1.0.38 不支持播放速度，仅显示升级提示并禁用速度控件，不影响其画面比例/字幕大小/字幕背景控制。
