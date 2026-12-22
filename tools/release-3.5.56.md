# 3.5.56 共享文件夹分片上传断点续传与暂停/继续 · 发版记录

- **版本**：`versionCode 348` / `3.5.56`
- **APK**：`build-3556\app\outputs\apk\debug\app-debug.apk`
  - 大小：191,042,114 B
  - sha256：`16097ef1c0eb634ac9f09770b5ac6e70ad514b5f06e13d4a5ddd06ec2ffc982a`
- **分卷**：`artifacts/apk-parts-3.5.56/`
  - `apk-manifest.json`：662 B，sha256 `b0874d12e9ab93e455ad4b18caa670793ea2485c5282704a70e4d5019035d343`
  - `apk.part0`：83,886,080 B，sha256 `6ca68bb883884af72c18df56c23711a978ff55ba2b98976b77f486d8fe9c6540`
  - `apk.part1`：83,886,080 B，sha256 `f69d0003b161e748e3ab9fa4eb4e9893728aaa955c9b5c651d6a608fa4fc67ac`
  - `apk.part2`：23,269,954 B，sha256 `94e3340b711992410cbe38414bbbb7215d6776e251e3053c83178b5b7c540313`
- **构建**：`JAVA_HOME=D:\android\jdk17`、`ANDROID_HOME=D:\android\sdk`，`.\gradlew.bat clean assembleDebug -I artifacts\_build3556.gradle --offline --console=plain`，`BUILD SUCCESSFUL in 37s`（39 tasks）。
- **五号机真机验证**：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装成功（lastUpdateTime 2026-12-22 09:22:06 → 2026-12-22 09:50:44），桌面图标启动后 `/api/status` 返回 `vivo V1921A · Debian 环境 3.5.56 (348)`、`httpsAvailable=true`。
- **端到端验证（28 项全过）**：`_test56.py` 覆盖状态接口未认证 401、非法标识 400、不存在 exists=false received=0、HTTP 8086 可用；首片后 exists=true received=4,194,304/name/total/totalSize 精确匹配，第 2 片后 received=8,388,608，按断点续传末片完成、文件 sha256 一致、完成后 exists=false；取消前 received=10、取消后 exists=false、同标识可重新上传成功。页面断言包含 `chunkPause`、灰色暂停按钮、`>/files/upload-status?upload=`、`j.received%CH===0`、`retryOrFail`、`attempts>=3`、`已暂停 · 已上传`、`继续上传`、`showPaused`、`正在完成当前分片后暂停`；提取 `submitChunked` 经 `node --check` 语法通过。Node 模拟 DOM/XHR 对接真机接口：17,000,000 字节 5 片，第 1 片在途点击暂停 → 25%（4.0 MB / 16.2 MB）停住且按钮「继续上传」→ 继续上传；第 3 片真实写入服务端后模拟响应丢失触发 onerror → 查询状态得到 74% 从第 4 片继续 → 完成跳转 `?up=1`，下载 sha256 一致、目录页显示 16.2 MB。Edge CDP 真实浏览器：选择相同大小文件、限速 1.2 MB/s，上传途中点击暂停，页面实际显示「已暂停 · 已上传 25%（4.0 MB / 16.2 MB）· 点击「继续上传」从断点继续」、按钮「继续上传」、进度条 25%；恢复并解除限速后完成，顶部「✓ 已上传 1 个文件到当前目录」横幅、列表出现 16.2 MB 文件。清理后根目录恢复 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`）、回收站为空。
- **截图**：`artifacts/3.5.56/files-chunk-paused.png`（1000x1028，真实浏览器暂停状态）、`artifacts/3.5.56/files-chunk-resumed-done.png`（1000x1052，继续上传完成横幅与文件列表）。
- **Gitee Release**：待上传回填。
- **文档回填**：README 顶部 P172 + 末尾 3.5.56 小节与两张截图；`tools/roadmap-remaining.md` 第 26 项已完成；`dist/app-update.json` 更新为 3.5.56 / 348（publishedAt `2026-12-22 10:20:00`）。
- **设备说明**：本轮仅五号机安装验证；其余在线手机按约定晚上统一回归；frp 调研规划按用户要求暂不执行；荣耀6/Android 6/armv7 不记录、不推进。
