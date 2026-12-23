# Release 3.5.92 · 片库自动扫描 Download 与导入修复

- 日期：2026-12-23
- 版本：`versionName 3.5.92` / `versionCode 384`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.92`（ID `1498946`）
- APK：191,107,686 B，sha256 `d2a8d0036b258f28fb96e6d667a90491295e5e18da872e59a3a723e9114b2f79`
- 五号机：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5），clean 安装 3.5.92 / 384，lastUpdateTime `2026-12-23 12:40:34`

## 变更

1. 苹果CMS 详情「片库恢复」卡片新增自动扫描 `手机存储/Download`（含子目录），列出 `.sql / .sql.gz`，点击文件名确认即可导入；新增 `READ_EXTERNAL_STORAGE` 权限申请、`onRequestPermissionsResult` 与拒绝提示。
2. 本地导入保留「其他目录：用系统文件选择器」入口，不按 MIME 过滤并支持 `ACTION_GET_CONTENT` 兜底；`importVodFromUri` 支持 `file://` 与 content URI，`OpenableColumns.SIZE` 查询异常容错。
3. `vodImportScript()` 先探测/备份 `mac_admin`，异常时 `REPAIR TABLE` 重试，仍失败则导入后按 `/opt/maccms10/.admin-pwd` + `/opt/set-admin-pwd.sh` 恢复后台账号；SQL 导入失败检查退出码并清理临时文件与 `maccms10_keep`。

## 真机验证

- 将 `artifacts/3.4.60/maccms10-clean.sql.gz`（46,607,425 B，44.4 MB）push 到 `/sdcard/Download/maccms10-clean.sql.gz`。
- 进入苹果CMS 详情，首次弹出存储权限并允许；卡片自动扫描出 1 个数据库文件 `maccms10-clean.sql.gz`（44.4 MB · 12-16 23:25 · Download/maccms10-clean.sql.gz）。
- 点击列表项 → 确认框「将导入：maccms10-clean.sql.gz …」→ 开始导入；约 80 秒后结果卡输出：
  - `片库 SQL 已展开（176280741 字节），先保存当前后台账号…`
  - `当前后台账号已备份`
  - `开始导入 maccms10（跳过旧库）…`
  - `后台账号已恢复`
  - `vod_count 113933` / `eth_left 0` / `VOD-IMPORT-OK`
- `http://127.0.0.1:8091/` HTTP 200，首页含 78 个 `vod/detail/id/` 链接；`/opt/maccms10/.admin-pwd` 与导入前一致（后台密码未变）；设备 Download 目录的 SQL 文件保留未被删除。
- 3.5.92 仅验证五号机，其他在线手机晚上统一回归。

## 分卷与上传

- `apk-manifest.json`：4298461，813 B，sha256 `f0cab6ddaf5b6d23b7a5972e73999019211ea0c9ebba75a4f39b768d1defbaad`
- `apk.part0`：4298465，62,914,560 B，sha256 `d71f08f40b7e244db728d0d8e833af321f458b271db7979da5395d16f5a0c275`
- `apk.part1`：4298475，62,914,560 B，sha256 `8730374d590d6d15faa9aea9c5ce8db19f3436b9da61e849647a692ed894fe09`
- `apk.part2`：4298481，62,914,560 B，sha256 `8d59887b4b90568b460dea22842729b9454ba0700d97f7ce59641bf1ae77e3c6`
- `apk.part3`：4298485，2,364,006 B，sha256 `0508bb9601411dd88e00265d66a48b7e34b006eb4243bb15f9b9d9178421ad79`

发版前删除 `v3.5.90` 的 5 个旧 APK 附件（4295292 / 4295297 / 4295312 / 4295326 / 4295335，释放约 182 MB），仓库保留 v3.5.91 与 v3.5.92 两版 APK 附件；匿名 HEAD 5 个附件均 200 且 Content-Length 与本地一致；`v3.5.90` 仅剩 Source code 归档。

## 截图

- `artifacts/3.5.92/vod-scan.png`：扫描列表与导入完成状态（裁剪避开密码）
- `artifacts/3.5.92/vod-import-done.png`：导入结果 `vod_count 113933 / eth_left 0 / VOD-IMPORT-OK`