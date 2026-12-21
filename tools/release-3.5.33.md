# 3.5.33 发版记录

- **版本**：versionCode 325 / versionName 3.5.33
- **提交**：功能+文档+分卷 `c45e642`；本次回填另行提交，均为 `smalleryuan <smalleryuan@users.noreply.github.com>`
- **APK**：`build-3533/app/outputs/apk/debug/app-debug.apk`，190,976,582 B，sha256 `4077e83d293f2c0338d42b4d4fc24fc73b7d45b4b308aaf5e1e0b4c3fc1c5caf`
- **分卷**（`artifacts/apk-parts-3.5.33/`）：
  - `apk-manifest.json` 662 B
  - `apk.part0` 83,886,080 B，sha256 `6d5fe8bf491076ec7cf6b2912b034ec79e515138840d87eda17038e65e502dd4`
  - `apk.part1` 83,886,080 B，sha256 `73478fe35038eb2623e05a935013faff6cd84cd7c5dea154a60134ae2e791b87`
  - `apk.part2` 23,204,422 B，sha256 `0cceec19ec2ef8a46da67ccb8c6bb0a990eb1beff829e9bc96b59ba47fb87bc6`

## 内容
- `LanPortal.handleUpload` 支持一次 multipart 上传多个文件：循环处理所有带 filename 的 part，单文件上限 32 MB、整批 Content-Length 上限 64 MB（超过返回 413），重名自动追加 `-1`/`-2`，超限或保存失败的跳过并把名称回传 `skip`；成功后 303 回当前目录 `?up=N`。
- 目录页上传表单加 `multiple`、按钮改「批量上传到当前目录」、脚本显示已选文件数与总大小、提交时按钮禁用；新增上传成功绿色横幅与跳过文件黄色横幅。
- 新增 `imageMime()` 支持 png / jpg / jpeg / gif / webp / bmp（不放行 svg）；新增 `GET /files/preview?path=...` 预览页（大图、文件名/大小、返回目录、下载原图；非图片 415）；`GET /files/<rel>?inline=1` 图片返回对应 `Content-Type: image/...` + `Content-Disposition: inline`，普通下载仍为 attachment octet-stream；目录页图片行显示 44×44 懒加载缩略图与「预览」按钮。
- 首页共享文件夹说明更新为「批量上传 / 图片在线预览」；`versionCode 325` / `versionName 3.5.33`。规划与实施见 `tools/plan-3.5.33-batch-upload-image-preview.md`，路线图第 3 项已完成。

## 验证结果
- 五号机 `2020ba9a`（vivo V1921A Android 10）安装最终包 3.5.33 / 325（lastUpdateTime 09:07:12），App 运行中门户 8086 在线。
- 电脑端 Basic Auth 验证：
  - 首页 200，含「批量上传」「在线预览」新说明。
  - 新建测试目录 `_t33_verify` 后一次 multipart 上传 4 个文件（两个同名 `batch-a.txt` + `files-page.png` + `overview-card.png`）返回 303 `Location: /files/_t33_verify/?up=4`；目录页含 `multiple`、批量上传按钮、绿色「已上传 4 个文件」横幅、`class="thumb"` / `loading="lazy"` 缩略图、`/files/preview?path=...` 链接、重名自动生成 `batch-a-1.txt` 和上传脚本。
  - `GET /files/_t33_verify/overview-card.png?inline=1` 返回 200，`Content-Type: image/png`，`Content-Disposition: inline`，240,738 B 且 sha256 与源文件一致；普通下载返回 200 + `application/octet-stream` + attachment。
  - `GET /files/preview?path=_t33_verify%2Foverview-card.png` 返回 200，含 `<img class="pv">`、`?inline=1` 与「下载原图」；txt 文件预览返回 415。
  - 整批声明 70,000,000 B 的 multipart 请求返回 413，提示整批 64 MB / 单文件 32 MB；单文件 33 MB 上传返回 303 且 `Location` 含 `up=0` 与 `skip=`。
  - 测试目录已通过 `/files/delete` 删除（303），手机内未残留测试文件。
- 截图（Edge 无头离线渲染，图片 src 改本地文件以离线显示）：
  - `artifacts/3.5.33/files-batch-preview.png`（1000×750，57,302 B）：目录页批量上传表单、上传成功横幅、两张图片缩略图与「预览」按钮、重名 `batch-a-1.txt`。
  - `artifacts/3.5.33/image-preview.png`（1000×2350，262,831 B）：图片预览页，大图、文件名/大小、返回目录与下载原图。
- 本轮仅五号机在线验证；三号机锁屏、四号机离线、WiFi 机跳过，其余手机晚上统一回归；frp 保持暂停。

## Gitee Release
- Release：`v3.5.33`，id `1486587`，tag 指向 `c45e642` / master。
- 附件：`4258044` apk-manifest.json、`4258054` apk.part0、`4258057` apk.part1、`4258058` apk.part2。
- 配额清理：已删除 v3.5.31（release `1486353`）旧附件 `4257037/4257040/4257041/4257042`（均 204），保留最近两版 v3.5.32 / v3.5.33 的 APK 附件。
- 匿名校验：`https://gitee.com/smalleryuan/debian-app/releases/download/v3.5.33/apk-manifest.json` 返回 200，662 B，sha256 与本地一致（versionName 3.5.33 / versionCode 325 / 190,976,582 B / 3 parts）。