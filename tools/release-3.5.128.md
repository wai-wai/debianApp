# 3.5.128 发版说明 — LanPortal 图片轮播持久化 / 跨目录队列

- 日期：2026-12-29
- 版本：`versionCode 419 / versionName 3.5.128`
- 平台：Android 8+ / arm64（主线）
- 真机状态：**本轮真机测试留晚上，未触碰在线 X500**；软件闭环基于 AVD 3.5.128 + 接收端 1.0.5 + 无头 Edge CDP 完成（`ui_e2e_128.mjs` 24/24 PASS）。接收端 1.0.5 已单独发版并 56/56 AVD 验过，真机/TV 盒子项同样列夜间清单。

## 本版重点
- **图片轮播间隔 / 顺序 / 暂停状态持久化**：预览页投屏卡片新增「顺序轮播 / 倒序轮播 / 随机轮播」下拉，轮播间隔（3/5/8/10/15 秒）与顺序写入 `localStorage`（`agentos.cast.slide.cfg`）；暂停/继续状态写入 `agentos.cast.slide.paused`，刷新或下次打开仍恢复。恢复暂停状态启动时不会自动切图，点「继续轮播」后按配置间隔/顺序继续。
- **跨目录图片轮播队列**：文件夹页新增「加入轮播清单」「开始轮播清单」「清空跨目录队列」，按当前目录勾选的图片加入本地持久的 `agentos.cast.slideQueue`（去重、仅图片扩展名、最多 60 张）；切换目录可继续追加，点「开始轮播清单」跳转预览页并通过 `slide` 查询参数载入完整跨目录队列（不再要求所有图片必须在当前目录选项中）；单目录多选 / 轮播与既有逻辑保持兼容。
- **音频播放列表 / 跨目录队列投屏与自动下一首**：文件夹页新增「加入音频队列」写入 `agentos.cast.audioQueue`（去重、仅 mp3/m4a/wav/ogg/flac/aac、最多 100 首）；音频预览页投屏卡片显示队列数量与「投屏音频队列」「清空队列」，点击后从当前音频所在队列位置开始，用既有 `/api/cast/start` 投屏；自然播完（`lastEnd.reason=completed`）且开启「播完自动播放下一首」时复用 `/api/cast/status` 轮询，直接调用 `/api/cast/start` 连播下一首跨目录音频（支持顺序/列表循环/单曲循环/随机，与页面播放模式一致），不刷新页面；队列播完/单曲循环/手动停止/关闭自动下一首均给出中文提示并收尾。未启用音频队列时保留 3.5.127 原有同目录连播、页面级 `castAuto` 兜底与手动设备逻辑。
- **兼容与修复**：`/api/cast/*` 接口签名与参数（path / udn / startMs / playlistIndex）不变，兼容 3.5.127 手动设备、别名、播放页自动连播兜底；`screenState` 对音频队列跨目录结束路径放行，避免第二首及以后播完后状态残留。所有失败/空队列/无设备/无法连接提示均为中文。
- **接收端 1.0.5（辅助仓 `smalleryuan/debian-app-cast-receiver`，2026-12-29 已发版）**：大图采样/二次降采样/OOM 重试、GIF 帧数与体积上限及低版本（API<28）GIF 降级提示、UPnP 方言宽容（小写动作/未知动作容错）、GENA/SSDP 诊断、诊断日志导出文件、主界面网络/SSDP 卡片；AVD `receiver105_e2e.py` 56/56 PASS；clean APK `AgentOS-CastReceiver-1.0.5.apk` 5,566,763 B SHA-256 `5e51ff611daccbbed5893153de154dd335c225334311902bc803096352377cfe`；Release https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.5 。
- **低版本兼容（Android 4.4）延后**：按用户决定，先完善高版本（API 21+）软件闭环；Android 4.4 兼容版暂不开发、不分心做兼容变体，仅在 `tools/roadmap-remaining.md` 记录待启动，等用户后续发话再启动。

