# 3.5.55 共享文件夹大文件分片上传 · 发版记录

- **版本**：`versionCode 347` / `3.5.55`
- **APK**：`build-3555\app\outputs\apk\debug\app-debug.apk`
  - 大小：191,042,114 B
  - sha256：`0e0e7e181d5cfb50c3dfa9d621e1369aa764647f625132e6d68cd7a40390a880`
- **分卷**：`artifacts/apk-parts-3.5.55/`
  - `apk-manifest.json`：662 B，sha256 `f62d95588d039690559762225c31e282884da92d6ff2fe561621421181e06a21`
  - `apk.part0`：83,886,080 B，sha256 `54ff38b7b4bae874565849ba62fd7e01f87b8b89cc96be15500f0126fd811387`
  - `apk.part1`：83,886,080 B，sha256 `f69d0003b161e748e3ab9fa4eb4e9893728aaa955c9b5c651d6a608fa4fc67ac`
  - `apk.part2`：23,269,954 B，sha256 `8f88191460827cce2665c0d261a3e2c4deed05d0e22ceb8c1747bf77f4dec8ab`
- **构建**：`JAVA_HOME=D:\android\jdk17`、`ANDROID_HOME=D:\android\sdk`，`.\gradlew.bat clean assembleDebug -I artifacts\_build3555.gradle --offline --console=plain`，最终 `BUILD SUCCESSFUL in 23s`（39 tasks）。首轮端到端测试发现两处问题并修复后重新构建：① 服务端在超过 8 MB 时未读完请求体就响应 413，客户端收到 RST，改为按 16 MB 上限排空请求体后再响应；② 浏览 `.agentos-uploads/` 被 303 重定向到回收站、下载临时分片返回 404，改为浏览/下载该隐藏目录统一 403「路径不允许」。
- **五号机真机验证**：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装成功（lastUpdateTime 2026-12-22 09:20:14 → 2026-12-22 09:22:06），桌面图标启动后 `/api/status` 返回 `vivo V1921A · Debian 环境 3.5.55 (347)`、`httpsAvailable=true`。安装脚本 `android-apk-install` 补充兼容 vivo 新「风险检测知情确认」复选框：检测到文字「已了解应用的风险检测结果」时先点选再点主按钮。
- **端到端验证**：`_test55.py`（HTTPS 8446 Basic Auth + HTTP 8086 入口）72 项断言全部通过：目录页 `chunkForm`/`chunkFile`/`chunkBtn`/`chunkProgWrap`/`chunkBar`/`submitChunked()`/隐藏 `chunkDir`（子目录正确）、普通上传表单保留、HTTP 8086 页面一致；未认证 401；非法 upload 标识 400、回收站目录/越界目录 403、目录不存在/非目录 404、空文件名 400、total=0 与 513 400、index<0 与 ≥total 400、totalSize=0 400、>1GB 413、offset<0 400、首片 offset≠0 400、空分片 411、单片 >8 MB 413；取消不存在会话 200 且 removed=false、取消非法标识 400、无会话第 2 片 409；真实 8,900,000 字节（sha256 校验）分 3 片上传：首片 200（received=4194304,next=1）、重复首片 409、totalSize/文件名/目录不一致 409、跳片与错误 offset 409、第 2 片 200、末片 200 返回文件名与大小、下载内容 sha256 一致、目录页显示 8.5 MB 且不泄露临时目录；正在上传的临时分片目录浏览/下载/删除/zip-info 预览全部 403；同名再传自动编号 `大文件 测试-1.bin` 且原文件哈希不变、编号副本内容正确；`../越权?.txt` 净化为 `越权.txt` 保存到子目录；末片大小不等于 totalSize 400 并取消、重试 409、未产生文件；首片超过声明总大小立即 400 取消、后继 409；abort 首片会话 200 removed=true、重复取消 200 removed=false、取消后继续上传 409、同标识可复用首片上传 200；1 GB/256 片与 512 片上限允许建会话并清理；HTTP 8086 单片上传可用；清理后根目录恢复 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`）、回收站为空。
- **截图**：`artifacts/3.5.55/files-chunk-entry.png`（1000x954，目录页上传卡片：普通批量上传 + 新增「分片上传大文件」入口与单文件 1 GB / 每片 4 MB 说明）、`artifacts/3.5.55/files-chunk-done.png`（1000x1022，真实 3 片上传 8.9 MB 演示大文件，顶部「✓ 已上传 1 个文件到当前目录」横幅与列表 `演示大文件.bin` 8.5 MB）。
- **Gitee Release**：待上传回填。
- **文档回填**：README 顶部 P171 + 末尾 3.5.55 小节与两张截图；`tools/roadmap-remaining.md` 第 25 项已完成；`dist/app-update.json` 更新为 3.5.55 / 347（publishedAt `2026-12-22 09:40:00`）。
- **设备说明**：本轮仅五号机安装验证；其余在线手机按约定晚上统一回归；frp 调研规划按用户要求暂不执行；荣耀6/Android 6/armv7 不记录、不推进。
