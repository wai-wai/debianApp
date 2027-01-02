# 夜间回归 — 接收端 1.0.38/39（2027-01-02）

- 范围：纯 JVM `SenderBlockPolicy` + 持久化屏蔽名单（IPv4/IPv6 规范化、去重、上限 32、单项解除/清空、损坏回退）；首页「最近投屏设备」区域「屏蔽名单/管理」入口；被屏蔽 IP 的媒体控制请求 HTTP 403 JSON `sender_blocked`「本机已被接收端屏蔽」；GET desc/health/player-prefs 可用；不改权限 12 项、无 `.so`、协议/端口不变；音量 0。
- 单元：`SenderBlockPolicyTest` 46 项；`:domain:test` **430 tests / 0 failures / 0 errors / 0 skipped**（37 XML；旧 384 项零回归）→ `artifacts/castreceiver-1.0.38/domain-test-2.log`。
- 构建：`gradlew.bat clean :domain:test assembleRelease --offline --console=plain` BUILD SUCCESSFUL；APK 5,783,932 B SHA-256 `f9f87c7bc351c08b314d9c0d5c0c684eddb4d3123841456adb96ae3b92521dc8`、MD5 `529a0447a60bb95db8b7408916d2e180`；SHA256SUMS 99 B SHA-256 `3b70563dd0413c358f42f2a51ca12d3ca26706e2c782191ce0903d19b8542445`；aapt 权限 12 项、`.so` 0。
- 真机 V2055A（KBUS 3.5.175 发送，音量 0）：`block_e2e.py` **40 PASS / 0 FAIL**（`artifacts/castreceiver-1.0.38/device/block-e2e.log`）：
  - 活动播放中屏蔽最近来源 192.168.0.4 → 播放保持 PLAYING/位置前进/`volume=0`；Seek(+15000ms) 与暂停被拒（发送端本地 API HTTP 502 + 中文屏蔽提示，`lastError/seekError` 带提示；接收端 logcat `403 sender_blocked action=Seek/Pause`）。
  - 新投屏被拒：KBUS UI 显示中断卡+完整中文提示；`interrupted=true`、`interruptedReason` 含 `HTTP 403 sender_blocked 本机已被接收端屏蔽`；接收端 logcat `SetAVTransportURI/Stop` 403；无会话创建。
  - 解除后 Seek HTTP 200 恢复；force-stop 重开名单保留并继续 403+中文提示；清空名单后新投屏成功。
  - 屏蔽期间 `/desc.xml` 200、`/__agentos/player-prefs` 200、`/__health`（健康头）200 可用。
- 设备：KBUS/V2055A/PAD 接收端 1.0.38/39 SHA 匹配、12 权限、Muted+0、desc 200 PASS；X500 仅接收端 SHA 匹配/12 权限/speaker0/desc 200 PASS（主 App 3.6.94/393 未触碰）；PE-TL10 因加密锁屏未能升级（仍 1.0.37/38，旧版 desc 200，主 App 3.6.78 保留）→ 待补；2020/d803 ADB 离线（d803 LAN desc 200 旧服务）→ 待上线补。
- 发布：Gitee `castreceiver-v1.0.38` 2 附件匿名校验通过（APK/SHA256SUMS 逐字节匹配）；清理 `castreceiver-v1.0.37` 旧 2 附件；历史 `lib=1`/`tpl=19`/`rootfs=3` 未动且匿名校验 `FINAL_OK=True`。
- 备注：诊断导出 `blockedSendersCount/blockedSenders` 字段通过代码路径与策略单测覆盖，真机导出文件未单独作为 PASS 项；`/desc.xml` 在 V2055A/PAD 后台偶发短暂无响应，拉起接收端前台后恢复 200。
