# 3.5.42 共享文件夹多选打包下载与窄屏适配

## 背景
- 3.5.41 已有单文件下载、单目录「打包 ZIP」和「打包下载当前目录」，但想一次带走当前目录里的某几个文件 / 文件夹（例如一份文档加一个配置目录），只能分别下载或把整个目录都打包。
- 移动端 420px 左右宽度下共享文件夹表格与上传区向右溢出，右侧「删除」等按钮被截断。

## 设计
- **批量打包路由**：新增 `POST /files/download-batch`（Basic Auth，位于通用 `/files/` 路由之前），表单字段 `dir`（当前目录相对路径）与 `items`（换行分隔的相对根路径列表，最多 200 项）。
  - 校验：`dir` 经 `safeResolve` 且必须是目录（缺失/非法 400/403，不存在 404）；空选择 400；每个 item 经 `safeResolve`（`..`、NUL、越界 403）、必须存在（404）、规范路径必须在当前目录内（跨目录 403）；重复项按规范路径去重。
  - 打包：临时 ZIP 顶层条目为每个所选文件 / 文件夹原名；文件复用 `zipAddFile`（保留修改时间、累计 512 MB / 5000 条目上限，超限 413），目录复用 `zipAddDir`（递归保留子目录结构、跳过越界符号链接、防目录环）；空目录写目录条目。
  - 响应：`Content-Type: application/zip`、`Content-Length`、`Content-Disposition: attachment; filename="selected.zip"; filename*=UTF-8''<目录名>-选中项.zip`、`X-Content-Type-Options: nosniff`、`Cache-Control: no-store`；临时 ZIP 在发送后 `finally` 删除。
- **目录页交互**：表头新增 `ckAll` 全选复选框，每行新增 `name="ck"` 复选框（`value` 为相对根路径）；底部工具行新增隐藏 iframe 表单 `zipForm`（`target="zipFrame"`，避免页面跳转）与「打包下载选中项（ZIP）」按钮。
  - JS：`toggleAll` 全选/取消；`syncAll` 同步全选与半选（`indeterminate`）；`submitZip` 无选择时 `alert` 提示，否则将勾选值用换行拼接写入 `items`，按钮禁用并显示「正在打包…」，3 秒后恢复。
- **窄屏适配**：`@media(max-width:560px)` 放在基础样式之后（避免被后续规则覆盖）：上传区纵向排布、按钮与文件选择框 100% 宽并 `box-sizing:border-box`；目录表改为每项两行卡片（第一行复选框 + 名称 + 大小，第二行操作按钮居左换行，隐藏表头「大小/操作」字样但保留全选框）；工具行与页脚自动换行、`word-break` 防溢出。

## 验证计划
- 五号机 `2020ba9a` 安装 3.5.42 / 334，`/api/status` 返回 3.5.42 (334)。
- `/files/` 200 含 3 个 `name="ck"`、1 个 `id="ckAll"`、`/files/download-batch` 表单与 `toggleAll` / `syncAll` / `submitZip`。
- 混合选择文件 + 文件夹：200，ZIP 条目 `测试文件 3.5.28.txt`、`配置示例/`、`配置示例/启动说明.txt`，内容与 sha256 正确，`testzip()` None。
- 仅目录 `电脑文件`：200，条目 `电脑文件/`、`电脑文件/readme.txt`。
- 子目录 `dir=配置示例` 选 `启动说明.txt`：200，顶层条目 `启动说明.txt`，下载文件名 `配置示例-选中项.zip`。
- 空选择 400、`../etc` 403、不存在 404、跨目录选择 403、未认证 401、HTTP 8086 200。
- 截图 `artifacts/3.5.42/files-batch.png`（1000 宽桌面）：复选框、表头全选与批量下载按钮。
- 发版：删除旧版 v3.5.40 的 4 个 APK 附件，保留 v3.5.41 / v3.5.42；分卷上传 Gitee `v3.5.42` 并匿名校验，回填 README/roadmap/app-update/release。