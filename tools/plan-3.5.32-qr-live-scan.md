# 3.5.32 代理订阅二维码实时扫码与识别增强

## 背景
- 3.4.75/3.4.76 已支持「相册二维码图片」+ 系统相机拍缩略图，但已知问题：系统相机返回的是缩略图，稍远/小二维码经常认不出，只能提示回退相册。
- 本轮将其补完整：App 内实时相机扫码（连续预览帧识别）+ 相册解码增强（反色/双二值化/多方向）+ 统一回填入口。

## 实现
1. **`QrDecoder.java`（纯 Java，依赖 `zxing-core-3.5.3.jar`）**
   - `decodeRgba(pixels,w,h)`：4 个方向 × 正常/反色 × HybridBinarizer/GlobalHistogramBinarizer，应对旋转截图、深色主题/低对比度图片。
   - `decodeYuv(yuv,w,h)`：直接解 Camera1 NV21 预览帧的 Y 平面；全幅 → 中间裁剪 80% → 60% → 反色重试。
2. **`QrScanActivity.java`（App 内实时扫码页）**
   - Camera1 后置相机预览 + 连续对焦；SurfaceView + 自绘取景框（四角定位框 + 扫描线）。
   - `setPreviewCallbackWithBuffer` 复用帧缓冲，后台单线程识别（160ms 节流、AtomicBoolean 防重入）。
   - 运行时申请 `CAMERA` 权限；无权限/无相机/打开失败均回传错误并由调用方提示；支持闪光灯常亮开关与取消按钮。
   - 识别成功 `setResult(RESULT_OK, EXTRA_TEXT)` 返回原始二维码文本。
3. **`MainActivity.java`**
   - 「相机扫码」按钮改为启动 `QrScanActivity`（`REQ_SUB_QR_SCAN`），不再用 `ACTION_IMAGE_CAPTURE` 缩略图；设备无相机时回退相册选图。
   - 相册图片解码改走 `QrDecoder.decodeRgba`；新增 `applyScannedQrText()` 统一处理相册/实时扫码结果（分享链接原样保存，http 链接清洗后回填）。
   - 弹窗提示补充二维码两种入口；`AndroidManifest.xml` 增加 `CAMERA` 权限与相机 feature（非必需）、注册 `QrScanActivity`。

## 验证计划
- PC 单测：用 zxing 生成二维码，验证 `QrDecoder` 对正常/旋转 90°/反色/RGB 与 YUV 帧（含小二维码居中）的识别结果。
- 五号机 `2020ba9a` 安装 3.5.32 / 324：
  - 代理详情弹出订阅弹窗，点击「相机扫码」进入实时扫码页；首次弹相机授权，允许后出现预览画面与取景框；取消能正常返回。
  - 用生成的测试二维码图片推到手机，走「相册二维码图片」验证多种图片（正常/旋转/反色）可识别并回填输入框。
  - 若相机能对准测试二维码，验证实时识别自动回填并关闭扫码页；否则记录 UI/权限/预览/解码单测结果并如实说明。
- 截图：实时扫码页取景界面。

## 产物
- `build-3532/app/outputs/apk/debug/app-debug.apk`，191,696,422 B，sha256 `0f2f9d2b9b99aaa87cea732020262fad4d13bd7bebc3280f147283596b0f9544`；分卷发布到 Gitee v3.5.32，删 v3.5.30 旧附件保持最近两版。

## 实施结果（2026-12-21）
- 代码：`QrDecoder.java`（RGB 四方向 + 双二值化 + 反色；YUV 全幅/80%/60% 裁剪/反色）；`QrScanActivity.java`（Camera1 后置预览、连续对焦、取景框/扫描线、帧缓冲复用、后台节流解码、相机权限、闪光灯、取消回传）；`MainActivity.java` 相机扫码改启动 `QrScanActivity`（无相机回退相册）、相册解码走 `QrDecoder`、新增 `applyScannedQrText()` 统一回填；`AndroidManifest.xml` 加 CAMERA 权限/feature 并注册扫码页。
- PC 单测（`zxing-core-3.5.3.jar` + `QrDecoder`）：8/8 通过（RGB 正常、旋转 90°、反色、旋转 270°+反色、空白；YUV 居中裁剪小二维码、反色、空白）。
- 五号机 `2020ba9a` 安装 3.5.32 / 324（lastUpdateTime 07:44:18）：
  - 订阅管理 → 添加订阅 → 相机扫码，首次弹相机授权，允许后进入 `QrScanActivity`；取景框与界面正常，提示从「正在打开相机…」变为「相机就绪 · 把二维码放进框内…」（说明预览帧回调持续到达，`dumpsys media.camera` 显示本 App 占用 Camera ID 0）；闪光灯按钮切换为「关闪光灯」；取消后回到订阅弹窗不崩溃。
  - 相册二维码图片：生成含 `http://192.168.0.5:8088/qr-live-test.yaml` 的测试二维码推到 Download，通过系统文件选择器选中后，订阅弹窗输入框自动填入该链接（真机全链路通过）。
  - 截图：`artifacts/3.5.32/qr-scan.png`（扫码页标题/取景框/就绪提示/闪光灯与取消按钮；vivo 系统截屏不采集相机预览层，预览本身已在真机确认有帧）。
  - 装包后代理服务一度停止，已在代理详情点「重新启动」恢复；测试图片已从手机删除。本轮仅五号机在线验证，三号机锁屏、四号机离线、WiFi 机跳过，frp 保持暂停。