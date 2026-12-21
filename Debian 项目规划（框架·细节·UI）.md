# Debian 项目规划：框架 / 细节 / UI

> 定位：手机上的 Linux 执行环境 + 原生 UI。Agent 或用户下任务，Debian 在后台跑，界面全部由 App 自己画。
> 目标机型：Android 10–16，arm64；首验机型 iQOO Neo9（8 Gen 2 / Android 16）

---

## 1. 产品边界

**做**：一个可下载、可自检、可长期使用的 Debian 用户态环境；能跑 Python/Go/Rust/Node/C 工具链；任务有进度、有输出、可取消、可复现。

**不做**：Docker、systemd、Linux 桌面、Android 原生库编译、跨架构（x86）模拟。

一句话验收：**用户能在 3 分钟内装好，用 3 个命令跑起自己的脚本，且知道它为什么失败。**

---

## 2. 技术栈与版本决策

| 项 | 选择 | 理由 |
| --- | --- | --- |
| 语言 | Kotlin + Compose | 现代、声明式 UI、协程天然适配流式输出 |
| minSdk | 29（Android 10） | seccomp user notification 需内核 5.0+ |
| **targetSdk** | **28** | Android 10+ 对 `targetSdk≥29` 的应用禁止执行私有目录文件（W^X）；**这是硬约束** |
| 分发 | 侧载（Gitee Release + 自更新） | targetSdk 28 无法上 Google Play |
| 运行时 | 自研 C（NDK 编译，放 `jniLibs`） | 避开 GPL、避开 android-26 以下分支 |
| rootfs | Debian bookworm arm64，minbase + 预装 | glibc 环境，wheel 生态完整 |
| 存储 | Room（任务/环境/设置） | 轻量、可迁移 |

> 关键决策：如果未来一定要上 Play，只能改成"云端执行 + 本地 UI"，本地 exec 这条路走不通。这一点要在立项时就写进文档，避免后面返工。

---

## 3. 总体架构

```
┌──────────────────────────── App 进程 ────────────────────────────┐
│  Compose UI  ──  ViewModel  ──  Repository  ──  Room            │
│         │                                                        │
│         └─ 绑定/启动 ──►  EnvService（前台服务，specialUse）      │
└────────────────────────────────┬─────────────────────────────────┘
                                 │ 双向管道（行分隔 JSON）
                    ┌────────────▼─────────────┐
                    │   Runtime Supervisor     │  ← 自研 C，nativeLibraryDir
                    │   seccomp-notify 监听     │
                    │   路径翻译 / 伪 root      │
                    └────────────┬─────────────┘
                                 │ fork+exec
                    ┌────────────▼─────────────┐
                    │   guestd（rootfs 内常驻） │  ← 任务调度、超时、并发
                    └────────────┬─────────────┘
                                 │
                    ┌────────────▼─────────────┐
                    │  用户任务进程（python/…）  │
                    └──────────────────────────┘
```

三条设计原则：

1. **UI 永不解析 shell 文本**，只消费结构化事件。后端换成云执行时，UI 一行不改。
2. **运行时只管"骗"，不管业务**。任务编排在 guestd，便于以后替换成远程执行。
3. **每个任务一个进程组**，取消即 `killpg`，不留孤儿。

---

## 4. 运行时细节

### 4.1 启动探针（首次运行执行一次，结果落盘）

依次尝试：用户命名空间 → seccomp-notify → ptrace。结果写 `runtime_caps.json`，后续启动直接读，不重复探测。

### 4.2 监督循环

```
监听 fd（SECCOMP_IOCTL_NOTIF_RECV）
  ├─ 读出 tracee 的路径参数（process_vm_readv）
  ├─ guest→host 翻译（绝对路径 / 相对路径 / 符号链接）
  ├─ 写回（process_vm_writev）
  └─ NOTIF_SEND 让内核重跑
execve / chdir 例外 → ptrace 单次停
```

只处理 syscall 参数中含路径的那十几个，其余 `SECCOMP_RET_ALLOW` 直通。计算型负载不进循环。

### 4.3 特殊路径策略

