# 夜间回归与收尾记录：接收端 1.0.37（2027-01-02）

- **范围**：接收端 `castreceiver-v1.0.37`（versionCode 38）最近投屏来源记录列表/清空 + Android 6 兼容修复；主 App 保持 `3.5.171/462` 未改动；同时复测六台在线设备接收端最终包、权限/音量/首页，以及 Gitee 历史附件恢复受阻状态。
- **构建与单测**：clean `:domain:test assembleRelease --offline` 42s 成功；`:domain:test` **384/0/0/0**；新增 `RecentSendersPolicyTest` 38 项。
- **最终真机 E2E（V2055A 1.0.37，音量 0；KBUS/2020 3.5.171）**：**23 PASS / 0 FAIL**；KBUS 两次合并、2020 置顶、PC 无头 SOAP 未知设备、force-stop 3 条保留、活跃播放中清空保持播放/来源/队列/音量、清空后重启空列表。日志 `artifacts/castreceiver-1.0.37/recent-senders-e2e.log`。
- **API 23 兼容回归**：首次安装 1.0.37 初版在 PE-TL10/X500 首页启动崩溃 `NoClassDefFoundError: DiagLog$$ExternalSyntheticLambda3`（`ThreadLocal.withInitial`）；改匿名 `ThreadLocal` 后 clean 重编，两台均可启动首页并保持音量 0；PE-TL10 主 App 3.6.78、X500 `com.agentos.vmprobe 3.6.94` 均未改动。
- **六台在线最终核对**：2020ba9a / KBUS / V2055A / 平板 / PE-TL10 / X500 的接收端 `base.apk` SHA-256 全部 `5dff065a…03abc5e`，versionName 1.0.37 / versionCode 38，权限 12 项不变，音量 0（X500 speaker 0；PE-TL10 `Muted:true`），首页截图齐全（`artifacts/castreceiver-1.0.37/final_verify/`）。
- **发布**：Gitee `castreceiver-v1.0.37` 2 附件匿名校验 `ALL_ATTACHMENTS_MATCH=True count=2`；旧 `castreceiver-v1.0.36` 2 附件已清理（日志 `cleanup-1.0.36.log`）。
- **未闭环/待办**：
  - d803a8e7 ADB 仍离线；恢复在线后补主 App 3.5.171、接收端 1.0.37 安装、哈希/权限/音量/首页核对。
  - Gitee 历史附件 `lib/maccms10-clean.sql.gz`（46,607,425 B）与 `tpl/pairdrop-1.11.5-bundle.tar.gz`（12,686,850 B）仍受仓库 1 GB 附件配额拒绝（`restore-lib-now4.log`、`restore-pairdrop-now6.log`）；本地备份完整，`tpl` 21 附件无丢失；公开 URL 未恢复，后续配额释放后需安全补传并验证。
  - PE-TL10/X500 仅做安装、启动与首页验证，未做视频投屏播放验证；如后续需验证旧机播放可单独安排。
- **清理**：保留 `build-35171/`、`artifacts/apk-parts-3.5.171/`、`artifacts/castreceiver-1.0.37/`（含最终 APK/日志/截图/最终核对）；旧 `castreceiver-1.0.36` 构建目录可按需清理，但旧 release 已仅保留空页面；主仓构建未新增过期目录。
