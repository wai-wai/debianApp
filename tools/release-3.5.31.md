# 3.5.31 发版记录

- **版本**：versionCode 323 / versionName 3.5.31
- **提交**：功能+文档初稿 `7a6633d`；本次回填另行提交，均为 `smalleryuan <smalleryuan@users.noreply.github.com>`
- **APK**：`build-3531/app/outputs/apk/debug/app-debug.apk`，191,672,180 B，sha256 `1ad45da45ab7a0fba9a9751207d1bde32683c81f5eefb36d1e81e2711159fa8e`
- **分卷**（`artifacts/apk-parts-3.5.31/`）：
  - `apk-manifest.json` 662 B
  - `apk.part0` 83,886,080 B，sha256 `bbd144195bc2cf8cba6a536909ddba379f4186fb8ed15a596f991067206605c9`
  - `apk.part1` 83,886,080 B，sha256 `bbb7c5de751368bd2b34c0cf232c67da7543d23d924cbba269dc22252238a150`
  - `apk.part2` 23,900,020 B，sha256 `58109aef79d9f42265ad2f7e1f12dcc734ad7c77a3c9253ea1b9d0d0ee3bb49b`

## 内容
- 内网服务台新增「服务控制（电脑端直接启停）」：所有已登记服务状态胶囊（运行中 / 已停止 / 手动暂停），运行中可重新启动/停止，已停止可启动；停止二次确认并禁用按钮防重。
- `POST /services/control`：Basic Auth 保护，端口格式错误 400、未登记 404、动作不支持 400；复用手机端 `peerControlLocalService`，最多等 25 秒，303 回首页 `/?msg=...#svc-端口` 显示结果横幅；`/api/status` 增加 `services` 数组。
- 修复未认证 POST 关闭连接前未读请求体导致的连接重置（`drainBody`）。

## 真机验证
- 五号机 `2020ba9a`（vivo V1921A Android 10）安装 3.5.31 / 323，14 项验证全部通过：无认证首页/POST 均 401；status 返回 17 个服务；非法参数 400/404；ntfy 8093 实测停止→手动暂停且端口拒绝连接，启动/重启→恢复监听并运行，消息含已停止/已启动/已重启。
- 本轮仅五号机在线验证；三号机锁屏未装、四号机离线、WiFi 机跳过，其余手机晚上统一回归；frp 保持暂停。
- 截图：`artifacts/3.5.31/service-control.png`（266,738 B，1000×2100）。

## Gitee Release
- Release：`v3.5.31`，id `1486353`，tag 指向 `7a6633d` / master。
- 附件：`4257037` apk-manifest.json、`4257040` apk.part0、`4257041` apk.part1、`4257042` apk.part2。
- 配额清理：已删除 v3.5.29（release `1486325`）的旧附件 `4256903/4256904/4256905/4256906`，保留最近两版 v3.5.30 / v3.5.31 的 APK 附件；固定资源 release（rootfs / tpl / lib）未动。
- 匿名校验：`https://gitee.com/smalleryuan/debian-app/releases/download/v3.5.31/apk-manifest.json` 返回 200，内容与本地一致（versionName 3.5.31 / versionCode 323 / 191,672,180 B）。