| guest 路径 | 处理 |
| --- | --- |
| `/`、`/etc`、`/usr`… | 映射到 `files/rootfs/…` |
| `/proc`、`/sys`、`/dev` | 直通宿主真实节点（读为主），`/dev/null`、`/dev/urandom` 白名单直通 |
| `/tmp` | 映射到 `files/tmp`（应用私有，避免与宿主冲突） |
| `/mnt/share` | 映射到 `files/share`，与 App 交换文件 |
| `/sdcard` | 不映射，走 SAF 显式导入 |

### 4.4 伪 root 与身份

拦截 `getuid/geteuid/getgid` 返回 0；`chown/chmod` 失败吞掉返回成功；`setuid` 无视。要保证 `apt` 不因为权限报错中断。

### 4.5 进程与 PTY

- `setpgid` 建独立进程组，取消时 `killpg(SIGTERM)` → 3 秒后 `SIGKILL`
- 交互式命令用 `posix_openpt` + `TIOCSWINSZ`；非交互用双管道（省资源）
- 信号：把 UI 的 Ctrl-C 转发为 `SIGINT` 到进程组

### 4.6 资源与保活

- 任务级 `setrlimit`（CPU 时间、文件大小、进程数）防止 fork 炸弹
- 前台服务 `specialUse` + 常驻通知（显示当前任务数与 CPU）
- 引导用户关闭电池优化与"限制子进程"，检测到未关闭时在 UI 顶部挂黄条

---

## 5. rootfs 与安装器

**构建（PC 侧，一次性）**

```bash
debootstrap --arch=arm64 --foreign --variant=minbase bookworm ./rootfs http://mirrors.aliyun.com/debian
# second-stage 后裁剪 doc/man/locale，预装 python3/git/curl/gcc 等
tar --numeric-owner -C rootfs -czf rootfs-arm64-<ver>.tar.gz .
```

**清单**：`manifest.json` 含版本、解压后大小、文件数、每片 sha256、最低磁盘要求。

**安装流程**：检查空间 → 分片下载（断点续传）→ 逐片校验 → 解压（流式，边解边报进度）→ 去 setuid 位 → 建用户与目录 → 自检（跑 `uname -a`、`python3 -V`）→ 标记就绪。

**修复能力**：`fsck` 级自查（关键目录是否齐全、软链是否断裂），失败给"重建环境（保留 /root 与 share）"按钮。

**升级**：rootfs 版本号；小版本走"覆盖差异文件"，大版本建议重装 + 迁移 `/root`。

---

## 6. IPC 协议（v1：行分隔 JSON）

请求（App → guestd）：

```json
{"id":7,"op":"run","argv":["python3","-V"],"cwd":"/root","env":{"LANG":"C.UTF-8"},"timeout":600}
{"id":8,"op":"cancel","task":7}
{"id":9,"op":"stat","path":"/root"}
```

事件（guestd → App）：

```json
{"id":7,"ev":"start","pid":1234,"ts":1700000000}
{"id":7,"ev":"out","fd":1,"data":"Python 3.11.2\n"}
{"id":7,"ev":"err","fd":2,"data":"bash: xxx: not found\n"}
{"id":7,"ev":"exit","code":0,"ms":842}
{"id":7,"ev":"error","code":"E_OOM","msg":"被杀：内存不足"}
```

错误码约定（UI 直接映射成人话 + 一键建议）：

| 码 | 含义 | UI 建议动作 |
| --- | --- | --- |
| `E_PERM` | 权限/SELinux 拒绝 | "检查是否已关闭限制子进程" |
| `E_NOEXEC` | W^X 拒绝执行 | "检查 targetSdk 与安装来源" |
| `E_NOENV` | 环境未就绪 | "去安装/修复环境" |
| `E_OOM` | 被 LMK 杀 | "减小并发或降 -j" |
| `E_DISK` | 空间不足 | "清理缓存" |
| `E_TIMEOUT` | 超时 | 提供"延长超时重跑" |
| `E_KILLED` | 用户取消 | 无 |

---

## 7. UI 设计

### 7.1 信息架构（底部三 Tab）

```
[ 任务 ]        [ 环境 ]        [ 设置 ]
```

### 7.2 页面清单

