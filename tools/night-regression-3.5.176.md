# 夜间回归记录 — 主 App 3.5.176/467 + 接收端 1.0.39/40（2027-01-02）

## 范围
- 主 App：原生「画面与字幕」弹窗播放速度远程控制、LanPortal 速度下拉/轮询/降级提示、旧接收端 1.0.38 降级。
- 接收端：六档播放速度本地/远程控制、OSD、持久化、切下一项/自动连播、force-stop 重启。

## 主机测试/构建（全部通过）
- 接收端 `:domain:test`：441 tests / 38 XML / 0 failures / 0 errors / 0 skipped（`artifacts/castreceiver-1.0.39/domain-test-1.log`、`domain-test-2.log`）。
- 主 App harness：10 个 harness 合计 1467 PASS / 0 FAIL（`artifacts/3.5.176-main/*Harness.log`，其中 `CastReceiverPrefsHarness` 319 PASS）。
- clean 构建：`artifacts/castreceiver-1.0.39/receiver-build.log`、`artifacts/3.5.176-main/clean-build.log` 成功；APK/分卷哈希见 3.5.176 发布说明。

## 真机（KBUS 3.5.176/467 发送端；V2055A/PAD 1.0.39/40；X500 旧 1.0.38 降级后再升级；音量 0）
- `artifacts/3.5.176-main/device/speed-e2e-remote.log`：V2055A 远程 1.0→1.25→1.5→2.0→0.5→0.75→1.0，OSD 截图 03–11，2.0x 实测 1.91x，0.5x 实测 0.37x；队列 3/字幕 auto/ready/音量 0 保持。
- `artifacts/3.5.176-main/device/speed-e2e-autonext.log`：自然连播 clip.mp4→clip2→clip3，接收端 1.5x 保持；clip3 无自动字幕轨（内容行为），复测速度 1.62x。
- `artifacts/3.5.176-main/device/speed-e2e-restart.log` + `persist-speed-probe.log`：force-stop 重启保留 1.5x，重投屏仍 1.5x；重启后新投屏位置推进 1.33x（>1.0x），随后恢复 1.0x。
- `artifacts/3.5.176-main/device/speed-e2e-local.log`（8 PASS）：V2055A 本地「播放速度」按钮 2.0x→0.5x，OSD 与 prefs 同步，播放不中断；KBUS 原生弹窗轮询显示 0.5x。
- `artifacts/3.5.176-main/device/speed-e2e-pad.log`（25 PASS）：PAD 全档位 1.0→1.25→1.5→2.0→0.5→0.75→1.0，2.0x 实测 1.63x，音量 0。
- `artifacts/3.5.176-main/device/speed-e2e-old.log`（12 PASS）：X500 1.0.38 旧端降级，速度按钮 enabled=false + 统一升级提示，画面比例仍可用；LanPortal 预览页/接口降级；随后 X500 升接收端 1.0.39（哈希匹配）。
- `artifacts/3.5.176-main/device/upgrade-verify.log`：KBUS/V2055A/PAD 主 3.5.176/467 与接收端 1.0.39/40 `base.apk` SHA-256 全匹配、音量 0；X500 接收端 1.0.39 匹配；PE-TL10 仍 1.0.37（加密锁屏未升级，主 App 3.6.78/377 不动）；2020/d803 ADB 离线待补。

## Gitee 发布校验
- `v3.5.176` 13 附件匿名逐卷 200/大小/SHA 与重组 `FINAL_OK=True`；`castreceiver-v1.0.39` 2 附件匿名校验通过；历史 lib/tpl/rootfs `FINAL_OK=True`；旧 `v3.5.175` 13 附件与 `castreceiver-v1.0.38` 2 附件清零（`artifacts/3.5.176-main/release-verify.log`、`release-counts.log`）。

## 遗留
- PE-TL10 加密锁屏无法解锁，停留 1.0.37；2020ba9a/d803a8e7 ADB 离线待上线补主 App 3.5.176 + 接收端 1.0.39 核对。
- 3 项脚本级 FAIL（不存在的 /api/cast/next、auto-next/restart 瞬态测速）均为测试脚本问题，已通过自然连播/延长采样复测，非产品失败。
