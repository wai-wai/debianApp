# 接收端 1.0.30/31 发版记录（2027-01-01）

- 仓库：`D:\work\virtual\cast-receiver`，提交 `dc9736d`，tag `castreceiver-v1.0.30`；Gitee Release：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.30
- 构建：clean 离线 `:domain:test :app:assembleRelease` **2m 5s**，`:domain:test` 226 tests / 0 failures / 0 errors（29 XML；新增 `FreezeDetectorPolicyTest` 10 + `FreezeEventRecordTest` 5）。
- 产物：`artifacts/castreceiver-1.0.30/AgentOS-CastReceiver-1.0.30.apk`，5,692,814 B，SHA-256 `52e43e1cdf9007667191499a47462bb52ac38f34ea6578baf759b21f8504c05c`，MD5 `c658833fcc2be96c80a5c332a5953628`；SHA256SUMS 102 B（`<hash> *AgentOS-CastReceiver-1.0.30.apk` CRLF）。
- 权限/包：aapt 12 项请求权限（11 android.permission + 1 包级动态接收权限），与 1.0.29 完全一致，无危险权限，无 `.so`；主 App 保持 3.5.162/453 不重发。
- Gitee 发布：新建 release（title `AgentOS 投屏 1.0.30：OEM 息屏冻结检测、中文提醒卡与自动恢复（真机验收）`），edit 页上传 2 附件（attach ids 4499259 / 4499263）并绑定；匿名下载校验 `AgentOS-CastReceiver-1.0.30.apk` HTTP 200 size=5692814 sha 一致，`SHA256SUMS` HTTP 200 size=102 sha 一致，`ALL_ATTACHMENTS_MATCH=True count=2`（`artifacts/castreceiver-1.0.30/release-verify.log`、`gitee-submit.log`、`gitee-upload.log`、`gitee-bind.log`）。
- 设备升级：2020ba9a、KBUS、d803a8e7、V2055A、平板全部 UI 模拟升级 1.0.30/31，设备 base.apk SHA-256 全一致；详细字段与冒烟见 `verify-all-1.0.30.log`。
