# 3.5.22 发版记录

- 版本：`3.5.22` / versionCode `314`
- APK：`build-3522/app/outputs/apk/debug/app-debug.apk`，190,910,886 B，sha256 `53bb718e12414faa2e8b94c270bd50daf73af62c0b93cb91a1222309f0c52ea6`
- 规划：`tools/plan-3.5.22-fullset-balanced.md`
- 真机：四号机 `GSLDU16704010571`、五号机 `2020ba9a`、三号机 `d803a8e7` 均升级到 3.5.22 / 314；WiFi 机 `192.168.0.15:5555` 跳过；frp 保持暂停。
- 功能：全套差集安装与副本自动补齐按「当前已装服务数 + 本次已分配项数」负载均衡优先空闲手机；确认框显示当前已装数/推荐新增数/补齐后约多少项/批次数与轮次；远端按每批最多 2 项切分下发。
- 验证结果：四号机主控 8 项缺口按 11 / 11 / 5 现有负载分配为 1 / 1 / 6 项（四号机 Radicale、五号机 Gatus、三号机 Gitea/OpenList/aria2/Vaultwarden/ntfy/Readeck 分 3 批）；完成后三号机 6 个新服务全部运行，三机已装分别 12 / 13 / 11 项，全集群可远程部署覆盖 19/19（缺 0 项）。
- 截图：`artifacts/3.5.22/confirm.png`、`done.png`、`peers.png`
- 附件：Release id `1485215`，`apk-manifest.json` 4253521、`apk.part0` 4253548、`apk.part1` 4253552、`apk.part2` 4253554；删除 v3.5.20 Release `1484842` 旧附件 `4252444 / 4252447 / 4252456 / 4252460`（204），保留最近两版 v3.5.21 / v3.5.22。首次上传分卷遇到仓库附件 1 GB 配额限制，清理旧版附件后重传成功。