| 页面 | 内容 | 关键交互 |
| --- | --- | --- |
| 启动 / 向导 | 三步：下载环境 → 初始化 → 自检 | 单按钮推进，失败就地给原因与重试 |
| 任务列表（首页） | 任务卡片流：名称、命令、状态、耗时、末行输出 | 点卡进详情；右下 FAB 新建；长按复制命令 |
| 任务详情 / 执行 | 输出流（可暂停滚动）、输入行、快捷命令 chips | 发送、Ctrl-C、清屏、导出日志 |
| 新建任务 | 命令输入 + 常用模板（Python 脚本、pip 装包、转码、跑测试） | 模板一键填入 |
| 环境 | 版本、占用空间、文件数、最近自检时间 | 修复、重建、导出 `/root` |
| 设置 | 保活状态、子进程限制状态、镜像源、默认并行度、字体大小 | 状态项直接给"去处理"入口 |

### 7.3 任务列表草图

```
┌─────────────────────────────────────┐
│ 任务                        ⚙  ⋮   │
├─────────────────────────────────────┤
│ ● 运行中  pip install requests      │
│   00:42  ▓▓▓▓▓▓░░░░  正在安装       │
├─────────────────────────────────────┤
│ ✓ 完成    python train.py           │
│   2m13s   exit 0                    │
├─────────────────────────────────────┤
│ ✕ 失败    gcc main.c -o main        │
│   0.8s    E_NOEXEC · 查看建议 ›      │
└─────────────────────────────────────┘
                            ( + 新建 )
```

### 7.4 执行页草图

```
┌─────────────────────────────────────┐
│ ‹  pip install requests      ⏸  ⋯  │
├─────────────────────────────────────┤
│ Collecting requests                 │
│   Downloading requests-2.31… (64kB) │
│ Installing collected packages…      │
│ ▌                                   │
├─────────────────────────────────────┤
│ $ [ 输入命令…              ]  ▶     │
│ [清屏] [Ctrl-C] [导出] [复制全部]    │
└─────────────────────────────────────┘
```

### 7.5 交互原则

1. **状态永远可见**：长任务必须有进度或心跳，超过 3 秒无输出显示"仍在运行"。
2. **错误给下一步**：每个错误码都有"一键建议动作"，不出现纯技术栈信息。
3. **输出可回看**：默认保留最近 5000 行 + 落盘全量，支持按任务导出。
4. **不做伪终端炫技**：v1 用等宽文本流 + 有限 ANSI 着色，不追求完整 VT100。
5. **沉浸但可中断**：执行页可下滑收起为卡片，后台继续跑。

### 7.6 视觉基调

深色为主（终端场景习惯），强调色一个（运行中=蓝、成功=绿、失败=红、警告=黄）；等宽字体用于输出区；卡片圆角 12dp，间距 12dp。

---

## 8. 数据模型

```
Task(id, name, argv, cwd, status, created_at, started_at, ended_at, exit_code, error_code)
Event(id, task_id, seq, type, payload, ts)          -- 输出/状态，按 seq 追加
Env(id, version, path, bytes, state, sha256, checked_at)
Setting(key, value)
```

任务上限：默认保留最近 200 条 + 7 天，超出自动归档输出文件。

---

## 9. 工程结构

```
app/
  src/main/java/.../ui/{task,env,settings,wizard}
  src/main/java/.../core/{TaskRepo,EnvRepo,RuntimeClient}
  src/main/java/.../service/EnvService.kt
  src/main/cpp/{supervisor.c,translate.c,seccomp_filter.c,pty.c,probe.c}
  src/main/jniLibs/arm64-v8a/libsupervisor.so
rootfs-tools/            # PC 侧构建脚本，不进 APK
  build-rootfs.sh  make-manifest.py  upload.sh
guestd/                  # rootfs 内常驻，Go 静态编译（无依赖，启动快）
docs/                    # 本文档、协议、错误码
```

CI（Gitee Go / 本地脚本）：`ndk-build` → 单测 → 打 APK → 传 Gitee Release（沿用你现有习惯）。

---

## 10. 里程碑

