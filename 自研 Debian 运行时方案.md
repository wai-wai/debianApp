# 自研 Debian 运行时：从零移植的工程方案

> 目标：不依赖 PRoot 二进制、不引入 GPL 代码，自己实现"无 root 跑 Debian + 原生 UI"
> 机型基准：iQOO Neo9（骁龙 8 Gen 2 / arm64 / Android 16）

---

## 1. 先划清"自己写"的边界

| 层 | 能否自研 | 难度 | 结论 |
| --- | --- | --- | --- |
| rootfs 构建与分发 | 完全自研 | 低 | 自己做，debootstrap + 自有 sha256 清单 |
| 运行时（chroot 模拟） | 可自研 | **高** | 核心工作量，见第 2 节 |
| 进程/IO/PTY | 可自研 | 中 | JNI 调 `posix_openpt`，约 300 行 |
| IPC 与 UI | 完全自研 | 低 | Compose + 行分隔 JSON |
| 硬件桥（相机/传感器） | 可自研 | 中 | 自己写 JNI/AIDL |
| 终端渲染 | 可自研 | 中高 | 自研 VT 解析器量大，建议 xterm.js（MIT） |

**唯一真正的硬骨头是运行时**：让 arm64 glibc 程序在应用沙箱里以为自己是 `/` 根、是 root、能 fork/exec。架构相同、内核相同，所以不需要 QEMU，只需要"骗过路径和身份"。

---

## 2. 运行时三条路线，按顺序试

### 路线 A：用户命名空间（最快，先探测）

如果内核允许 `unshare(CLONE_NEWUSER|CLONE_NEWNS)` 并能在命名空间内 `mount --bind`，就可以用 `pivot_root` 做**真隔离**，零拦截、零开销。

```c
// probe_userns.c —— 启动时跑一次，结果缓存
int fd = open("/proc/self/ns/user", O_RDONLY);
if (unshare(CLONE_NEWUSER | CLONE_NEWNS) == 0) {
    write_file("/proc/self/setgroups", "deny");
    write_file("/proc/self/uid_map", "0 %d 1", getuid());
    write_file("/proc/self/gid_map", "0 %d 1", getgid());
    if (mount("/data/.../rootfs", "/data/.../rootfs", NULL, MS_BIND, NULL) == 0) return OK;
}
```

**注意**：SELinux 的 `untrusted_app` 域通常不允许 `mount`，即使有命名空间也可能被拒。所以这条路的结论只能是"实测"，不能假设。Android 16 上大概率不通，但探测成本只有半天，值得先试。

### 路线 B：seccomp user notification（推荐主力）

不拦截全部 syscall，只用 BPF 过滤器把**带路径参数的十几个 syscall** 转发给监督进程处理，其余全部原生执行：

```c
struct sock_filter filter[] = {
    BPF_STMT(BPF_LD | BPF_W | BPF_ABS, offsetof(struct seccomp_data, nr)),
    // open/openat/stat/statx/access/readlink/execve/chdir/newfstatat/mkdir...
    BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, __NR_openat, 0, 1),
    BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_USER_NOTIF),
    ...
    BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_ALLOW),
};
seccomp(SECCOMP_SET_MODE_FILTER, SECCOMP_FILTER_FLAG_NEW_LISTENER, &prog);
```

监督循环（伪代码）：

```c
while (ioctl(listen_fd, SECCOMP_IOCTL_NOTIF_RECV, &req) == 0) {
    read_tracee_string(req.pid, arg0_ptr, buf);       // process_vm_readv
    guest2host(buf, &host_path);                      // 路径翻译
    write_tracee_string(req.pid, arg0_ptr, host_path); // process_vm_writev
    ioctl(listen_fd, SECCOMP_IOCTL_NOTIF_SEND, &resp); // 让内核重跑该 syscall
}
```

要点：

- 内核需 ≥5.0（Android 10+ 满足），`SECCOMP_IOCTL_NOTIF_RECV/SEND` 够用；`ADDFD` 需 5.5+。
- `execve` 不能靠改写参数解决（新进程要换镜像），这一支必须 `ptrace` 停一次做重定向——所以是"seccomp 为主 + 少量 ptrace"。
- 计算型负载完全不进监督循环，性能接近原生，这是它比 PRoot 强的根本原因。

### 路线 C：ptrace 全拦截（保底）

就是 PRoot 的思路：每个 syscall 都停、都翻译。实现最简单（不需要过滤器），但 fork 密集场景慢一倍以上。

```c
ptrace(PTRACE_TRACEME);
// 父进程：waitpid → PTRACE_GETREGS → 改写 args/返回值 → PTRACE_SETREGS → PTRACE_CONT
```

只有 A、B 都不可用时才走这条；也可以作为特定程序的兼容开关。

---

## 3. 路径翻译要拦截的 syscall 清单

第一版最简策略：**只翻译绝对路径**，并要求 cwd 始终在 guest 内。这能跑通 bash/ls/python 等 90% 的程序。

