# 3.5.65 共享文件夹视频字幕样式设置：颜色、背景与描边 · 发版记录

- 版本：`versionCode 357` / `versionName 3.5.65`
- 主提交：`9adead6 feat(3.5.65): 视频字幕颜色背景与描边样式设置`，tag `v3.5.65`（已 push master 与 tag）
- 构建：`.\gradlew.bat clean assembleDebug -I artifacts\_build3565.gradle --offline --console=plain` → `BUILD SUCCESSFUL in 25s`（39 tasks）
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.65 成功，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.65 (357)`、`httpsAvailable=true`
- APK：`build-3565\app\outputs\apk\debug\app-debug.apk`，191,058,502 B，sha256 `9f58a821f154a669bc173722605eed3e212d02a96569fbe7f40293823533918b`
- 分卷（`artifacts/apk-parts-3.5.65/`）：
  - `apk-manifest.json` 662 B sha256 `38ef035528fb1ae8aad27fecf9de0a1450d7c80fbe8306a4ea56f1115fba5b22`
  - `apk.part0` 83,886,080 B sha256 `cb60fc9871f23a1d1c22bf609dac9cbb62d7966ea6e7f62ee501668bb9a410eb`
  - `apk.part1` 83,886,080 B sha256 `17174bcbf4b58fac7e96ee62360a3869e95bd92899462c3940c59c7083799ecb`
  - `apk.part2` 23,286,342 B sha256 `dea6cbe7358cc83899bb7311b93adfcd2b0cd27cdabedb3f2bfcf41313eab3ef`
- Gitee Release：`v3.5.65 共享文件夹视频字幕颜色、背景与描边`，创建时间 `2026-12-22T13:54:12+08:00`；附件 `apk-manifest.json`=4281551、`apk.part0`=4281555、`apk.part1`=4281559、`apk.part2`=4281560；上传前已删除 v3.5.63 旧附件 `4281025/4281028/4281034/4281037`；当前仓库保留 v3.5.64 与 v3.5.65 两版 APK
- 匿名下载校验：manifest http=200 len=662 sha 一致；part0/part1/part2 均 http=200 且长度、sha256 与 manifest 一致；v3.5.63 part0 为 404；v3.5.64 manifest 为 200
- 验证：`_test65.py` 64 项断言全过；Edge CDP 验证初始 `white/dark/未描边` 与初始 `#cueStyle`、黄/青/绿/白四色映射、纯黑/深蓝灰/无背景/半透明黑背景映射、描边勾选/取消与存储、黄色+纯黑+描边刷新后控件选中项与 `#cueStyle` 全部恢复；音频页无字幕样式控件且音量/静音/播放列表正常；截图 `artifacts/3.5.65/player-subtitle-style-controls.png`（1000×1139，88,110 B）与 `player-subtitle-yellow-outline.png`（1000×1191，85,011 B）
- 共享目录：演示目录与回收站已清理，根目录恢复基线 3 项