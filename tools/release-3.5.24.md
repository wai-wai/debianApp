# 3.5.24 发版记录

- 版本：`3.5.24` / versionCode `316`
- APK：`build-3524/app/outputs/apk/debug/app-debug.apk`，191,609,079 B，sha256 `4a42bb0b2eded951a518c2bc5681d26c853ebac84f348bc906df2a78567623fa`
- 规划：`tools/plan-3.5.24-multi-sub.md`
- 真机：五号机 `2020ba9a`（vivo V1921A，最终包已装并完成多订阅/开关/测速筛选/GitHub 镜像验证）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10，升级并复核 versionName=3.5.24 / versionCode=316）；WiFi 机跳过；frp 保持暂停。
- 功能：
  - 多订阅管理：支持多条订阅同时启用，旧单订阅自动迁移为 `sub0`；订阅弹层支持启停、改名、删除、刷新全部、添加订阅（链接/扫码/相册/本地文件）并自动去重。
  - 多 provider 配置生成：所有启用订阅的节点汇总到「当前节点」统一选配与测速筛选；「订阅生效 ✓ N 个节点」汇总多 provider 健康状态。
  - 代理总开关：新增 `power` 偏好；关闭时停 mihomo 并清空自启/守夜，开启时写配置并重启；首次升级/新装默认关闭且安装不强制先填订阅，配置后再手动开启；启动期间轮询端口显示「正在启动…」。
  - 测速摘要化：显示上次测速时间、可用 X/Y 与前 10 个最快节点；节点筛选支持「只看可用节点」。
  - GitHub 原始订阅链接自动套 `https://gh-proxy.com/` 镜像并去重；修复 UI 线程直接探测导致的 NetworkOnMainThreadException 风险；自动补自启 15 秒/60 秒双重去重避免 mihomo 重复进程。
- 验证结果：
  - 五号机升级后首次启动 `power=false`、mihomo 不运行、自启/守夜标记清空；强制停止 App 再启动仍保持关闭。
  - 点总开关后先显示「正在启动…」，约 15–20 秒后端口监听并显示「代理总开关：已开启」；`ps` 确认仅一个 mihomo 进程（pid 24145 最终包重装后自动恢复运行）。
  - 多订阅显示 2 条启用订阅（`127.0.0.1/sub2.yaml`、`gh-proxy.com/clash.yaml`），健康检查「订阅生效 ✓ 124 个节点」；测速可用 75–82/120；点击「只看可用节点」后当前节点弹层仅列出带延迟节点并成功切换到 `荷兰_02 - nichec.com · 417ms`。
  - 从原始 GitHub 链接 `https://raw.githubusercontent.com/nichecer/clash-node-share/main/clash.yaml?name=clash.yaml` 导入，自动归一为 `gh-proxy.com` 镜像条目并提示已在列表中。
  - 四号机升级后 `/api/status` 返回 `version=3.5.24/316`。
- 截图：`artifacts/3.5.24/switch-crop.png`、`subs.png`、`nodes.png`
- 附件：Gitee Release `v3.5.24`（id `1485562`）上传 `apk-manifest.json`（4254586，662 B）、`apk.part0`（4254624，83,886,080 B）、`apk.part1`（4254633，83,886,080 B）、`apk.part2`（4254635，23,836,919 B）；上传前删除 v3.5.22（id `1485215`）旧 APK 附件 `4253521 / 4253548 / 4253552 / 4253554`（204，释放约 191 MB 以通过仓库 1 GB 附件配额），保留最近两版 v3.5.23 / v3.5.24。