| 阶段 | 交付 | 验收标准 | 预估 |
| --- | --- | --- | --- |
| P0 | 探针 APK | 真机输出三条路线可用性 + errno | 3–5 天 |
| P1 | 运行时 MVP | `bash` / `ls /` / `cat /etc/os-release` / `python3 -V` 正常 | 3–4 周 |
| P2 | 安装器 + 向导 | 首装 3 分钟内完成，弱网可续传，校验失败有明确提示 | 2 周 |
| P3 | 任务流 UI | 新建/运行/取消/导出全链路通畅，杀进程能恢复 | 2 周 |
| P4 | 工具链与基准 | `apt install gcc` + `pip install numpy` + `go build` 各成功一次 | 2 周 |
| P5 | 稳定性 | 连续 50 次任务无泄漏；异常恢复率 > 95% | 持续 |

**P1 是生死线**：`apt` 跑不通就没必要做 UI。

---

## 11. 测试计划

- **单测**：路径翻译表（绝对/相对/软链/`..` 越界）、协议编解码、错误码映射
- **仪器化**：服务生命周期、前后台切换、进程被杀恢复
- **真机矩阵**：Android 12 / 14 / 16 各一台（iQOO + 云真机）
- **性能门槛**：runtime 就绪 < 3 s；`python3 -c pass` < 600 ms；空闲内存 < 120 MB；单任务峰值 < 400 MB
- **异常注入**：磁盘写满、网络中断、强杀、低电量模式

---

## 12. 风险与"不做"

| 风险 | 应对 |
| --- | --- |
| targetSdk 28 限制分发渠道 | 明确只走侧载；需要上架时改用云执行 |
| SELinux 拒绝 exec | 探针提前暴露，UI 直接给结论 |
| LMK 杀进程 | 降低并发、任务前置内存检查、引导关电池优化 |
| rootfs 体积与首装体验 | 分片 + 断点续传 + 预装常用工具减少首次 apt |
| 后续 Android 版本变化 | 运行时与 UI 解耦，版本适配只改运行时 |

**不做**：Docker、GUI 桌面、Android 原生编译、多用户共享环境、root 特权功能。

---

## 13. 第一周做什么

1. 建仓库骨架（`app/` + `rootfs-tools/` + `docs/`）
2. 写 P0 探针（`probe.c` + 一个结果页），在 iQOO 上跑出三级路线结论
3. 用 `debootstrap` 出一个最小 bookworm arm64 rootfs，跑通"手工 `chroot`-less 执行一条命令"
4. 把结论回填到本文档的"运行时细节"一节

做完这四步，P1 的工作量就能估准了。

---

## 14. P0 探针实测结论（2026-12-06，iQOO Neo9 / Android 16 / kernel 5.15.197）

设备基线：page_size=4096，uid=10416，进程 seccomp_mode=2，RAM 15227 MB。

| 探测项 | 结果 | 解读 |
| --- | --- | --- |
| 执行 `/system/bin/sh` | OK | 基线正常 |
| 执行应用私有目录内的二进制 | **OK** | targetSdk 28 生效，**W^X 不拦**，方案前提成立 |
| `unshare(CLONE_NEWUSER)` | FAIL, errno=22 (EINVAL) | 内核未启用 user namespace，`/proc/sys/user/max_user_namespaces` 不可读 |
| `unshare(CLONE_NEWNS)` | 未执行到 | 前置失败 |
| seccomp user notification | **OK**，255 次通知，路径读取成功（`/dev/__properties__/property_info`） | 路线 B 可用，`process_vm_readv` 取参数、`CONTINUE` 放行均正常 |
| ptrace | OK，子进程 exit=42 | 兜底可用，`execve` 重定向有保障 |
| fork+exec ×20 | 339 ms（约 17 ms/次，含 sh 启动） | 单次任务启动开销偏高，任务调度必须常驻进程池 |
| **结论** | **runtime=seccomp_notify** | 走路线 B，ptrace 只用于 `execve` |

两个已踩的坑，写进代码注释：

1. 安装过滤器前必须 `prctl(PR_SET_NO_NEW_PRIVS, 1, 0, 0, 0)`，否则 `seccomp()` 返回 **EACCES**（首次探针就是这样误判的）。
2. `PTRACE_CONT` 之后组停会被重复上报，必须循环 `waitpid` 直到 `WIFEXITED/WIFSIGNALED`，否则会误判 ptrace 不可用。

产物：`app/`（探针 APK，41 KB）、`artifacts/probe_result_2026-12-06.txt`、`artifacts/probe-2026-12-06.png`。