| 类别 | syscall | 处理 |
| --- | --- | --- |
| 打开/创建 | `openat`、`openat2`、`creat`、`mkdirat`、`mknodat` | 首参数翻译 |
| 查询 | `newfstatat`、`statx`、`faccessat`、`readlinkat`、`getdents64` | 输入/输出双向 |
| 链接 | `renameat`、`linkat`、`symlinkat`、`unlinkat` | 两个路径都翻 |
| 执行 | `execve`、`execveat` | 翻译 + ptrace 重定向 |
| 目录 | `chdir`、`getcwd` | 记录 guest cwd，`getcwd` 反向映射 |
| 权限 | `chmod/fchmodat`、`chown/fchownat`、`utimensat` | 翻译 + 吞掉失败 |

翻译规则：

```
绝对路径 /etc/passwd        → $ROOT/etc/passwd
相对路径 ./a.txt            → 基于 guest cwd 拼绝对后再翻
符号链接 /bin → usr/bin     → 读 guest 链接内容，按 guest 视角解释后再翻
```

三个必踩的坑：

1. **符号链接**：`/bin/sh → dash` 必须按 guest 视角解析，不能直接交给宿主机 `readlink`。
2. **`/proc`、`/dev`、`/sys`**：按需 bind 到宿主真实节点，否则 `ps`、`/dev/null` 全废。
3. **伪 root**：`-0` 等价物就是拦截 `getuid/geteuid/getgid` 返回 0，并让 `chown` 假装成功。

---

## 4. 模块拆分与工作量（单人估算）

| 模块 | 内容 | 工期 |
| --- | --- | --- |
| M1 探针 | userns / seccomp-notify / ptrace 三项能力检测 + 降级决策 | 3–5 天 |
| M2 运行时核心 | 过滤器、监督循环、路径翻译、伪 root、信号转发 | 4–6 周 |
| M3 进程与 PTY | fork/exec、会话、`posix_openpt` JNI、SIGWINCH | 1–2 周 |
| M4 rootfs 管理 | 构建脚本、分片下载、sha256、解压、增量修复 | 2–3 周 |
| M5 IPC 与 UI | 行分隔 JSON、任务队列、Compose 界面 | 2 周 |
| M6 兼容打磨 | 打通 apt / pip / node，处理 seccomp 拒绝与 OOM | 4–8 周（持续） |

**到"能用"约 3 个月，到"稳"半年。** 其中 M2 是不可压缩的硬成本。

---

## 5. rootfs 自己做（这层最容易做干净）

在 PC 或 WSL 上交叉构建，不依赖任何现成镜像：

```bash
debootstrap --arch=arm64 --foreign --variant=minbase bookworm ./rootfs \
  http://deb.debian.org/debian
cp /usr/bin/qemu-aarch64-static ./rootfs/usr/bin/
chroot ./rootfs /debootstrap/debootstrap --second-stage
# 裁剪 doc/man/locale、预装 python3/ca-certificates，然后打包
tar --numeric-owner -C rootfs -czf rootfs-arm64.tar.gz .
```

打包时生成清单：`sha256sum` + 文件数 + 解压后体积，App 侧逐项校验。

---

## 6. 里程碑与验收

| 阶段 | 交付 | 验收标准 |
| --- | --- | --- |
| P0 | 探针 App | 在 iQOO 上输出 A/B/C 哪条路可用，附原始错误码 |
| P1 | 运行时 MVP | `bash`、`ls /`、`cat /etc/os-release`、`python3 -c print(1)` 全部正常 |
| P2 | 包管理 | `apt update && apt install -y curl && curl https://example.com` 通过 |
| P3 | 产品壳 | Compose 能启停任务、实时看输出、文件导入导出 |
| P4 | 兼容矩阵 | pip / node / ffmpeg / llama.cpp 各跑通一个真实任务 |

P1 是整个项目的生死线：**如果 `apt` 装不上东西，后面都不用做**。

---

## 7. 合规与 clean-room 建议

- **不要照着 proot 源码改写**。阅读 GPL 代码后重写，法律上仍可能被认定为衍生作品。要独立实现，依据应是 syscall 手册、`seccomp(2)`/`ioctl_seccomp(2)` 文档和 AOSP 的 seccomp 策略说明。
- 自研运行时 = 你自己的代码，随便闭源、随便商用。
- Debian rootfs 是"数据"，其中各包各有许可；最稳的做法是首启从镜像站下载，你只做校验与告知。
- 终端若用 xterm.js（MIT），整条链路就没有 GPL 传染。

---

## 8. 风险清单

1. **SELinux**：即使有命名空间，`mount` 也可能被 `untrusted_app` 拒；路线 A 失败要能立刻回落。
2. **seccomp 继承**：应用已带 zygote 的过滤器，叠加 `USER_NOTIF` 过滤器在个别 ROM 上会 `EPERM`，需要探测并回落 ptrace。
3. **`execve` 语义**：seccomp 不能改 syscall 号，execve 必须靠 ptrace，别指望纯 seccomp 方案能省掉 ptrace 代码。
4. **32 位程序**：rootfs 只发 arm64，别混 armhf，否则要额外翻译 ELF 解释器路径。
5. **内存与热**：Android LMK 会在你跑 apt 时杀进程，解压与安装要做分批与限流。
6. **时间成本**：M2 的复杂度被普遍低估，建议先做 P0 探针，用两天结论决定要不要走自研。