# 3.5.33 共享文件夹电脑端批量上传与图片预览

## 背景
- 3.5.28~3.5.32 共享文件夹已支持上传/下载/新建文件夹/重命名/删除/在线编辑，但每次只能选一个文件上传，图片只能当附件下载，网页里看不到预览。
- 本轮补齐：一次选多个文件批量上传；图片文件在目录页显示缩略图并可点「预览」看原图。

## 实现
1. **批量上传（`LanPortal.handleUpload` + `dirHtml`）**
   - 上传表单 `input[type=file]` 加 `multiple`；按钮改「批量上传到当前目录」；JS 显示已选文件数量/总大小，提交后按钮禁用显示「上传中…」。
   - 服务端把 multipart 解析改为循环遍历多个 part，逐个保存；单文件上限保持 32 MB，整批请求上限 64 MB（超过 413）。
   - 重名文件沿用 `-1`、`-2` 自动编号；超过单文件上限或保存失败的跳过并在结果横幅列出；成功上传后跳回当前目录 `?up=N` 显示绿色「已上传 N 个文件」。
2. **图片预览（`imageMime` / `handlePreview` / `sendFile` / `dirHtml`）**
   - 支持 png / jpg / jpeg / gif / webp / bmp 六类位图（不放行 svg 对内联防脚本）。
   - 新增 `GET /files/preview?path=...` 图片预览页：大图响应式展示、文件名/大小、返回目录、下载原图；非图片返回 415。
   - `GET /files/...?inline=1` 对上述图片返回 `Content-Type: image/...` + `Content-Disposition: inline`；普通下载仍为 `application/octet-stream` + attachment。
   - 目录列表对图片文件显示 44×44 缩略图（`loading="lazy"`），操作列在「编辑」前增加「预览」按钮。
3. **版本与页面文案**：`versionCode 325` / `versionName 3.5.33`；首页共享文件夹说明更新为批量上传 + 图片在线预览。

## 验证计划
- 五号机 `2020ba9a` 安装 3.5.33 / 325；用 Basic Auth 通过电脑访问 `http://192.168.0.5:8086/`。
- 接口验证：首页含新说明；目录页含 `multiple`、批量按钮、缩略图、预览链接；一次 multipart 上传 3 个文件（含同名重复）返回 303 `?up=3`，目录出现文件且重名自动编号，页面横幅「已上传 3 个文件」；整批超 64 MB 返回 413（代码检查/小流量不实传大文件）；图片 `?inline=1` 返回 200 + image/png + inline，原下载链接仍 attachment；`/files/preview` 返回 200 含大图与下载原图；非图片预览 415；清理测试目录。
- 截图：Edge 无头渲染目录页与图片预览页各一张。

## 产物
- `build-3533/app/outputs/apk/debug/app-debug.apk`，分卷发布到 Gitee v3.5.33，删 v3.5.31 旧附件保持最近两版 v3.5.32 / v3.5.33。