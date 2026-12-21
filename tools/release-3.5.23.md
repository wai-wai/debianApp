# 3.5.23 发版记录

- 版本：`3.5.23` / versionCode `315`
- APK：`build-3523/app/outputs/apk/debug/app-debug.apk`，190,910,886 B，sha256 `4ec350660cfae371419f4e7168d5bbcabf936d83a00e27fd75f7cf7bfbfd21e4`
- 规划：`tools/plan-3.5.23-replica-cover-all.md`
- 真机：四号机 `GSLDU16704010571`、五号机 `2020ba9a`、三号机 `d803a8e7` 均升级到 3.5.23 / 315；WiFi 机跳过；frp 保持暂停。
- 功能：副本总览新增全集群覆盖行（全部 19 项已安装 / 已覆盖 X/19 尚有 N 项未安装），未覆盖时提供「去全套差集安装补齐未安装服务（缺 N 项）」按钮直达推荐弹窗；副本自动补齐确认框/标题/toast 统一为按负载均衡补齐备用节点；全套差集文案统一为按负载均衡分摊。
- 验证结果：四号机副本总览初始「共 19 项 · 已有备用 11 项 · 单点运行 8 项」「全集群覆盖：全部 19 项可远程部署服务均已安装」；确认框按负载均衡分配本机 3 项（Gatus/Vaultwarden/OpenList）、五号机 4 项（Readeck/ntfy/aria2/Gitea 分 2 批）、三号机 1 项（Radicale），共约 2 轮。执行后四号机 15/15 运行、五号机 17/17 运行（含 mihomo）、三号机新装 Radicale 运行（原有 Syncthing 手动暂停）；副本总览刷新为「已有备用 19 项 · 单点运行 0 项」。
- 截图：`artifacts/3.5.23/before.png`、`confirm.png`、`done.png`
- 附件：Release id `1485301`，`apk-manifest.json` 4253833、`apk.part0` 4253840、`apk.part1` 4253846、`apk.part2` 4253850；删除 v3.5.21 Release `1485056` 旧附件 `4253023 / 4253029 / 4253035 / 4253038`（204），保留最近两版 v3.5.22 / v3.5.23。