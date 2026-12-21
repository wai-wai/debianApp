# 3.4.75 发版说明

- 版本：versionCode 267 / versionName 3.4.75
- APK：app-debug.apk，152,611,717 B，sha256 91948237dca9409710680e91ccb82cdca69f325770b3c45a6f7c293d7323aa2e
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.75/apk.part0（sha256 14b7e66c…f296a）、apk.part1（sha256 db9820da…3955a）、apk-manifest.json

## 变更

1. 代理订阅弹窗新增「相册二维码图片」「相机扫码」：ZXing core 离线识别订阅二维码，四方向重试，认出 http(s) 链接回填输入框；弹窗来源按钮排成两行。
2. 任务卡片不再显示命令原文，只保留人话标题 + 状态/耗时/exit（详情页仍有原文）。
3. 周期任务卡片命令默认收起为「查看命令 ›」。

## 真机验证

- 一号机 2020ba9a：安装 3.4.75 / 267；「换订阅链接」弹窗布局正常；相册选测试二维码 sub_qr_test2.png → 输入框变为 http://127.0.0.1:8088/qr-ok.yaml；任务页卡片无命令行；周期任务面板显示「查看命令 ›」收起态。
- 二号机 KBUSQGGE998HH6R4：3.4.74 → 3.4.75 用 android-apk-install 技能脚本无人值守安装成功（自动点「继续安装」540,2254）；启动 App 概览正常，影视站 8091 返回 200。

## Gitee

- 删除 v3.4.73 的 APK 附件（保持只留最近两版 APK）。
- 新建 Release v3.4.75，上传 apk.part0 / apk.part1 / apk-manifest.json。