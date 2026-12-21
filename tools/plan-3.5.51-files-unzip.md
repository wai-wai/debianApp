# 3.5.51 共享文件夹 .zip 一键解压到同名文件夹 · 实现规划

## 背景

3.5.41~3.5.50 已补齐共享文件夹的下载/打包、上传/预览、搜索排序、回收站、在线编辑、批量移动/复制/重命名；电脑上传 ZIP 后仍只能下载回本地解压。本轮为 `.zip` 文件增加行内「解压」按钮，直接在手机共享目录内解压到同名文件夹，并确保路径安全与失败回滚。

## 方案

- **接口**：`POST /files/unzip` → `handleUnzip`，字段 `dir`（当前目录）、`path`（当前目录直属 `.zip` 文件）。
- **目标**：当前目录下与压缩包同名的文件夹（`项目资料.zip` → `项目资料/`）；同名已存在 409 不覆盖。
- **路径安全**：`zipSafeName` 规整 `\`→`/`，忽略 `./` 与重复 `/`；拒绝绝对路径、`..`、盘符/冒号、控制字符、超长段；写入前再次 canonical path 校验。
- **压缩包结构**：拒绝重复条目（含 Java ZipFile 构造抛出的 duplicate entry）、文件与子路径冲突（`a` 文件 + `a/b.txt`）、空包、损坏或加密无法读取包。
- **资源上限**：条目最多 2000（413）、声明与流式实际解压总计最多 512 MB（413）；超限或任意 IO 失败自动 `deleteRec` 新文件夹回滚。
- **页面**：`.zip` 行在「编辑」「下载」后新增青色「解压」按钮（`button.unzip`），表单提交前 `confirm`；成功 303 回当前目录并带 `?unzipped=1&n=<文件数>&folder=<文件夹名>`，顶部绿色横幅；页脚补充说明。
- **版本与验证**：`versionCode 343` / `3.5.51`；五号机安装真机验证 + 端到端 74 项断言（含 Zip Slip 六类恶意包、重复条目、结构冲突、损坏/空包、2000/2001 条目边界、同名冲突不覆盖、大小写 `.ZIP`、子目录内解压、越界与未认证、清理后基线恢复）。

## 涉及文件

- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`
- `app/build.gradle.kts`
- `artifacts/_build3551.gradle`、`artifacts/_split.py`
- `README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`
- `artifacts/3.5.51/files-unzip-button.png`、`files-unzip-done.png`