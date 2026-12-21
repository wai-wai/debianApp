# 3.5.32 发版记录

- **版本**：versionCode 324 / versionName 3.5.32
- **提交**：功能+文档初稿 `434c96c`；本次回填另行提交，均为 `smalleryuan <smalleryuan@users.noreply.github.com>`
- **APK**：`build-3532/app/outputs/apk/debug/app-debug.apk`，191,696,422 B，sha256 `0f2f9d2b9b99aaa87cea732020262fad4d13bd7bebc3280f147283596b0f9544`
- **分卷**（`artifacts/apk-parts-3.5.32/`）：
  - `apk-manifest.json` 662 B
  - `apk.part0` 83,886,080 B，sha256 `35d7699b15992c9a6c8ed43eb4b7d924af01ed2e1dc867b2770e77bd70e02d6b`
  - `apk.part1` 83,886,080 B，sha256 `73478fe35038eb2623e05a935013faff6cd84cd7c5dea154a60134ae2e791b87`
  - `apk.part2` 23,924,262 B，sha256 `ec2539dbf73af85270ed12c1225fe190f8d5f4558bfb59735dd4746dc8bd5e3a`

## 内容
- 新增 `QrScanActivity`：App 内实时相机扫码（Camera1 后置预览、取景框/扫描线、闪光灯、相机权限申请、连续对焦、后台节流帧解码），识别成功自动回填订阅弹窗；取消/无权限/无相机安全回退。「相机扫码」不再走系统相机缩略图。
- 新增 `QrDecoder`：相册 RGB 支持 4 方向 + 正常/反色 + Hybrid/GlobalHistogram 双二值化；相机 NV21 Y 平面支持全幅/中心裁剪 80%/60%/反色重试。
- `MainActivity` 统一 `applyScannedQrText()` 回填分享链接或 http 订阅链接；`AndroidManifest.xml` 增加 `CAMERA` 权限与可选相机 feature；`versionCode 324` / `versionName 3.5.32`。
- 规划与实施：`tools/plan-3.5.32-qr-live-scan.md`；路线图 `tools/roadmap-remaining.md` 第 2 项已完成。

## 验证结果
- PC 单测 `QrDecoder` 8/8 通过：RGB 正常、旋转 90°、反色、旋转 270°+反色、空白；YUV 居中裁剪小二维码、反色、空白。
- 五号机 `2020ba9a`（vivo V1921A Android 10）安装最终包 3.5.32 / 324（lastUpdateTime 07:44:18）：
  - 订阅管理 → 添加订阅 → 相机扫码，首次弹相机权限；允许后进入扫码页，提示由「正在打开相机…」变为「相机就绪 · 把二维码放进框内…」，系统相机占用为本 App，确认预览帧持续回调；闪光灯按钮可切换「关闪光灯」；取消返回订阅弹窗正常。
  - 生成测试二维码 `http://192.168.0.5:8088/qr-live-test.yaml` 推送至 `/sdcard/Download/`，从「相册二维码图片」选择后，弹窗输入框自动填入该链接；测试图片已清理。
  - 截图：`artifacts/3.5.32/qr-scan.png`（569,373 B，1080×2400；vivo 系统截屏不采集相机预览层，画面中预览区为黑属系统截屏限制，真机已通过帧回调/就绪提示确认预览在跑）。
- 本轮仅五号机在线验证；三号机锁屏、四号机离线、WiFi 机跳过，其余手机晚上统一回归；frp 保持暂停。测试后已重启代理服务，代理出口实测返回 HTTP 204。

## Gitee Release
- Release：`v3.5.32`，id `1486383`，tag 指向 `434c96c` / master。
- 附件：`4257119` apk-manifest.json、`4257122` apk.part0、`4257123` apk.part1、`4257124` apk.part2。
- 配额清理：已删除 v3.5.30（release `1486342`）旧附件 `4256955/4256957/4256958/4256959`（均 204），保留最近两版 v3.5.31 / v3.5.32 的 APK 附件。
- 匿名校验：`https://gitee.com/smalleryuan/debian-app/releases/download/v3.5.32/apk-manifest.json` 返回 200，内容与本地一致（versionName 3.5.32 / versionCode 324 / 191,696,422 B）。