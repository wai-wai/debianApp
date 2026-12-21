# 3.5.34 发版记录

- **版本**：versionCode 326 / versionName 3.5.34
- **APK**：`build-3534/app/outputs/apk/debug/app-debug.apk`，190,976,582 B，sha256 `c4153f149d34e8fa98fcfb56ab8c0ca987dd56f0d75976dcd565728e18ae76bc`
- **分卷**（`artifacts/apk-parts-3.5.34/`）：
  - `apk-manifest.json`
  - `apk.part0` 83,886,080 B，sha256 `70c39466924832c5e8951c76281e32fd8fcb18b807cdfd4acced802600128f59`
  - `apk.part1` 83,886,080 B，sha256 `73478fe35038eb2623e05a935013faff6cd84cd7c5dea154a60134ae2e791b87`
  - `apk.part2` 23,204,422 B，sha256 `977a4048616435d2eb83a63c9cabe2e05b0f763abf375620619d62fcf5ca788a`

## 内容
- `Pipeline.java`：`.pipe` 新增可选 `deps:` 段（`步骤号=依赖号,...`，1 起，`0` 为显式起点，未写默认依赖上一步）；`parseDeps()` 校验格式/范围/自依赖/`0` 混写并 Kahn 拓扑检测环；新增 `hasDag()`、`toDepsText()`、`setDeps()`、`effectiveDeps()`、`edges()`；保存/加载支持 `deps:` 往返，旧文件仍走线性/`&` 并行逻辑；`MAX_STEPS=60`。
- `MainActivity.java`：编辑页新增 `pipeDepsInput` 依赖输入框与校验提示；列表卡片 DAG 模式显示「N 步 · DAG 依赖 · 失败即停/失败继续」，每行状态前显示「起点」或「依赖 1,3」，被跳过行显示「已跳过（前置失败）」；DAG 调度按依赖解锁并发提交，失败即停取消全部在跑任务，失败继续递归标记下游跳过并继续独立分支，结束统计成功/失败/跳过；画布套纵向 ScrollView。
- `PipeCanvasView.java`：DAG 模式按最长路径分层、同层纵向排布、跨层曲线连线与箭头，跳过节点显示「– / 已跳过」，禁用拖动排序。
- `versionCode 326` / `versionName 3.5.34`；规划与实施见 `tools/plan-3.5.34-pipeline-dag.md`，路线图第 4 项已完成。

## 验证结果
- PC 单测 `Pipeline`：依赖解析/展开、显式起点 0、保存重载往返、cycle/self/root mixed/range/format 拒绝、老线性文件不变，全部通过。
- 五号机 `2020ba9a`（vivo V1921A Android 10）安装最终包 3.5.34 / 326（lastUpdateTime 09:33:47）：
  - 编辑页正确回填依赖 `3=0 / 4=3 / 5=1,3` 与 `3=1 / 4=1 / 5=2,3`，失败继续/失败即停胶囊状态正确；流水线列表卡片显示「5 步 · DAG 依赖 · 失败继续/失败即停」。
  - 失败继续案例：`false` 起点失败（85 ms exit 1），下游 `sleep 2` 与 `echo merge` 立即显示「已跳过（前置失败）」；独立分支起点 `sleep 2` 正常运行（2.1 s），随后 `echo after3` 完成（60 ms）；结束提示「2 步成功，1 步失败，2 步跳过」。
  - 分支案例：`echo step1` 完成后，两个 `sleep 3` 分支同时处于「运行中」（画布显示两条并行节点），汇合步骤 `echo merge` 排队等待；两分支各 3.1 s 完成后汇合步骤执行（105 ms），全部成功。
  - 画布分层布局与曲线连线验证：失败节点红色连线到跳过节点，独立分支绿色连接到后续步骤，被跳过节点显示「– 已跳过」，DAG 模式提示「依赖模式 · 点节点看输出 · 左右滑动」。
- 截图：`artifacts/3.5.34/dag-editor.png`、`dag-list.png`、`dag-branch-run.png`、`dag-branch-done.png`、`dag-skip-run.png`、`dag-skip-canvas.png`。
- 本轮仅五号机在线验证；三号机锁屏、四号机离线、WiFi 机跳过，其余手机晚上统一回归；frp 保持暂停。

## Gitee Release
- Release `v3.5.34`：id `1486916`，tag `v3.5.34` 指向单根提交 `24ebea1360c281c95c14dd5fb09758c088633a46`。
- 附件：`apk-manifest.json`（id `4259012`，662 B）、`apk.part0`（id `4259019`，83,886,080 B）、`apk.part1`（id `4259024`，83,886,080 B）、`apk.part2`（id `4259028`，23,204,422 B）。
- 匿名校验：4 个附件 `releases/download/v3.5.34/...` 均返回 HTTP 200 且 Content-Length 与本地一致；`apk-manifest.json` 内容与本地一致，APK sha256 `c4153f149d34e8fa98fcfb56ab8c0ca987dd56f0d75976dcd565728e18ae76bc`。
- 仓库历史清理：按 Gitee 超配额死锁处理建议清空旧历史后，推送仅含最新版本的单根提交（树总量 46.5 MB，本地 pack 43.06 MiB，仅保留 `artifacts/3.5.33` / `artifacts/3.5.34` 与最新构建脚本）；重建资源 Releases：`rootfs` id `1486913`（3 附件，141.26 MB）、`tpl` id `1486914`（20 附件，455.44 MB）、`lib` id `1486915`（1 附件，44.45 MB），24 个资源附件逐一匿名 HEAD 校验 HTTP 200 且大小一致。旧 v3.5.33 Release 未再保留（按“保留最新版本即可”）。