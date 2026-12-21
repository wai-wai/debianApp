# 3.4.77 发版说明

- 版本：versionCode 269 / versionName 3.4.77
- APK：app-debug.apk，152,628,101 B，sha256 eb9b9fcacca0ba96a2055292adf594c4a72cc46b3015c3ada2a999050f3cb4f5
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.77/apk.part0（sha256 01c8ea4f22a383ca150ce2cfadc822cf3409921788c75411df9c0f44ae9d22c4）、apk.part1（sha256 4d8770c1ca9642364ea793e5a1c4d71f7fe326f734925c9b0f55388ecf1841d3）、apk-manifest.json

## 变更

1. 代理详情新增「当前节点：XXX ›」行：面板加载时调 9090 /proxies 找 Selector 组（优先 PROXY）读 now；点该行弹出节点列表，点选后 PUT /proxies/PROXY 切换并即时刷新。
2. 「测速并选最快节点」成功后当前节点行同步刷新。
3. 详情说明文案改为「下面『当前节点』点一下就能直接换节点，懒得挑就点『测速并选最快节点』自动切」。

## 真机验证

- 一号机 2020ba9a：安装 3.4.77 / 269；代理详情当前节点显示 MOCK-TWO-B → 点行弹列表选 MOCK-TWO-A → 控制端 now=MOCK-TWO-A，行变「当前节点：MOCK-TWO-A」并 Toast「已切到：MOCK-TWO-A」；再点「测速并选最快节点」→ 切回 MOCK-TWO-B（112 ms），当前节点行同步为 MOCK-TWO-B。
- 二号机 KBUSQGGE998HH6R4：技能脚本无人值守升级成功；启动概览正常（v3.4.77），影视站 8091 返回 200。
- 门户 8090、一号机影视站 8091 均 200。

## Gitee

- 新建 Release v3.4.77（id 1476562），上传 apk-manifest.json / apk.part0 / apk.part1。
- 删除 v3.4.75 的 APK 附件（保持只留最近两版 APK）。