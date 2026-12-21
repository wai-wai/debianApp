## 3.4.71 · 订阅换得动、看得见

- 修坑：换订阅链接后只重启 mihomo 会继续吃 providers/sub.yaml 旧缓存（节点还是旧的）——现在重启后自动经控制端 PUT /providers/proxies/sub 重拉一次，并 toast「订阅已重拉 ✓ N 个节点」。
- 代理详情页新增「订阅状态」行（显示拉到几个节点 / 失败原因）+「检查订阅」+「刷新订阅（让 mihomo 立刻重拉一次）」按钮。
- 订阅弹窗新增「从剪贴板粘贴」一键填入。
- 真机验证（一号机）：剪贴板粘贴可用；1→2→1 节点换订阅生效；mock 改 3 节点后点「刷新订阅」状态行原地变 3 个节点；测代理通 ✓ 150 ms。

APK 152MB 分两卷发布，下载 apk.part0+apk.part1 后合并（copy /b apk.part0+apk.part1 out.apk），sha256 见 apk-manifest.json。versionCode 263。