## 实现位置
- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
  - 目录页：`queueSlideAdd / queueSlideStart / queueAudioAdd / queueClear` 按钮；`addQueue(kind)`、`startSlideQueue()`、`clearQueues()`、`updateQueueUI()` 与持久队列 `K_SLIDE_Q / K_AUDIO_Q`。
  - 图片预览与 `castUiHtml`：`#castSlideOrder` 顺序/倒序/随机；`K_SLIDE / K_SLIDE_PAUSE` 读写与 `saveSlideCfg()` / `saveSlidePaused()` / `applySlideOrder()`；`slide` 查询参数直接作为跨目录 `slidePaths`（`slideHadQuery`）；启动恢复暂停状态、暂停按钮持久化。
  - 音频预览与 `castUiHtml(audio=true)`：`#castQueueRow / #castQueueInfo / #castQueuePlay / #castQueueClear`；`readAQ / writeAQ / updateAQ / aqNext / startAqAt`；`handleCastEnd` 的音频队列分支直接 `/api/cast/start` 下一首，`screenState` 放行跨目录 `lastEnd.path`。
- `app/build.gradle.kts`：`versionCode 419 / versionName 3.5.128`；构建配置 `artifacts/_build35128.gradle` 指向 `build-35128`。
- 测试媒体：`artifacts/3.5.128-test/share/q128/`（a/a1.jpg、a/a2.jpg、a/a1.wav、b/b1.jpg、b/b1.wav，3 秒 WAV 用于自然播完自动下一首）；已复制到 AVD 主 App share 目录 `q128/`。

## 验证（AVD emulator-5554 + 接收端 1.0.5 + 无头 Edge CDP，Android 15，3.5.128 vc419）
- 环境：AVD `com.agentos.vmprobe` 419/3.5.128；接收端 `AgentOS 投屏` 1.0.5（模拟电视，10.0.2.15:49152）+ 手动 Mock DMR `PC-Mock-DMR-Manual`（客厅电视，192.168.0.63:49155）同时在线。
- **`artifacts/3.5.128-test/ui_e2e_128.mjs`：24/24 PASS**（报告 `artifacts/3.5.128-test/ui-e2e.json`，日志 `ui-e2e.log`）：
  1. 目录页跨目录队列：a 目录加入图片/音频，分别忽略非图片/非音频；b 目录继续加入，`slideQueue=[q128/a/a1.jpg,q128/b/b1.jpg]`、`audioQueue=[q128/a/a1.wav,q128/b/b1.wav]`，计数 UI 更新。
  2. 图片轮播：`开始轮播清单` 跳转预览页并带跨目录 `slide` 参数；顺序/间隔（3/5/8/10/15）/顺序模式（seq/rev/rand）控件齐全；改倒序 + 3 秒后刷新仍保持，提示恢复跨目录 2 张；暂停状态写入后启动显示「第 2/2 张 · 每 3 秒 · 倒序 · 已暂停」，4 秒后仍停在该图；恢复后 3 秒自动切到跨目录下一张 `q128/b/b1.jpg`（`/api/cast/status` 路径核对）；设备下拉同时含接收端与手动 Mock DMR。
  3. 音频队列：音频预览 `data-audio=1`、队列面板显示「共 2 首」；点击「投屏音频队列」从 `q128/a/a1.wav` 起播（`/api/cast/status` 为 owned/PLAYING），3 秒自然播完后自动下一首切到 `q128/b/b1.wav`，再播完后提示「音频队列播放结束」并收起控制面板；无残留/无卡死。
  4. 兼容回归：图片预览保留轮播控件且无音频行；视频预览 `reg35125/ep1.mp4` 仍保留原播放列表且 `data-audio=0`，无音频队列行。
- 截图证据：`artifacts/3.5.128-test/128-01-directory-crossdir-queues.png` ~ `128-08-audio-cast-panel.png`（其中 `128-07-image-cast-panel.png`/`128-08-audio-cast-panel.png` 为滚动到投屏面板的清晰截图）。
- 真机测试留晚上统一执行（见 `tools/night-regression-3.5.128.md`），未触碰在线 X500。

