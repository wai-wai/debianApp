# 3.4.76 发版说明

- 版本：versionCode 268 / versionName 3.4.76
- APK：app-debug.apk，152,628,101 B，sha256 3c64c2272e9dd917c63048acb432bffacc588e8506035c81f40cff098066e980
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.76/apk.part0（sha256 165001390710a441884f4000df2117a11be3b727c6a77bab2cfdc190be5e761e）、apk.part1（sha256 df538b1eae35856eb84e6771ba4e9821b4b051ebd2ba0b2f36c625212e40e772）、apk-manifest.json

## 变更

1. 代理详情新增「测速并选最快节点」：GET /proxies 找 Selector 组（优先 PROXY）→ GET /group/{group}/delay 测全部节点（兜底逐个 /proxies/{name}/delay）→ 选最低延迟 PUT /proxies/{group} 切换；结果行显示最快节点 ms 与各节点明细。
2. 订阅导入相关提示（剪贴板/本地文件/相册二维码/相机扫码）改用系统 Toast，弹窗开着也能看见。
3. 相机扫码缩略图太小时提示改用「相册二维码图片」。

## 真机验证

- 一号机 2020ba9a：安装 3.4.76 / 268；代理详情测速 → 「✓ 已切到最快节点：MOCK-TWO-B（108 ms，共测 3/3 个可用）」；控制端 /proxies/PROXY now=MOCK-TWO-B；相机扫码拍照返回后系统 Toast 可见、无崩溃。
- 二号机 KBUSQGGE998HH6R4：技能脚本无人值守升级成功；启动概览正常（v3.4.76），影视站 8091 返回 200。

## Gitee

- 新建 Release v3.4.76（id 1475736），上传 apk-manifest.json / apk.part0 / apk.part1。
- 删除 v3.4.74 的 APK 附件（保持只留最近两版 APK）。