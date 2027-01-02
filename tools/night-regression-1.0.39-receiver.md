# 夜间回归记录 — 接收端 1.0.39/40（2027-01-02）

## 范围
投屏播放速度 0.5x/0.75x/1.0x/1.25x/1.5x/2.0x：`PlaybackSpeedPolicy`、`PlayerPrefsPolicy.playbackSpeed`、`CastSession` 即时 setPlaybackSpeed、`Settings.playback_speed` 持久化、`PlayerActivity` 本地胶囊按钮/OSD、`/__agentos/player-prefs` 兼容扩展。

## 测试/构建
- `:domain:test` 441 tests / 38 XML / 0 failures / 0 errors（旧 430 零回归）。
- clean 离线构建成功；APK 7,252,938 B / SHA-256 `edc0365017365d658d80a4f968c4f91de7d7e75e266420156b05299bf06af696`；12 权限、无 `.so`。
- 日志：`artifacts/castreceiver-1.0.39/{domain-test-1.log,domain-test-2.log,receiver-build.log,compile.log}`。

## 真机（KBUS 3.5.176/467 → V2055A/PAD 接收端 1.0.39/40，音量 0）
- 远程全档位即时生效：OSD 截图 03–11（V2055A）、21–27（PAD），按钮/prefs 同步；2.0x 实测 1.91x / 1.63x，0.5x 实测 0.37x；`volume=0`。
- 切下一项/自动连播保持 1.5x（clip.mp4→clip2→clip3；clip3 无自动字幕轨，内容行为）。
- force-stop 重启保留 1.5x，重投屏仍 1.5x（`persist-speed-probe.log` 1.33x；`13`、`14` 截图）。
- 本地速度按钮 2.0x→0.5x（`19`、`19a` 截图），播放不中断，原生弹窗轮询同步 0.5x（`20`）。
- 旧端 X500 1.0.38 降级验证通过后再升级 1.0.39；X500/V2055A/PAD/KBUS 安装包 hash 匹配，PE-TL10 锁屏未升级。

## 发布
- `castreceiver-v1.0.39` 2 附件（`4523421`,`4523422`）匿名逐字节校验 200/大小/SHA 通过；旧 1.0.38 旧 2 附件清零；历史 lib/tpl/rootfs 与主仓 v3.5.176 校验 `FINAL_OK=True`（`artifacts/3.5.176-main/release-verify.log`）。

## 遗留
PE-TL10 锁屏密码未知（仍 1.0.37）；2020/d803 ADB 离线待补；短窗口速度采样波动已复测说明。