## 构建
- clean 离线构建：`artifacts/3.5.128-test/clean-build.log`（`BUILD SUCCESSFUL in 30s`）；APK `build-35128/app/outputs/apk/debug/app-debug.apk`，`192,077,957 B`，SHA-256 `a0f9a7534b404107c76a112f008932ab256151e485ec018e6d5ca87a795fb6c5`；aapt 校验 `versionCode='419' versionName='3.5.128' minSdk=26 targetSdk=28`；已 `adb install -r` 到 AVD 并核对 419/3.5.128。
- 分卷：`artifacts/apk-parts-3.5.128/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷 16MB + 尾部 `7,528,581 B`），本地重组校验 `recombine 192077957 True`。

| 分卷 | 大小(B) | SHA-256 |
| --- | ---: | --- |
| apk.part0 | 16,777,216 | `8a3e89d91a8b047243285c051371f077948c4246feea8f478cc63705faf6661f` |
| apk.part1 | 16,777,216 | `4d6005a1e492e761bb8170ac438a7954eb2228c3dbe5f0c089da0e33a02b5647` |
| apk.part2 | 16,777,216 | `eebec8bae2da2c61590ae1d5ba1d30029a125e41b812674fc294af3b2ba860b0` |
| apk.part3 | 16,777,216 | `459ee5826569aaa290561098788490a98d4006fdf3d021611008cd014a61b80a` |
| apk.part4 | 16,777,216 | `4a9dba77110d3aa7fa4e1aade272ede328d233faeb5b12dc4424c9bc6b2869ae` |
| apk.part5 | 16,777,216 | `0a6e4fa52da4092ba8224ce86830f116217f22ccd81ec5a691c7cabd2d4923c1` |
| apk.part6 | 16,777,216 | `9d57daf0c173d5531572783327920f23bf5d1bac258bf6f69b42286d987b972c` |
| apk.part7 | 16,777,216 | `5eebd737895c7cdb834a7236fbfa4b4564b7d420607d32de8e2152a1f30fe41c` |
| apk.part8 | 16,777,216 | `60ecbf29e9bf24a72b60f395ecfd13a6f07e31a15bb3bd95da6cf57feb0e81e2` |
| apk.part9 | 16,777,216 | `f6c05b34c613f4d5e82f9bf14e9849605641b3ab9e5d9fe8854d0de8526806cf` |
| apk.part10 | 16,777,216 | `1913bf7a35481531ed4c146430c455cae3c0478c40c92187a500850ac5fc2632` |
| apk.part11 | 7,528,581 | `c7adc43198f3f32908ab3d4338f8bde741f6da606e9492a6ef6fec1fbdc4701d` |

## 发版
- Gitee Release `v3.5.128`（id `1536477`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.128
- 附件 13 个（`apk-manifest.json` + `apk.part0`~`apk.part11`，附件 id `4426027/4426031/4426035/4426037/4426039/4426041/4426043/4426042/4426044/4426045/4426047/4426049/4426050`）；匿名逐卷下载与整包重组校验 `total 192077957 full_sha_ok True all_ok True`（日志 `artifacts/3.5.128-test/release-verify.log`）。
- 旧版清理：已清理 `v3.5.127` 的 13 个旧 APK 分卷附件（日志 `artifacts/_del_35127_attachments.log`，编辑页附件数 13 → 0），Release 说明/tag/本地备份保留；受 Gitee 1GB 附件配额限制，先清理旧附件再上传并校验通过。

## 真机待补（晚上统一执行）
- 见 `tools/night-regression-3.5.128.md`：四机/平板安装 3.5.128（vc419）与接收端 1.0.5；图片轮播持久化/跨目录清单、音频跨目录队列与自动下一首、3.5.127 播放页兜底/手动设备回归；接收端 1.0.5 大图 OOM 重试、API<28 GIF 降级提示、SSDP 诊断导出。
- 低版本 Android 4.4 兼容版按用户决定暂缓，仅记录在 `tools/roadmap-remaining.md`，后续用户发话再启动。
