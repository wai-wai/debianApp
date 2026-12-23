# Release 3.5.95 · 搜索页历史、热门词与空态引导

- 日期：2026-12-23
- 版本：`versionName 3.5.95` / `versionCode 387`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.95`（ID `1500021`，tag `v3.5.95` 指向 `03b44f6`）
- APK：191,130,189 B，sha256 `26558b1942f29c4876f36ef76329006ec1d55c324754c733dde6ad48ba1f247b`
- 在线验证机：V1986A `KBUSQGGE998HH6R4`（vivo V1986A Android 12，包名 `com.agentos.vmprobe`），升级安装 3.5.95 / 387，lastUpdateTime `2026-12-23 15:29:15`

## 变更

1. 搜索页模板 `app/src/main/assets/tpl/maccms-vod-search.html` 升级标记 `AGENTOS-VOD-SEARCH v2`，无查询时显示 `#discover` 面板：热门搜索固定 12 词（2025 / 2024 / 电影 / 电视剧 / 短剧 / 纪录片 / 喜剧 / 爱情 / 动画 / 冒险 / 犯罪 / 科幻，均已通过搜索接口确认有结果，点 chip 直接搜索）与最近搜索（`localStorage['agentos.vod.search.history']` 最多 10 条、最近优先去重，点击 chip 或提交搜索时写入，「清空」立即清除并刷新面板）；无历史记录时通过 `.discover.no-hist` 隐藏历史区块并去掉多余分隔线与空白。
2. 空态/短词引导与底部按钮修复：`wd=a` 显示「请至少输入 2 个字或字符」+ 热门搜索引导；无结果 `wd=zzzz` 显示「没有找到与 “zzzz” 相关的影片」+ 热门搜索引导，徽标由「搜索中」修正为「未找到」，且底部不再显示多余的「没有更多了」；`showBottom` 新增 `'none'` 模式，修复无查询与短词提示下页面底部误显示「加载更多」按钮的问题；正常搜索结果加载后隐藏发现面板。
3. `app/src/main/java/com/agentos/vmprobe/MainActivity.java` 部署条件由 `AGENTOS-VOD-SEARCH v1` 改为 `v2`，日志改为「搜索页已更新为历史与热门搜索」；其余搜索模板部署与倒排索引后台同步逻辑保持不变。
4. 版本升至 `versionCode 387` / `versionName "3.5.95"`；新增构建脚本 `artifacts/_build3595.gradle`（构建目录 `build-3595`）；分卷脚本 `artifacts/_split.py` 指向 3.5.95。

## 真机验证

- V1986A 从 3.5.94 升级安装 3.5.95 / 387 成功，启动后站点 `127.0.0.1:8091` 自动部署 v2 模板（页面包含 `AGENTOS-VOD-SEARCH v2`）。
- 无查询：显示「热门搜索」卡片，12 个热门词布局正常，无历史时无空白分隔线。
- 点击热门词「2024」：进入 `?wd=2024`，结果页显示「已加载 24 部」；返回无查询页显示「最近搜索」含「2024」与「清空」。
- 点击「清空」：历史区块消失，热门区块无多余分隔线/空白。
- 短词 `?wd=a`：显示「请至少输入 2 个字或字符」+ 热门搜索引导，无「加载更多」按钮。
- 无结果 `?wd=zzzz`：徽标显示「未找到」，显示「没有找到与 “zzzz” 相关的影片」+ 热门引导，底部无「没有更多了」。
- 接口直连 `http://127.0.0.1:18091/vod-search.php?wd=2024&limit=24` HTTP 200，约 0.117 秒。
- 五号机 `2020ba9a` 离线，本版未在五号机验证；其他在线手机晚上统一回归。

## 分卷与上传

- `apk-manifest.json`：4302209，813 B，sha256 `b049f0801cff2d1b6c7dc4de07f0237921b4357f4677862bbf2628b9cd1fbdac`
- `apk.part0`：4302236，62,914,560 B，sha256 `0634d82f85caadf9999626cbfef44bfaef1393374b2fd3b3c3a9405a58afaacf`
- `apk.part1`：4302244，62,914,560 B，sha256 `8730374d590d6d15faa9aea9c5ce8db19f3436b9da61e849647a692ed894fe09`
- `apk.part2`：4302261，62,914,560 B，sha256 `4cd2f5d9346fb19b481efa7330ea6b2838bb266e42c8f2db9a8422af94741cae`
- `apk.part3`：4302265，2,386,509 B，sha256 `fe8aa42decc88560e2b48f1e1adcac4af82e852912e9d7c6fc46da4d7b8b23cb`

发版前删除 `v3.5.93` 的 5 个旧 APK 附件（4299373 / 4299383 / 4299387 / 4299390 / 4299402，释放约 180 MB），`v3.5.93` 现仅保留 Source code 归档，仓库保留 `v3.5.94` 与 `v3.5.95` 两版 APK 附件。匿名 HEAD 校验 5 个附件均 HTTP 200 且 Content-Length 与本地分卷一致；临时 CORS 上传服务已停止并清理临时脚本。

## 截图

- `artifacts/3.5.95/search-discover.png`：无查询状态热门搜索卡片
- `artifacts/3.5.95/search-history.png`：最近搜索显示「2024」与「清空」
- `artifacts/3.5.95/search-results-2024.png`：点击热门词「2024」后结果已加载 24 部
- `artifacts/3.5.95/search-short.png`：短词 `a` 提示与热门引导
- `artifacts/3.5.95/search-empty.png`：无结果 `zzzz` 显示未找到与热门引导