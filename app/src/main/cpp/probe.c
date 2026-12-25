#define _GNU_SOURCE

#include <jni.h>
#include <android/log.h>

#include <errno.h>
#include <fcntl.h>
#include <poll.h>
#include <pthread.h>
#include <sched.h>
#include <signal.h>
#include <stdarg.h>
#include <stddef.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <unistd.h>

#include <linux/audit.h>
#include <linux/filter.h>
#include <linux/seccomp.h>

#include <sys/ioctl.h>
#include <termios.h>
#include <sys/mount.h>
#include <sys/prctl.h>
#include <sys/ptrace.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/syscall.h>
#include <sys/sysinfo.h>
#include <sys/types.h>
#include <sys/uio.h>
#include <sys/utsname.h>
#include <sys/wait.h>

#define TAG "VMPROBE"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

#ifndef SECCOMP_USER_NOTIF_FLAG_CONTINUE
#define SECCOMP_USER_NOTIF_FLAG_CONTINUE (1UL << 0)
#endif

/* ---------------- 报告缓冲 ---------------- */

typedef struct {
    char *buf;
    size_t len;
    size_t cap;
} rep;

/* 管道读取线程会并发追加，rep 需要加锁；单线程探针路径无争用，开销可忽略 */
static pthread_mutex_t g_rep_lock = PTHREAD_MUTEX_INITIALIZER;

static void rep_init(rep *r) {
    r->cap = 32768;
    r->len = 0;
    r->buf = (char *) malloc(r->cap);
    if (r->buf) r->buf[0] = '\0';
}

static void rep_add(rep *r, const char *fmt, ...) {
    if (!r->buf) return;
    pthread_mutex_lock(&g_rep_lock);
    if (r->cap - r->len < 1024) {
        size_t ncap = r->cap * 2;
        char *nb = (char *) realloc(r->buf, ncap);
        if (!nb) {
            pthread_mutex_unlock(&g_rep_lock);
            return;
        }
        r->buf = nb;
        r->cap = ncap;
    }
    va_list ap;
    va_start(ap, fmt);
    int n = vsnprintf(r->buf + r->len, r->cap - r->len, fmt, ap);
    va_end(ap);
    if (n > 0) {
        r->len += (size_t) n;
        if (r->len >= r->cap) r->len = r->cap - 1;
    }
    pthread_mutex_unlock(&g_rep_lock);
}

static void rep_addn(rep *r, const char *s, size_t n) {
    if (!r->buf || n == 0) return;
    pthread_mutex_lock(&g_rep_lock);
    while (r->cap - r->len < n + 1) {
        size_t ncap = r->cap * 2;
        char *nb = (char *) realloc(r->buf, ncap);
        if (!nb) {
            pthread_mutex_unlock(&g_rep_lock);
            return;
        }
        r->buf = nb;
        r->cap = ncap;
    }
    memcpy(r->buf + r->len, s, n);
    r->len += n;
    r->buf[r->len] = '\0';
    pthread_mutex_unlock(&g_rep_lock);
}

/* ---------------- 环境信息 ---------------- */

static int g_userns_ok = 0;
static int g_seccomp_ok = 0;
static int g_ptrace_ok = 0;
static int g_exec_appdata_ok = 0;

static void test_env(rep *r) {
    struct utsname u;
    memset(&u, 0, sizeof(u));
    uname(&u);

    int seccomp_mode = -1;
    FILE *f = fopen("/proc/self/status", "r");
    if (f) {
        char line[256];
        while (fgets(line, sizeof(line), f)) {
            if (!strncmp(line, "Seccomp:", 8)) {
                seccomp_mode = atoi(line + 8);
                break;
            }
        }
        fclose(f);
    }

    int enforcing = -1;
    FILE *s = fopen("/sys/fs/selinux/enforce", "r");
    if (s) {
        if (fscanf(s, "%d", &enforcing) != 1) enforcing = -1;
        fclose(s);
    }

    struct sysinfo si;
    memset(&si, 0, sizeof(si));
    sysinfo(&si);

    rep_add(r, "[env] kernel=%s %s\n", u.release, u.machine);
    rep_add(r, "[env] page_size=%ld uid=%d seccomp_mode=%d selinux_enforce=%d\n",
            (long) sysconf(_SC_PAGESIZE), (int) getuid(), seccomp_mode, enforcing);
    rep_add(r, "[env] ram_total_mb=%lu\n",
            (unsigned long) ((uint64_t) si.totalram * si.mem_unit / 1024 / 1024));
}

/* ---------------- 执行相关 ---------------- */

static int copy_file(const char *src, const char *dst) {
    int in = open(src, O_RDONLY);
    if (in < 0) return -errno;
    int out = open(dst, O_WRONLY | O_CREAT | O_TRUNC, 0700);
    if (out < 0) {
        int e = -errno;
        close(in);
        return e;
    }
    char buf[65536];
    ssize_t n;
    int ret = 0;
    while ((n = read(in, buf, sizeof(buf))) > 0) {
        ssize_t off = 0;
        while (off < n) {
            ssize_t w = write(out, buf + off, (size_t) (n - off));
            if (w <= 0) {
                ret = -EIO;
                break;
            }
            off += w;
        }
        if (ret) break;
    }
    close(in);
    close(out);
    if (ret == 0) chmod(dst, 0700);
    return ret;
}

/* 在子进程里 execve(path)，成功返回 0；失败返回负 errno */
static int run_exec(const char *path, const char *arg, int *exit_code) {
    int pfd[2];
    if (pipe(pfd) != 0) return -errno;

    pid_t pid = fork();
    if (pid < 0) {
        close(pfd[0]);
        close(pfd[1]);
        return -errno;
    }
    if (pid == 0) {
        close(pfd[0]);
        char *argv[] = {(char *) path, (char *) "-c", (char *) arg, NULL};
        char *envp[] = {(char *) "PATH=/system/bin:/system/xbin", NULL};
        execve(path, argv, envp);
        int e = errno;
        ssize_t w = write(pfd[1], &e, sizeof(e));
        (void) w;
        _exit(127);
    }

    close(pfd[1]);
    int child_errno = 0;
    ssize_t n = read(pfd[0], &child_errno, sizeof(child_errno));
    close(pfd[0]);

    int st = 0;
    waitpid(pid, &st, 0);

    if (n == (ssize_t) sizeof(child_errno)) return -child_errno;
    if (exit_code) *exit_code = WIFEXITED(st) ? WEXITSTATUS(st) : -1;
    return 0;
}

static void test_exec(rep *r, const char *files) {
    int code = -1;
    int rc = run_exec("/system/bin/sh", "echo BASE_OK", &code);
    rep_add(r, "[test] exec_system_bin=%s%s%d\n", rc == 0 ? "OK" : "FAIL",
            rc == 0 ? " exit=" : " errno=", rc == 0 ? code : -rc);

    char dst[512];
    snprintf(dst, sizeof(dst), "%s/probe_sh", files);
    int cp = copy_file("/system/bin/sh", dst);
    if (cp != 0) {
        rep_add(r, "[test] exec_appdata=SKIP copy_errno=%d\n", -cp);
        return;
    }
    code = -1;
    rc = run_exec(dst, "echo APP_OK", &code);
    if (rc == 0 && code == 0) g_exec_appdata_ok = 1;
    rep_add(r, "[test] exec_appdata=%s%s%d\n", rc == 0 ? "OK" : "FAIL",
            rc == 0 ? " exit=" : " errno=", rc == 0 ? code : -rc);
    unlink(dst);
}

/* ---------------- 路线 A：用户命名空间 ---------------- */

typedef struct {
    int unshare_err;
    int map_err;
    int mountns_err;
    int mount_err;
} userns_result;

static void test_userns(rep *r, const char *files) {
    int pfd[2];
    if (pipe(pfd) != 0) return;

    pid_t pid = fork();
    if (pid < 0) {
        close(pfd[0]);
        close(pfd[1]);
        return;
    }
    if (pid == 0) {
        close(pfd[0]);
        alarm(6);
        userns_result res;
        memset(&res, 0, sizeof(res));

        if (unshare(CLONE_NEWUSER) != 0) {
            res.unshare_err = errno;
        } else {
            int fd = open("/proc/self/setgroups", O_WRONLY);
            if (fd >= 0) {
                ssize_t w = write(fd, "deny", 4);
                (void) w;
                close(fd);
            }
            char map[64];
            fd = open("/proc/self/uid_map", O_WRONLY);
            if (fd >= 0) {
                int n = snprintf(map, sizeof(map), "0 %d 1\n", (int) getuid());
                ssize_t w = write(fd, map, (size_t) n);
                (void) w;
                close(fd);
            } else if (!res.map_err) {
                res.map_err = errno;
            }
            fd = open("/proc/self/gid_map", O_WRONLY);
            if (fd >= 0) {
                int n = snprintf(map, sizeof(map), "0 %d 1\n", (int) getgid());
                ssize_t w = write(fd, map, (size_t) n);
                (void) w;
                close(fd);
            } else if (!res.map_err) {
                res.map_err = errno;
            }

            if (unshare(CLONE_NEWNS) != 0) {
                res.mountns_err = errno;
            } else {
                char tgt[512];
                snprintf(tgt, sizeof(tgt), "%s/userns_tgt", files);
                mkdir(tgt, 0700);
                if (mount(files, tgt, NULL, MS_BIND, NULL) != 0) {
                    res.mount_err = errno;
                } else {
                    umount2(tgt, MNT_DETACH);
                }
                rmdir(tgt);
            }
        }

        ssize_t w = write(pfd[1], &res, sizeof(res));
        (void) w;
        _exit(0);
    }

    close(pfd[1]);
    userns_result res;
    memset(&res, 0, sizeof(res));

    struct pollfd p = {.fd = pfd[0], .events = POLLIN};
    int pr = poll(&p, 1, 6000);
    if (pr == 1) {
        ssize_t n = read(pfd[0], &res, sizeof(res));
        if (n != (ssize_t) sizeof(res)) memset(&res, 0, sizeof(res));
    }
    close(pfd[0]);
    int st = 0;
    waitpid(pid, &st, 0);

    if (pr != 1) {
        rep_add(r, "[test] userns.timeout=1\n");
        return;
    }
    long max_userns = -1;
    FILE *mf = fopen("/proc/sys/user/max_user_namespaces", "r");
    if (mf) {
        if (fscanf(mf, "%ld", &max_userns) != 1) max_userns = -1;
        fclose(mf);
    }
    rep_add(r, "[test] userns.max_user_namespaces=%ld\n", max_userns);
    rep_add(r, "[test] userns.unshare=%s errno=%d\n",
            res.unshare_err ? "FAIL" : "OK", res.unshare_err);
    if (!res.unshare_err) {
        rep_add(r, "[test] userns.idmap=%s errno=%d\n",
                res.map_err ? "FAIL" : "OK", res.map_err);
        rep_add(r, "[test] userns.mountns=%s errno=%d\n",
                res.mountns_err ? "FAIL" : "OK", res.mountns_err);
        if (!res.mountns_err) {
            rep_add(r, "[test] userns.bindmount=%s errno=%d\n",
                    res.mount_err ? "FAIL" : "OK", res.mount_err);
            if (!res.mount_err) g_userns_ok = 1;
        }
    }
}

/* ---------------- 路线 B：seccomp user notification ---------------- */

static int install_notify_filter(void) {
    struct sock_filter filter[] = {
            BPF_STMT(BPF_LD | BPF_W | BPF_ABS, (uint32_t) offsetof(struct seccomp_data, nr)),
            BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, (uint32_t) __NR_openat, 0, 1),
            BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_USER_NOTIF),
            BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, (uint32_t) __NR_newfstatat, 0, 1),
            BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_USER_NOTIF),
            BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_ALLOW),
    };
    struct sock_fprog prog;
    prog.len = (unsigned short) (sizeof(filter) / sizeof(filter[0]));
    prog.filter = filter;
    return (int) syscall(__NR_seccomp, SECCOMP_SET_MODE_FILTER,
                         SECCOMP_FILTER_FLAG_NEW_LISTENER, &prog);
}

static void test_seccomp(rep *r) {
    int sv[2];
    if (socketpair(AF_UNIX, SOCK_STREAM, 0, sv) != 0) {
        rep_add(r, "[test] seccomp_notify=FAIL socketpair_errno=%d\n", errno);
        return;
    }

    pid_t pid = fork();
    if (pid < 0) {
        close(sv[0]);
        close(sv[1]);
        rep_add(r, "[test] seccomp_notify=FAIL fork_errno=%d\n", errno);
        return;
    }

    if (pid == 0) {
        close(sv[0]);
        // 关键：没有 no_new_privs 时 seccomp(SET_MODE_FILTER) 返回 EACCES
        int nnp = prctl(PR_SET_NO_NEW_PRIVS, 1, 0, 0, 0);
        if (nnp != 0) {
            int ne = errno;
            ssize_t w0 = write(sv[1], &ne, sizeof(ne));
            (void) w0;
            _exit(125);
        }
        int fd = install_notify_filter();
        int err = fd < 0 ? errno : 0;

        struct msghdr msg;
        memset(&msg, 0, sizeof(msg));
        char cbuf[CMSG_SPACE(sizeof(int))];
        char data[8];
        memcpy(data, &err, sizeof(err));
        struct iovec io = {.iov_base = data, .iov_len = sizeof(data)};
        msg.msg_iov = &io;
        msg.msg_iovlen = 1;
        if (fd >= 0) {
            memset(cbuf, 0, sizeof(cbuf));
            msg.msg_control = cbuf;
            msg.msg_controllen = sizeof(cbuf);
            struct cmsghdr *cm = CMSG_FIRSTHDR(&msg);
            cm->cmsg_level = SOL_SOCKET;
            cm->cmsg_type = SCM_RIGHTS;
            cm->cmsg_len = CMSG_LEN(sizeof(int));
            memcpy(CMSG_DATA(cm), &fd, sizeof(int));
        }
        ssize_t s = sendmsg(sv[1], &msg, 0);
        (void) s;

        char *argv[] = {(char *) "/system/bin/sh", (char *) "-c",
                        (char *) "cat /proc/version > /dev/null; echo SEED", NULL};
        execv(argv[0], argv);
        _exit(127);
    }

    close(sv[1]);
    struct msghdr msg;
    memset(&msg, 0, sizeof(msg));
    char cbuf[CMSG_SPACE(sizeof(int))];
    char data[8];
    memset(data, 0, sizeof(data));
    struct iovec io = {.iov_base = data, .iov_len = sizeof(data)};
    msg.msg_iov = &io;
    msg.msg_iovlen = 1;
    msg.msg_control = cbuf;
    msg.msg_controllen = sizeof(cbuf);

    int listen_fd = -1;
    int child_err = 0;
    ssize_t n = recvmsg(sv[0], &msg, 0);
    if (n > 0) {
        memcpy(&child_err, data, sizeof(int));
        for (struct cmsghdr *cm = CMSG_FIRSTHDR(&msg); cm; cm = CMSG_NXTHDR(&msg, cm)) {
            if (cm->cmsg_level == SOL_SOCKET && cm->cmsg_type == SCM_RIGHTS) {
                memcpy(&listen_fd, CMSG_DATA(cm), sizeof(int));
            }
        }
    }
    close(sv[0]);

    if (listen_fd < 0) {
        rep_add(r, "[test] seccomp_notify=FAIL install_errno=%d\n", child_err);
        int st = 0;
        waitpid(pid, &st, 0);
        return;
    }

    int notifs = 0;
    char sample[256];
    sample[0] = '\0';
    int done = 0;

    while (!done) {
        struct pollfd p = {.fd = listen_fd, .events = POLLIN};
        int pr = poll(&p, 1, 300);
        if (pr == 0) {
            int st = 0;
            pid_t w = waitpid(pid, &st, WNOHANG);
            if (w == pid) done = 1;
            continue;
        }
        if (pr < 0) break;

        struct seccomp_notif req;
        memset(&req, 0, sizeof(req));
        if (ioctl(listen_fd, SECCOMP_IOCTL_NOTIF_RECV, &req) != 0) break;

        notifs++;
        if (notifs <= 2) {
            unsigned long long ptr = req.data.args[1];
            struct iovec li = {.iov_base = sample, .iov_len = sizeof(sample) - 1};
            struct iovec ri = {.iov_base = (void *) (uintptr_t) ptr,
                               .iov_len = sizeof(sample) - 1};
            ssize_t got = process_vm_readv((pid_t) req.pid, &li, 1, &ri, 1, 0);
            if (got > 0) {
                sample[got] = '\0';
            } else {
                snprintf(sample, sizeof(sample), "readv_errno=%d", errno);
            }
        }

        struct seccomp_notif_resp resp;
        memset(&resp, 0, sizeof(resp));
        resp.id = req.id;
        resp.flags = SECCOMP_USER_NOTIF_FLAG_CONTINUE;
        ioctl(listen_fd, SECCOMP_IOCTL_NOTIF_SEND, &resp);

        if (notifs > 5000) break;
    }

    close(listen_fd);
    int st = 0;
    waitpid(pid, &st, 0);

    rep_add(r, "[test] seccomp_notify=%s notifs=%d sample=%s\n",
            notifs > 0 ? "OK" : "FAIL", notifs, sample[0] ? sample : "none");
    if (notifs > 0) g_seccomp_ok = 1;
}

/* ---------------- 路线 C：ptrace ---------------- */

static void test_ptrace(rep *r) {
    pid_t pid = fork();
    if (pid < 0) {
        rep_add(r, "[test] ptrace=FAIL fork_errno=%d\n", errno);
        return;
    }
    if (pid == 0) {
        if (ptrace(PTRACE_TRACEME, 0, 0, 0) != 0) _exit(126);
        raise(SIGSTOP);
        _exit(42);
    }

    int st = 0;
    if (waitpid(pid, &st, __WALL | __WNOTHREAD) < 0) {
        rep_add(r, "[test] ptrace=FAIL wait_errno=%d\n", errno);
        return;
    }
    if (ptrace(PTRACE_SETOPTIONS, pid, 0, (void *) PTRACE_O_TRACEEXIT) != 0) {
        rep_add(r, "[test] ptrace=FAIL setopt_errno=%d\n", errno);
        kill(pid, SIGKILL);
        waitpid(pid, &st, 0);
        return;
    }
    if (ptrace(PTRACE_CONT, pid, 0, 0) != 0) {
        rep_add(r, "[test] ptrace=FAIL cont_errno=%d\n", errno);
        kill(pid, SIGKILL);
        waitpid(pid, &st, 0);
        return;
    }

    // 组停（group-stop）会被重复上报，必须一直等到真正退出
    for (int i = 0; i < 16; i++) {
        if (waitpid(pid, &st, 0) < 0) break;
        if (WIFEXITED(st) || WIFSIGNALED(st)) break;
        ptrace(PTRACE_CONT, pid, 0, 0);
    }

    int ok = WIFEXITED(st) && WEXITSTATUS(st) == 42;
    rep_add(r, "[test] ptrace=%s exit=%d\n", ok ? "OK" : "FAIL",
            WIFEXITED(st) ? WEXITSTATUS(st) : -1);
    if (ok) g_ptrace_ok = 1;
}

/* ---------------- fork/exec 速度 ---------------- */

static long now_ms(void) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (long) ts.tv_sec * 1000L + ts.tv_nsec / 1000000L;
}

static void test_fork_speed(rep *r) {
    long t0 = now_ms();
    int ok = 0;
    for (int i = 0; i < 20; i++) {
        int code = -1;
        if (run_exec("/system/bin/sh", "true", &code) == 0 && code == 0) ok++;
    }
    rep_add(r, "[test] fork_exec_20=%ldms ok=%d/20\n", now_ms() - t0, ok);
}

/* ---------------- 诊断：ptrace 追踪 guest 的 syscall ---------------- */

#include <asm/ptrace.h>

static const char *nr_name(long nr) {
    switch (nr) {
        case 43: return "statfs";
        case 48: return "faccessat";
        case 49: return "chdir";
        case 56: return "openat";
        case 57: return "close";
        case 61: return "getdents64";
        case 62: return "lseek";
        case 63: return "read";
        case 64: return "write";
        case 65: return "readv";
        case 66: return "writev";
        case 67: return "pread64";
        case 78: return "readlinkat";
        case 79: return "newfstatat";
        case 80: return "fstat";
        case 89: return "readlinkat?";
        case 93: return "exit";
        case 94: return "exit_group";
        case 96: return "set_tid_address";
        case 98: return "futex";
        case 99: return "set_robust_list";
        case 101: return "nanosleep";
        case 113: return "clock_gettime";
        case 117: return "ptrace";
        case 129: return "kill";
        case 130: return "tkill";
        case 131: return "tgkill";
        case 134: return "rt_sigaction";
        case 135: return "rt_sigprocmask";
        case 152: return "setpriority";
        case 52: return "fchmod";
        case 53: return "fchmodat";
        case 54: return "fchownat";
        case 55: return "fchown";
        case 91: return "capset";
        case 144: return "setgid";
        case 146: return "setuid";
        case 147: return "setresuid";
        case 149: return "setresgid";
        case 159: return "setgroups";
        case 160: return "uname";
        case 163: return "getrlimit";
        case 167: return "prctl";
        case 172: return "getpid";
        case 174: return "getuid";
        case 175: return "geteuid";
        case 176: return "getgid";
        case 177: return "getegid";
        case 178: return "gettid";
        case 214: return "brk";
        case 215: return "munmap";
        case 216: return "mremap";
        case 220: return "clone";
        case 221: return "execve";
        case 222: return "mmap";
        case 226: return "mprotect";
        case 233: return "madvise";
        case 260: return "wait4";
        case 261: return "prlimit64";
        case 276: return "renameat2";
        case 278: return "getrandom";
        case 281: return "execveat";
        case 291: return "statx";
        case 293: return "rseq";
        default: return "?";
    }
}

#define RING 24

static void diag_guest(rep *r, const char *files) {
    char ld[512], libpath[1300], prog[600], cwd[512];
    snprintf(ld, sizeof ld, "%s/rootfs/lib/ld-linux-aarch64.so.1", files);
    snprintf(libpath, sizeof libpath, "%s/rootfs/usr/lib/aarch64-linux-gnu:%s/rootfs/lib/aarch64-linux-gnu",
             files, files);
    snprintf(prog, sizeof prog, "%s/rootfs/usr/bin/cat", files);
    snprintf(cwd, sizeof cwd, "%s/rootfs", files);

    char *argv[] = {ld, "--library-path", libpath, prog, "etc/os-release", NULL};
    char *envp[] = {"PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
                    "HOME=/root", "TERM=dumb", NULL};

    pid_t pid = fork();
    if (pid == 0) {
        if (chdir(cwd) != 0) _exit(125);
        if (ptrace(PTRACE_TRACEME, 0, 0, 0) != 0) _exit(126);
        raise(SIGSTOP);
        execve(argv[0], argv, envp);
        _exit(127);
    }
    if (pid < 0) {
        rep_add(r, "[diag] fork_fail errno=%d\n", errno);
        return;
    }

    int st = 0;
    if (waitpid(pid, &st, __WALL | __WNOTHREAD) < 0) {
        rep_add(r, "[diag] wait_fail errno=%d\n", errno);
        return;
    }
    if (ptrace(PTRACE_SETOPTIONS, pid, 0,
               (void *) (PTRACE_O_TRACESYSGOOD | PTRACE_O_EXITKILL)) != 0) {
        rep_add(r, "[diag] setopt_fail errno=%d\n", errno);
        kill(pid, SIGKILL);
        waitpid(pid, &st, 0);
        return;
    }
    ptrace(PTRACE_SYSCALL, pid, 0, 0);

    long ring[RING];
    int n = 0, enter = 1, sigs = 0, steps = 0;
    const char *lastsig = "-";

    for (steps = 0; steps < 20000; steps++) {
        long wr;
        do {
            wr = waitpid(pid, &st, 0);
        } while (wr < 0 && errno == EINTR);
        if (wr < 0) {
            rep_add(r, "[diag] waitpid_err=%d at_step=%d\n", errno, steps);
            break;
        }
        if (WIFEXITED(st) || WIFSIGNALED(st)) break;

        int sig = WSTOPSIG(st);
        if (sig == (SIGTRAP | 0x80)) {
            struct user_pt_regs regs;
            struct iovec io = {&regs, sizeof(regs)};
            if (ptrace(PTRACE_GETREGSET, pid, (void *) 1 /*NT_PRSTATUS*/, &io) == 0 && enter) {
                if (n < RING) ring[n++] = (long) regs.regs[8];
            }
            enter = !enter;
            ptrace(PTRACE_SYSCALL, pid, 0, 0);
        } else if (sig == SIGSYS) {
            sigs++;
            lastsig = "SIGSYS";
            struct user_pt_regs r2;
            struct iovec io2 = {&r2, sizeof(r2)};
            long snr = -1;
            if (ptrace(PTRACE_GETREGSET, pid, (void *) 1, &io2) == 0) snr = (long) r2.regs[8];
            siginfo_t si;
            memset(&si, 0, sizeof si);
            long si_sys = -1;
            if (ptrace(PTRACE_GETSIGINFO, pid, 0, &si) == 0) si_sys = (long) si.si_syscall;
            rep_add(r, "[diag] SIGSYS reg_x8=%ld/%s si_syscall=%ld/%s\n",
                    snr, nr_name(snr), si_sys, nr_name(si_sys));
            ptrace(PTRACE_CONT, pid, 0, (void *) (long) SIGSYS);
            long wr2;
            do {
                wr2 = waitpid(pid, &st, 0);
            } while (wr2 < 0 && errno == EINTR);
            break;
        } else if (sig == SIGTRAP) {
            ptrace(PTRACE_SYSCALL, pid, 0, 0);
        } else {
            ptrace(PTRACE_SYSCALL, pid, 0, 0); /* 抑制其它信号，继续走 */
        }
    }

    if (WIFSIGNALED(st)) {
        rep_add(r, "[diag] killed_by_sig=%d(%s) sigs=%d steps=%d\n",
                WTERMSIG(st),
                WTERMSIG(st) == SIGSYS ? "SIGSYS" : (WTERMSIG(st) == SIGSEGV ? "SIGSEGV" :
                (WTERMSIG(st) == SIGILL ? "SIGILL" : lastsig)),
                sigs, steps);
    } else if (WIFEXITED(st)) {
        rep_add(r, "[diag] exited=%d steps=%d\n", WEXITSTATUS(st), steps);
    } else {
        kill(pid, SIGKILL);
        waitpid(pid, &st, 0);
        rep_add(r, "[diag] stopped_unknown steps=%d\n", steps);
    }

    rep_add(r, "[diag] tail_syscalls(%d):", n);
    for (int i = 0; i < n; i++) rep_add(r, " %ld/%s", ring[i], nr_name(ring[i]));
    rep_add(r, "\n");
}

/* ---------------- 会话上下文（0.8.0：最多两个会话并行） ----------------
   监督器原来是单例，状态全放在全局变量里，于是同一时刻只能跑一条命令。
   并行的前提是把「属于一次执行」的状态收进会话槽：路径根、xstat 模拟缓冲、
   pty 主端、当前 pid 与取消标志。每个会话跑在自己的 Java 工作线程上，
   g_sid 是线程本地变量，宏把老名字映射进槽里——几十处调用点一行都不用改。
   tracee 表体积大（每个 ~4KB），单独放 g_tabs[MAX_SESS][MAXT]。 */
#define MAX_SESS 4   /* 0/1 = 任务队列两路并行，2 = 终端（pty），3 = 界面内部查询（环境页刷新） */

struct sess_ctx {
    char root[600];
    char root_real[4200]; /* realpath 版：/proc/<pid>/cwd 给的是物理路径，比对要用它 */
    unsigned long scratch;
    int tr_ok, tr_fail, tr_shown, dbg;
    int use_pty;
    int pty_master;
    volatile pid_t run_pid;
    volatile int cancel;
    /* 本会话当前 tracee 快照：取消时要连 bash 的子孙一起收掉。
       交互 bash 开了 job control，前台作业自成进程组，kill(-bash) 收不到它，
       所以 nativeKill 还要按这张表逐个 SIGKILL。长度必须与 MAXT 一致。 */
    volatile pid_t tpid[64];
    volatile int tcnt;
};

static struct sess_ctx g_sess[MAX_SESS];
static __thread int g_sid = 0;

#define g_root      (g_sess[g_sid].root)
#define g_root_real (g_sess[g_sid].root_real)
#define g_scratch   (g_sess[g_sid].scratch)
#define g_tr_ok     (g_sess[g_sid].tr_ok)
#define g_tr_fail   (g_sess[g_sid].tr_fail)
#define g_tr_shown  (g_sess[g_sid].tr_shown)
#define g_dbg       (g_sess[g_sid].dbg)

/* rootfs 物理路径（/data/user/0 常是指向 /data/data 的软链，直接比字符串会不匹配） */
static void ensure_root_real(void) {
    if (g_root_real[0]) return;
    char tmp[4200];
    if (!realpath(g_root, tmp)) snprintf(g_root_real, sizeof g_root_real, "%s", g_root);
    else snprintf(g_root_real, sizeof g_root_real, "%s", tmp);
}
/* 诊断噪声开关：探针模式 1（打印路径翻译样本），UI 调用置 0 只留命令自身的输出 */
static int g_verbose = 1;
/* Android 8/9 的 4.4 内核：seccomp 用 ERRNO 拦下的 syscall 只给入口停点、不给出口停点，
   不主动绕开会把后面所有 syscall 的 entry/exit 相位带偏，路径翻译整体失效。 */
static int g_oldkernel = 0;

/* 深度诊断：files/trace 或 files/trace2 存在时打开。
   1 = 只记失败路径与 exec（服务长期跑也能开，量很小）；2 = 每条 syscall 进出都记。
   诊断写 files/diag.log，跟任务输出分开，任务结束了服务还在跑也照样能查。 */
static int g_trace = 0;

/* 诊断行单独写这个 fd（files/diag.log），不走 rep。
   rep 里的内容只回给 JNI 调用方，UI 读的是文件，混在一起会看不到。 */
static int g_diag_fd = -1;

static void diag_line(const char *fmt, ...) {
    if (g_diag_fd < 0) return;
    char b[2200];
    va_list ap;
    va_start(ap, fmt);
    int n = vsnprintf(b, sizeof b, fmt, ap);
    va_end(ap);
    if (n > 0) {
        ssize_t ign = write(g_diag_fd, b, (size_t) n);
        (void) ign;
    }
}

static int get_regs(pid_t pid, struct user_pt_regs *rg) {
    struct iovec io = {rg, sizeof(*rg)};
    return ptrace(PTRACE_GETREGSET, pid, (void *) 1, &io);
}

static int set_regs(pid_t pid, struct user_pt_regs *rg) {
    struct iovec io = {rg, sizeof(*rg)};
    return ptrace(PTRACE_SETREGSET, pid, (void *) 1, &io);
}

/* arm64 的 4.4 内核里 syscall 分发用的是 pt_regs.syscallno，单改 regs[8] 改不动
   真正要执行的调用（实测 Android 9：faccessat2/439 改了仍照旧被拦）。
   NT_ARM_SYSTEM_CALL（0x404）是内核暴露的 syscallno 读写口。 */
#ifndef NT_ARM_SYSTEM_CALL
#define NT_ARM_SYSTEM_CALL 0x404
#endif
static int set_sysno(pid_t pid, struct user_pt_regs *rg, long nr) {
    rg->regs[8] = (unsigned long) nr;
    set_regs(pid, rg);
    int v = (int) nr;
    struct iovec io = {&v, sizeof v};
    return ptrace(PTRACE_SETREGSET, pid, (void *) NT_ARM_SYSTEM_CALL, &io);
}
static long get_sysno(pid_t pid) {
    int v = -1;
    struct iovec io = {&v, sizeof v};
    if (ptrace(PTRACE_GETREGSET, pid, (void *) NT_ARM_SYSTEM_CALL, &io) != 0) return -1;
    return (long) v;
}

static int read_tracee(pid_t pid, unsigned long addr, char *buf, size_t cap) {
    if (!addr) return -1;
    size_t off = 0;
    while (off + 1 < cap) {
        size_t want = cap - 1 - off;
        if (want > 256) want = 256;
        struct iovec li = {buf + off, want};
        struct iovec ri = {(void *) (addr + off), want};
        ssize_t n = process_vm_readv(pid, &li, 1, &ri, 1, 0);
        if (n <= 0) return -1;
        for (ssize_t i = 0; i < n; i++)
            if (buf[off + i] == '\0') return 0;
        off += (size_t) n;
    }
    buf[cap - 1] = '\0';
    return 0;
}

static int is_pfx(const char *s, const char *p) {
    size_t n = strlen(p);
    return s && !strncmp(s, p, n) && (s[n] == '\0' || s[n] == '/');
}

/* 返回 1 表示需要改写 */
static int translate_path(const char *in, char *out, size_t cap) {
    if (!in || in[0] != '/') return 0;
    if (!strcmp(in, "/")) {
        snprintf(out, cap, "%s/", g_root);
        return 1;
    }
    if (is_pfx(in, "/proc") || is_pfx(in, "/sys") || is_pfx(in, "/dev")) return 0;
    /* /proc/self/exe 等内核返回的是物理路径（/data/data/…），而 g_root 可能走
       /data/user/0/… 软链；两种前缀都算 rootfs 内，别再加一层 rootfs 前缀。
       .NET hostfxr / CoreCLR 初始化会读 /proc/self/exe 定位当前可执行文件，
       漏掉这里会报 "Failed to resolve full path of the current executable []"。 */
    ensure_root_real();
    if (is_pfx(in, g_root)) return 0;
    if (g_root_real[0] && is_pfx(in, g_root_real)) return 0;
    snprintf(out, cap, "%s%s", g_root, in);
    return 1;
}

static int write_scratch(pid_t pid, const char *s, size_t n) {
    struct iovec li = {(void *) s, n};
    struct iovec ri = {(void *) g_scratch, n};
    return process_vm_writev(pid, &li, 1, &ri, 1, 0) == (ssize_t) n ? 0 : -1;
}

/* 把字符串写到 tracee 的栈上（sp 以下为该帧未使用区域），返回写入地址 */
static int write_guest_string(pid_t pid, unsigned long sp, const char *s, size_t n, unsigned long *out) {
    /* 注意：AArch64 有 128 字节红区（red zone），sp 以下 128 字节是叶子函数的私有暂存区，
       从 sp-64 开始写会踩坏它（表现为 glibc 的 stack smashing detected），必须从 192 起跳 */
    static const int offs[] = {192, 256, 384, 512, 768, 1024, 1536, 2048, 3072, 4096, 6144, 8192};
    for (size_t i = 0; i < sizeof(offs) / sizeof(offs[0]); i++) {
        if (sp <= (unsigned long) offs[i]) continue;
        unsigned long addr = (sp - (unsigned long) offs[i]) & ~15UL;
        struct iovec li = {(void *) s, n};
        struct iovec ri = {(void *) addr, n};
        if (process_vm_writev(pid, &li, 1, &ri, 1, 0) == (ssize_t) n) {
            *out = addr;
            return 0;
        }
    }
    return -1;
}

static int wr_mem(pid_t pid, unsigned long addr, const void *s, size_t n) {
    struct iovec li = {(void *) s, n};
    struct iovec ri = {(void *) addr, n};
    return process_vm_writev(pid, &li, 1, &ri, 1, 0) == (ssize_t) n ? 0 : -1;
}

/* 读 ELF 头判断是否动态链接（有 PT_INTERP）。静态二进制不能交给 ld.so 跑 */
static int elf_needs_loader(const char *file) {
    int fd = open(file, O_RDONLY);
    if (fd < 0) return -1;
    unsigned char eh[64];
    ssize_t n = read(fd, eh, sizeof eh);
    if (n != (ssize_t) sizeof eh || eh[0] != 0x7f || eh[1] != 'E' || eh[2] != 'L' || eh[3] != 'F') {
        close(fd);
        return -1;
    }
    int is64 = eh[4] == 2;
    unsigned long phoff = is64 ? (unsigned long) (*(unsigned int *) &eh[32] |
                                                 ((unsigned long) (*(unsigned int *) &eh[36]) << 32))
                               : (unsigned long) (*(unsigned int *) &eh[28]);
    int phentsize = is64 ? (eh[54] | (eh[55] << 8)) : (eh[42] | (eh[43] << 8));
    int phnum = is64 ? (eh[56] | (eh[57] << 8)) : (eh[44] | (eh[45] << 8));
    if (phentsize <= 0 || phnum <= 0 || phnum > 64) {
        close(fd);
        return -1;
    }
    unsigned char ph[64 * 64];
    if (lseek(fd, (off_t) phoff, SEEK_SET) < 0) {
        close(fd);
        return -1;
    }
    ssize_t pn = read(fd, ph, (size_t) phentsize * (size_t) phnum);
    close(fd);
    if (pn <= 0) return -1;
    for (int i = 0; i < phnum; i++) {
        unsigned int type = *(unsigned int *) &ph[i * phentsize];
        if (type == 3) return 1; /* PT_INTERP */
    }
    return 0; /* 静态 */
}

/* 读脚本首行的 shebang：#! /bin/sh -e  ->  interp=/bin/sh, arg=-e */
static int read_shebang(const char *prog, char *interp, size_t icap, char *arg, size_t acap) {
    int fd = open(prog, O_RDONLY);
    if (fd < 0) return 0;
    char buf[600];
    ssize_t n = read(fd, buf, sizeof buf - 1);
    close(fd);
    if (n < 3) return 0;
    buf[n] = '\0';
    if (buf[0] != '#' || buf[1] != '!') return 0;

    char *p = buf + 2;
    while (*p == ' ' || *p == '\t') p++;
    char *e = p;
    while (*e && *e != '\n' && *e != '\r' && *e != ' ' && *e != '\t') e++;
    size_t len = (size_t) (e - p);
    if (len == 0 || len >= icap) return 0;
    memcpy(interp, p, len);
    interp[len] = '\0';

    arg[0] = '\0';
    char *q = e;
    while (*q == ' ' || *q == '\t') q++;
    char *e2 = q;
    while (*e2 && *e2 != '\n' && *e2 != '\r') e2++;
    size_t len2 = (size_t) (e2 - q);
    while (len2 > 0 && (q[len2 - 1] == ' ' || q[len2 - 1] == '\t')) len2--;
    if (len2 > 0 && len2 < acap) {
        memcpy(arg, q, len2);
        arg[len2] = '\0';
    }
    return 1;
}

/* 在 guest 的常见 PATH 目录里找一个可执行程序，返回它“在 guest 里”的绝对路径 */
static int find_guest_prog(const char *name, char *out, size_t cap) {
    static const char *dirs[] = {"/usr/local/sbin", "/usr/local/bin", "/usr/sbin",
                                 "/usr/bin", "/sbin", "/bin", NULL};
    char cand[2200];
    for (int i = 0; dirs[i]; i++) {
        snprintf(cand, sizeof cand, "%s%s/%s", g_root, dirs[i], name);
        if (access(cand, X_OK) == 0) {
            snprintf(out, cap, "%s/%s", dirs[i], name);
            return 1;
        }
    }
    return 0;
}

/* execve("git-upload-pack") 这种裸名字：内核不做 PATH 搜索（那是 libc 的事），
   git 的 run-command 却直接把 argv[0] 交给 execve。以前我们把它当「相对 cwd 的路径」
   拼成 <cwd>/git-upload-pack，必然 ENOENT —— Gitea 建仓库就死在这
   （git-upload-pack: Permission denied / inaccessible or not found）。
   这里按 tracee 自己的 PATH 在 guest 里找一遍，找到就用它的绝对路径走改写。 */
static int find_in_tracee_path(pid_t pid, const char *name, char *out, size_t cap) {
    char penv[1400] = "";
    char envf[64];
    snprintf(envf, sizeof envf, "/proc/%d/environ", (int) pid);
    int fd = open(envf, O_RDONLY);
    if (fd >= 0) {
        char buf[16000];
        ssize_t n = read(fd, buf, sizeof buf - 1);
        close(fd);
        if (n > 0) {
            buf[n] = '\0';
            for (ssize_t i = 0; i < n;) {
                const char *kv = buf + i;
                size_t L = strlen(kv);
                if (strncmp(kv, "PATH=", 5) == 0) {
                    snprintf(penv, sizeof penv, "%s", kv + 5);
                    break;
                }
                i += (ssize_t) L + 1;
            }
        }
    }
    if (!penv[0]) {
        /* 没有 PATH 时按 Linux 的默认值来 */
        snprintf(penv, sizeof penv, "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin");
    }
    const char *s = penv;
    while (*s) {
        const char *e = strchr(s, ':');
        size_t dlen = e ? (size_t) (e - s) : strlen(s);
        if (dlen > 0 && dlen < 900) {
            char cand[1200], host[2400];
            snprintf(cand, sizeof cand, "%.*s/%s", (int) dlen, s, name);
            snprintf(host, sizeof host, "%s%s", g_root, cand);
            if (access(host, X_OK) == 0) {
                snprintf(out, cap, "%s", cand);
                return 1;
            }
        }
        if (!e) break;
        s = e + 1;
    }
    return 0;
}

/* 本线程最近一次改写后的 execve 目标（guest 路径），执行失败时打进诊断 */
static __thread char g_lep[700];

/* 把 execve("/usr/bin/ls") 改写成 ld.so --library-path ... --argv0 /usr/bin/ls <rootfs>/usr/bin/ls ... */
static int rewrite_exec(pid_t pid, struct user_pt_regs *rg, rep *r, int idx) {
    char path[1536];
    if (read_tracee(pid, rg->regs[0], path, sizeof path) != 0) return 0;
    /* 裸名字（不含 '/'）：按 tracee 的 PATH 搜一遍，等价于 libc execvp 的行为 */
    if (!strchr(path, '/')) {
        char found[1200];
        if (!find_in_tracee_path(pid, path, found, sizeof found)) {
            if (g_verbose && g_tr_shown < 10) {
                g_tr_shown++;
                rep_add(r, "[exec] 裸名字 %s 在 guest PATH 里没找到\n", path);
            }
            return 0;
        }
        if (g_verbose && g_tr_shown < 10) {
            g_tr_shown++;
            rep_add(r, "[exec] 裸名字 %s -> %s\n", path, found);
        }
        snprintf(path, sizeof path, "%s", found);
    }
    /* 相对路径（./configure、./x.sh）：用 tracee 的 cwd 补成 guest 绝对路径，
       否则内核会按宿主 cwd 找文件，必然 not found */
    if (path[0] != '/') {
        while (path[0] == '.' && path[1] == '/') memmove(path, path + 2, strlen(path + 2) + 1);
        if (!path[0]) return 0;
        char lnk[64], real[2200];
        snprintf(lnk, sizeof lnk, "/proc/%d/cwd", (int) pid);
        ssize_t n = readlink(lnk, real, sizeof real - 1);
        if (n <= 0) return 0;
        real[n] = '\0';
        ensure_root_real();
        /* cwd 可能是 /data/data/… 也可能是 /data/user/0/…（同一目录的两个名字），
           两种前缀都认，不然 hook 里的 ./hooks/xxx 会被当成「不归我管」放过去 */
        const char *rroot = NULL;
        if (is_pfx(real, g_root)) rroot = g_root;
        else if (g_root_real[0] && is_pfx(real, g_root_real)) rroot = g_root_real;
        if (!rroot) return 0;
        char abs[2000];
        snprintf(abs, sizeof abs, "%s/%s", real + strlen(rroot), path);
        snprintf(path, sizeof path, "%s", abs);
    }
    /* 目标已经是 rootfs 的宿主路径（git 的 hook 用 $(dirname $0)/.. 会拼出
       /data/user/0/…/rootfs/opt/… 这种）：前缀剥掉、回到 guest 视角，照样走下面的改写。
       以前这里直接 return 0，脚本的 shebang 就被 Android 内核按宿主根解析，
       报 "cannot execute: required file not found"——Gitea 的 pre-receive 就栽在这。 */
    ensure_root_real();
    if (g_root_real[0] && is_pfx(path, g_root_real)) {
        const char *rest = path + strlen(g_root_real);
        char t[1536];
        snprintf(t, sizeof t, "%s", rest[0] ? rest : "/");
        snprintf(path, sizeof path, "%s", t);
    } else if (is_pfx(path, g_root)) {
        const char *rest = path + strlen(g_root);
        char t[1536];
        snprintf(t, sizeof t, "%s", rest[0] ? rest : "/");
        snprintf(path, sizeof path, "%s", t);
    }

    snprintf(g_lep, sizeof g_lep, "%s", path);
    if (g_trace) diag_line("[exec] %s\n", path);
    char prog[2200], ld[700], libpath[1600];
    snprintf(prog, sizeof prog, "%s%s", g_root, path);
    snprintf(ld, sizeof ld, "%s/lib/ld-linux-aarch64.so.1", g_root);
    snprintf(libpath, sizeof libpath, "%s/usr/lib/aarch64-linux-gnu:%s/lib/aarch64-linux-gnu",
             g_root, g_root);

    /* shebang 是内核按宿主根解析的，必须自己拆：#! /bin/sh 会被解析到 Android 的 /system/bin/sh */
    char sb_interp[600] = "", sb_arg[600] = "";
    int is_script = read_shebang(prog, sb_interp, sizeof sb_interp, sb_arg, sizeof sb_arg);

    char run_host[2200], a0_str[1200], script_host[2200] = "";
    if (is_script) {
        /* #!/usr/bin/env python3 → 自己去 guest 的 PATH 里把 python3 找出来，
           等价于 env 的效果；留 env 去跑会继承宿主 PATH，找不到 guest 程序 */
        if (strncmp(sb_interp, "/usr/bin/env", 12) == 0 || strcmp(sb_interp, "/bin/env") == 0) {
            char want[600] = "", rest[600] = "";
            const char *s = sb_arg;
            while (*s == ' ' || *s == '\t') s++;
            const char *t = s;
            while (*t && *t != ' ' && *t != '\t') t++;
            size_t L = (size_t) (t - s);
            if (L == 0 || L >= sizeof want) return 0;
            memcpy(want, s, L);
            want[L] = '\0';
            while (*t == ' ' || *t == '\t') t++;
            snprintf(rest, sizeof rest, "%s", t);

            char found[600] = "";
            if (want[0] == '/') {
                char h[2200];
                snprintf(h, sizeof h, "%s%s", g_root, want);
                if (access(h, X_OK) != 0) return 0;
                snprintf(found, sizeof found, "%s", want);
            } else if (!find_guest_prog(want, found, sizeof found)) {
                return 0;
            }
            snprintf(sb_interp, sizeof sb_interp, "%s", found);
            snprintf(sb_arg, sizeof sb_arg, "%s", rest);
        }
        if (sb_interp[0] != '/') return 0;
        snprintf(run_host, sizeof run_host, "%s%s", g_root, sb_interp);
        snprintf(a0_str, sizeof a0_str, "%s", sb_interp);
        snprintf(script_host, sizeof script_host, "%s", prog);
    } else {
        snprintf(run_host, sizeof run_host, "%s", prog);
        snprintf(a0_str, sizeof a0_str, "%s", path);
    }

    /* 静态二进制（无 PT_INTERP）：直接按宿主路径执行，内核不再需要 loader */
    int needs_ld = elf_needs_loader(run_host);
    if (needs_ld <= 0) {
        if (is_script) {
            /* 解释器是静态二进制（busybox、musl 静态 sh 之类）：没有 loader 可劫持，
               但内核按宿主根解析 shebang 一样会失败。直接自己拼 argv 去 exec 解释器：
               argv = [解释器 guest 路径, 可选 shebang 参数, 脚本宿主路径, 原参数...] */
            unsigned long sav[64];
            int ac = 0;
            for (int i = 0; i < 64; i++) {
                unsigned long v = 0;
                struct iovec li = {&v, 8};
                struct iovec ri = {(void *) (rg->regs[1] + (unsigned long) i * 8), 8};
                if (process_vm_readv(pid, &li, 1, &ri, 1, 0) != 8 || !v) break;
                sav[ac++] = v;
            }
            const char *ss[4];
            int ns2 = 0;
            ss[ns2++] = a0_str;        /* argv[0] = 解释器路径（guest 视角） */
            if (sb_arg[0]) ss[ns2++] = sb_arg;
            ss[ns2++] = script_host;   /* 解释器要打开的脚本，给宿主路径 */
            int prog_idx = ns2;        /* 解释器宿主路径也放进同一块字符串区，
                                          单独 write_guest_string 会和 argv 数组互相覆盖 */
            ss[ns2++] = run_host;
            size_t extra2 = (size_t) (ac > 1 ? ac - 1 : 0);
            size_t strsz2 = 0;
            for (int i = 0; i < ns2; i++) strsz2 += strlen(ss[i]) + 1;
            size_t arrsz2 = (ns2 + extra2 + 1) * 8;
            unsigned long sp2 = (unsigned long) rg->regs[31];
            if (sp2 < strsz2 + arrsz2 + 1024) return 0;
            unsigned long base2 = (sp2 - (strsz2 + arrsz2 + 64)) & ~15UL;
            unsigned long q = base2, saddr[4];
            for (int i = 0; i < ns2; i++) {
                saddr[i] = q;
                if (wr_mem(pid, q, ss[i], strlen(ss[i]) + 1) != 0) return 0;
                q += strlen(ss[i]) + 1;
            }
            q = (q + 7) & ~7UL;
            unsigned long arr2[72];
            size_t k2 = 0;
            for (int i = 0; i < prog_idx; i++) arr2[k2++] = saddr[i];
            for (size_t i = 0; i < extra2; i++) arr2[k2++] = sav[i + 1];
            arr2[k2++] = 0;
            if (wr_mem(pid, q, arr2, k2 * 8) != 0) return 0;
            rg->regs[0] = saddr[prog_idx];
            rg->regs[1] = q;
            set_regs(pid, rg);
            if (g_verbose && g_tr_shown < 10) {
                g_tr_shown++;
                rep_add(r, "[exec] %s -> 静态解释器 shebang %s\n", path, run_host);
            }
            return 1;
        }
        unsigned long addr = 0;
        if (write_guest_string(pid, (unsigned long) rg->regs[31], prog, strlen(prog) + 1, &addr) != 0)
            return 0;
        rg->regs[0] = addr;
        set_regs(pid, rg);
        if (g_verbose && g_tr_shown < 10) {
            g_tr_shown++;
            rep_add(r, "[exec] %s -> 静态直执行 %s\n", path, prog);
        }
        return 1;
    }

    unsigned long av[64];
    int argc = 0;
    for (int i = 0; i < 64; i++) {
        struct iovec li = {&av[i], 8};
        struct iovec ri = {(void *) (rg->regs[1] + (unsigned long) i * 8), 8};
        if (process_vm_readv(pid, &li, 1, &ri, 1, 0) != 8) break;
        if (!av[i]) break;
        argc++;
    }
    if (argc < 1) argc = 1;

    const char *o_lp = "--library-path";
    const char *o_a0 = "--argv0";
    size_t extra = (size_t) (argc > 1 ? argc - 1 : 0);

    /* 依次要写到 tracee 栈上的字符串 */
    const char *strs[8];
    int ns = 0;
    strs[ns++] = ld;
    strs[ns++] = o_lp;
    strs[ns++] = libpath;
    strs[ns++] = o_a0;
    strs[ns++] = a0_str;
    strs[ns++] = run_host;
    if (sb_arg[0]) strs[ns++] = sb_arg;
    if (script_host[0]) strs[ns++] = script_host;

    size_t nargs = (size_t) ns + extra;
    size_t strsz = 0;
    for (int i = 0; i < ns; i++) strsz += strlen(strs[i]) + 1;
    size_t arrsz = (nargs + 1) * 8;
    unsigned long sp = (unsigned long) rg->regs[31];
    if (sp < strsz + arrsz + 1024) return 0;
    unsigned long base = (sp - (strsz + arrsz + 64)) & ~15UL;

    unsigned long p = base;
    unsigned long addrs[8];
    for (int i = 0; i < ns; i++) {
        addrs[i] = p;
        if (wr_mem(pid, p, strs[i], strlen(strs[i]) + 1) != 0) return 0;
        p += strlen(strs[i]) + 1;
    }
    p = (p + 7) & ~7UL;
    unsigned long p_arr = p;

    unsigned long arr[72];
    size_t k = 0;
    for (int i = 0; i < ns; i++) arr[k++] = addrs[i];
    for (size_t i = 0; i < extra; i++) arr[k++] = av[i + 1];
    arr[k++] = 0;
    if (wr_mem(pid, p_arr, arr, k * 8) != 0) return 0;

    rg->regs[0] = addrs[0];
    rg->regs[1] = p_arr;
    set_regs(pid, rg);

    if (g_verbose && g_tr_shown < 10) {
        g_tr_shown++;
        if (is_script)
            rep_add(r, "[exec] %s -> shebang %s %s\n", path, sb_interp, run_host);
        else
            rep_add(r, "[exec] %s -> %s\n", path, prog);
    }
    return 1;
}
/* 需要翻译路径的 syscall 表：{nr, 参数下标1, 参数下标2}，-1 表示没有 */
static const int PATHTAB[][3] = {
        {56,  1,  -1}, /* openat(dirfd, path, ...) */
        {27,  1,  -1}, /* inotify_add_watch(fd, path, mask)：Go fsnotify 监控配置文件走这条，
                         漏了会拿 guest 路径问 Android 内核返回 ENOENT（OliveTin 等） */
        {79,  1,  -1}, /* newfstatat */
        {78,  1,  -1}, /* readlinkat */
        {48,  1,  -1}, /* faccessat */
        {281, 1,  -1}, /* execveat */
        {53,  1,  -1}, /* fchmodat */
        {54,  1,  -1}, /* fchownat */
        {88,  1,  -1}, /* utimensat */
        {34,  1,  -1}, /* mkdirat(dirfd, path, mode) */
        {35,  1,  -1}, /* unlinkat */
        {33,  1,  -1}, /* mknodat */
        {49,  0,  -1}, /* chdir(path) */
        {43,  0,  -1}, /* statfs(path) */
        {36,  0,  2},  /* symlinkat(target, newdirfd, linkpath) 两个都要 */
        {37,  1,  3},  /* linkat */
        {38,  1,  3},  /* renameat */
        {276, 1,  3},  /* renameat2 */
        {291, 1,  -1}, /* statx(dirfd, path, flags, mask, buf)：coreutils 的 ls -l / stat 走这条，
                         漏了它就会拿 guest 绝对路径去问 Android 内核，直接 ENOENT */
        {5,   0,  1},  /* setxattr(path, name, ...) */
        {6,   0,  1},  /* lsetxattr(path, name, ...) */
        {8,   0,  1},  /* getxattr(path, name, ...) */
        {9,   0,  1},  /* lgetxattr(path, name, ...) */
        {11,  0,  -1}, /* listxattr(path, ...) */
        {12,  0,  -1}, /* llistxattr(path, ...)：restic 备份读取扩展属性走这条，漏了会拿 guest 路径问内核返回 ENOENT */
        {14,  0,  1},  /* removexattr(path, name) */
        {15,  0,  1},  /* lremovexattr(path, name) */
};

/* 退出停点要把返回值改掉的 syscall（伪装 root） */
static long fake_exit_ret(long nr) {
    switch (nr) {
        case 174: /* getuid */
        case 175: /* geteuid */
        case 176: /* getgid */
        case 177: /* getegid */
            return 0;
        case 52:  /* fchmod */
        case 53:  /* fchmodat */
        case 54:  /* fchownat */
        case 55:  /* fchown */
        case 91:  /* capset */
        case 144: /* setgid */
        case 146: /* setuid */
        case 147: /* setresuid */
        case 149: /* setresgid */
        case 159: /* setgroups */
            return 0; /* 一律报成功 */
        default:
            return 1; /* 1 = 不改 */
    }
}

/* 在 sp 以下找一块能放下 need 字节的空闲栈区（跳过 128 字节红区） */
static int alloc_scratch(pid_t pid, unsigned long sp, size_t need, unsigned long *base) {
    static const size_t offs[] = {256, 512, 1024, 2048, 4096, 6144, 8192, 12288, 16384, 24576};
    for (size_t i = 0; i < sizeof(offs) / sizeof(offs[0]); i++) {
        if (offs[i] < need + 160) continue;
        if (sp <= offs[i] + 64) continue;
        unsigned long addr = (sp - offs[i]) & ~15UL;
        char probe[8] = {0};
        struct iovec li = {probe, 8};
        struct iovec ri = {(void *) addr, 8};
        if (process_vm_writev(pid, &li, 1, &ri, 1, 0) == 8) {
            *base = addr;
            return 0;
        }
    }
    return -1;
}

/* 翻译 1~2 个路径参数：两个字符串写进同一块连续栈区，避免互相覆盖 */
static int tr_multi(pid_t pid, struct user_pt_regs *rg, long nr, int a1, int a2, rep *r,
                    char *save1, char *save2) {
    char in1[1536], out1[2048];
    char in2[1536], out2[2048];
    size_t n1 = 0, n2 = 0;

    if (a1 >= 0 && read_tracee(pid, rg->regs[a1], in1, sizeof in1) == 0 &&
        translate_path(in1, out1, sizeof out1))
        n1 = strlen(out1) + 1;
    if (a2 >= 0 && read_tracee(pid, rg->regs[a2], in2, sizeof in2) == 0 &&
        translate_path(in2, out2, sizeof out2))
        n2 = strlen(out2) + 1;
    if (!n1 && !n2) return 0;

    unsigned long base = 0;
    if (alloc_scratch(pid, (unsigned long) rg->regs[31], n1 + n2 + 16, &base) != 0) {
        g_tr_fail++;
        return -1;
    }

    if (n1 && wr_mem(pid, base, out1, n1) != 0) {
        g_tr_fail++;
        return -1;
    }
    if (n2 && wr_mem(pid, base + n1, out2, n2) != 0) {
        g_tr_fail++;
        return -1;
    }
    if (n1) rg->regs[a1] = base;
    if (n2) rg->regs[a2] = base + n1;
    set_regs(pid, rg);
    g_tr_ok++;

    /* 记下翻译后的路径，供 exit 停点做 link 降级复制 */
    if (save1) {
        save1[0] = '\0';
        if (n1) snprintf(save1, 2048, "%s", out1);
    }
    if (save2) {
        save2[0] = '\0';
        if (n2) snprintf(save2, 2048, "%s", out2);
    }

    if (g_verbose && g_tr_shown < 10) {
        g_tr_shown++;
        if (n2)
            rep_add(r, "[tr] %ld/%s %s|%s -> %s|%s\n", nr, nr_name(nr), n1 ? in1 : "-",
                    a2 >= 0 ? in2 : "-", n1 ? out1 : "-", n2 ? out2 : "-");
        else
            rep_add(r, "[tr] %ld/%s %s -> %s\n", nr, nr_name(nr), in1, out1);
    }
    return 1;
}

/* ---------------- statx 模拟 ----------------
   statx(291) 在两条线上都不可用：Android 10 的 seccomp 直接拦，4.9 内核本身也没实现。
   coreutils 的 `ls -l`、`stat` 会先试 statx 取 birth time，拿不到就退化成一行假的
   "No such file or directory"（错误里那个 ENOENT 其实是前面 lgetxattr 残留的 errno）。
   这里在监督进程里用宿主 stat/lstat 填一个 struct statx 塞回 tracee，让它彻底成功。 */
struct stx_ts {
    long long sec;
    unsigned ns;
    int res;
};
struct stx_s {
    unsigned mask, blksize;
    unsigned long long attr;
    unsigned nlink, uid, gid;
    unsigned short mode, sp0;
    unsigned long long ino, size, blocks, attr_mask;
    struct stx_ts atime, btime, ctime, mtime;
    unsigned rdev_major, rdev_minor, dev_major, dev_minor;
    unsigned long long mnt_id;
    unsigned dio_mem, dio_off;
    unsigned long long spare[12];
};
#define STX_BASIC 0x7ffu /* TYPE|MODE|NLINK|UID|GID|ATIME|MTIME|CTIME|INO|SIZE|BLOCKS */

#define MAXT 256   /* Gitea 这类 Go 服务几十个线程，64 不够用；表满之后新线程不再被翻译，服务会「半瞎」 */

/* 每个会话一张 tracee 表（含 linkat 翻译后的路径，供硬链接降级复制用），不能放栈上 */
static struct tracee_slot {
    pid_t pid;
    int enter;
    long nr;
    int stx;              /* 本停点做过 statx 模拟 */
    long stx_ret;         /* 模拟返回值 */
    unsigned long stxbuf; /* tracee 的 statx 缓冲 */
    struct stx_s stxb;
    unsigned long cwdbuf; /* getcwd 的输出缓冲，退出停点要把宿主路径改回 guest 视角 */
    char pa1[2048];
    char pa2[2048];
    /* 3.4.84：linkat 的原始参数——Qt 6 的 QSaveFile 用 O_TMPFILE 建临时文件，
       再 linkat(fd/"/proc/self/fd/N", ..., 目标路径) 落名；/proc 路径和空路径都不翻译，
       宿主 SELinux 又拦硬链接，退出停点要按这里的原始 fd 去 /proc/<pid>/fd/N 复制一份 */
    int linkfd;
    char linkraw[160];
    /* 旧内核上被 seccomp 拦截的 syscall：入口改写成 getpid，出口直接填伪造返回值 */
    int emu;
    long emu_val;
} g_tabs[MAX_SESS][MAXT];

/* 3.4.74：服务类命令主进程退出后进入 keep_mode——槽已还回去、别的任务马上会复用 g_tabs[g_sid]。
   守着后台服务的线程改用自己堆上这份表（只在本线程生效），免得和新任务互相踩。 */
static __thread struct tracee_slot *t_tab = NULL;
#define g_tab (t_tab ? t_tab : g_tabs[g_sid])

/* 3.4.74：JavaVM 缓存，keep_mode 时回调 MainActivity.onNativeMainExited(slot, code) */
static JavaVM *g_vm = NULL;

static void notify_main_exit(int slot, int code) {
    if (!g_vm) return;
    JNIEnv *env = NULL;
    if ((*g_vm)->GetEnv(g_vm, (void **) &env, JNI_VERSION_1_6) != JNI_OK || !env) return;
    jclass cls = (*env)->FindClass(env, "com/agentos/vmprobe/MainActivity");
    if (!cls) { (*env)->ExceptionClear(env); return; }
    jmethodID mid = (*env)->GetStaticMethodID(env, cls, "onNativeMainExited", "(II)V");
    if (!mid) { (*env)->ExceptionClear(env); (*env)->DeleteLocalRef(env, cls); return; }
    (*env)->CallStaticVoidMethod(env, cls, mid, (jint) slot, (jint) code);
    if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
    (*env)->DeleteLocalRef(env, cls);
}

/* 只处理 AT_FDCWD + 绝对路径；其余原样交给内核（拿 ENOSYS 就 ENOSYS） */
static void statx_begin(pid_t pid, struct user_pt_regs *rg, int idx, const char *tr) {
    g_tab[idx].stx = 0;
    g_tab[idx].stx_ret = -38;
    g_tab[idx].stxbuf = 0;

    if ((long) rg->regs[0] != -100 || !rg->regs[1] || !rg->regs[4]) return;
    if (!tr || !tr[0]) return;

    long flags = (long) rg->regs[2];
    unsigned req = (unsigned) rg->regs[3];
    struct stat st;
    memset(&st, 0, sizeof st);
    int rc = (flags & 0x100) ? lstat(tr, &st) : stat(tr, &st);
    if (rc != 0) {
        g_tab[idx].stx = 1;
        g_tab[idx].stx_ret = -errno;
        g_tab[idx].stxbuf = rg->regs[4];
        return;
    }

    struct stx_s *x = &g_tab[idx].stxb;
    memset(x, 0, sizeof *x);
    x->mask = req ? (req & STX_BASIC) : STX_BASIC;
    x->blksize = (unsigned) st.st_blksize;
    x->nlink = (unsigned) st.st_nlink;
    x->uid = (unsigned) st.st_uid;
    x->gid = (unsigned) st.st_gid;
    x->mode = (unsigned short) st.st_mode;
    x->ino = (unsigned long long) st.st_ino;
    x->size = (unsigned long long) st.st_size;
    x->blocks = (unsigned long long) st.st_blocks;
    x->atime.sec = (long long) st.st_atim.tv_sec;
    x->atime.ns = (unsigned) st.st_atim.tv_nsec;
    x->ctime.sec = (long long) st.st_ctim.tv_sec;
    x->ctime.ns = (unsigned) st.st_ctim.tv_nsec;
    x->mtime.sec = (long long) st.st_mtim.tv_sec;
    x->mtime.ns = (unsigned) st.st_mtim.tv_nsec;
    unsigned long long dev = (unsigned long long) st.st_dev, rdev = (unsigned long long) st.st_rdev;
    x->dev_major = (unsigned) (((dev >> 8) & 0xfffu) | ((dev >> 32) & 0xfffff000u));
    x->dev_minor = (unsigned) ((dev & 0xffu) | ((dev >> 12) & 0xffffff00u));
    x->rdev_major = (unsigned) (((rdev >> 8) & 0xfffu) | ((rdev >> 32) & 0xfffff000u));
    x->rdev_minor = (unsigned) ((rdev & 0xffu) | ((rdev >> 12) & 0xffffff00u));

    g_tab[idx].stx = 1;
    g_tab[idx].stx_ret = 0;
    g_tab[idx].stxbuf = rg->regs[4];
}

static int handle_entry(pid_t pid, struct user_pt_regs *rg, rep *r, char *s1, char *s2, int idx) {
    long nr = (long) rg->regs[8];
    g_tab[idx].emu = 0;

    if (nr == 221) return rewrite_exec(pid, rg, r, idx) ? 1 : 0; /* execve 单独走改写 */

    /* 这台设备（vivo V1921A / Android 10）的 seccomp 把老式 accept(202) 也拦了，
       我们只能回 ENOSYS，于是 glibc 的 accept() 退到它就永远「Function not
       implemented」——表现为端口在听、连上来没人接（aria2c 的 RPC 从 0.88 起
       连不上、AriaNg 加不了任务，就是它）。accept4(242) 放行、参数位完全一致
       （flags 传 0 即老语义），入口把 202 改成 242 就能过。
       glibc 自己不会回落（它认为 accept 一定存在），所以只能在这层修。
       注意：这台设备的 seccomp 是在 ptrace 入口停点之前就发了 SIGSYS，所以真正兜住的是
       下面 SIGSYS 分支里的「改 242 重跑一遍」；这条入口改写留给「拦在入口之后」的内核。 */
    if (nr == 202 && !g_oldkernel) {
        rg->regs[3] = 0;   /* 同上：x3 在 accept 里不是参数，别把它当 flags 传给 accept4 */
        set_sysno(pid, rg, 242);
        nr = 242;
        g_tab[idx].nr = 242;
        if (g_trace) diag_line("[remap] 202 accept -> 242 accept4\n");
    }

    /* getcwd 没法在入口改（缓冲区是内核填的），只记下地址，退出停点再改内容 */
    if (nr == 17) {
        g_tab[idx].cwdbuf = rg->regs[0];
        return 0;
    }

    /* 诊断模式：先原样记一份前两个参数（可能不是指针，读失败就算了） */
    if (g_trace) {
        s1[0] = '\0';
        s2[0] = '\0';
        read_tracee(pid, rg->regs[1], s1, 1024);
        read_tracee(pid, rg->regs[2], s2, 1024);
        /* 只盯配置文件相关的访问：hook 里「找不到 app.ini」这种问题一眼能看出来 */
        if (s1[0] && (strstr(s1, "app.ini") || strstr(s1, "gitea/custom")))
            diag_line("[p] pid=%d nr=%ld %s\n", (int) pid, nr, s1);
    }

    /* Android 内核没有 faccessat2(439, 5.8 才有)，被 seccomp 拦下后我们只能回 ENOSYS。
       glibc 会自己退回 faccessat(48)，但 Go 是直接发系统调用、不认 ENOSYS 回落，os/exec 的
       LookPath 就当成「这个文件不存在」——Gitea 于是报
       `Could not test 'git' command: exec: "git": executable file not found in $PATH`（git 其实装着）。
       这里在入口把 439 改写成 48（参数位一致，flags 丢掉；X_OK/R_OK 语义不变），走真 faccessat。 */
    /* Android 8/9 的 4.4 内核上，seccomp 拦下 faccessat2(439) 时只给入口停点、不给出口停点，
       相位一错后面所有路径翻译全部失效（表现为 guest 里 /etc、/usr/bin 全看不到，命令退化成
       Android 宿主二进制）。这里对 439 无条件改写成 faccessat(48)，flags 丢掉——
       旧内核本来就没有 faccessat2，AT_EACCESS 在假 root 下等价，AT_SYMLINK_NOFOLLOW 忽略可接受。 */
    if (nr == 439 && !g_oldkernel) {
        int rc = set_sysno(pid, rg, 48);
        nr = 48;
        g_tab[idx].nr = 48;
        if (g_trace) diag_line("[remap] 439 faccessat2 -> 48 faccessat rc=%d\n", rc);
    }

    /* 旧内核（Android 8/9，4.4）上 seccomp 拦下/内核不认识的 syscall 只给入口停点、不给出口停点。
       这里不再把它们改写成 getpid——seccomp 判定在 ptrace 入口停点之前就做完了，改号也没用；
       改由监督循环用 NT_ARM_SYSTEM_CALL 读到的 syscallno 识别「跳过了出口停点」并自动对齐相位。 */

    for (size_t i = 0; i < sizeof(PATHTAB) / sizeof(PATHTAB[0]); i++) {
        if (PATHTAB[i][0] != nr) continue;
        if (nr == 37) { /* linkat：3.4.84 先记下 olddirfd 与 oldpath 原文 */
            g_tab[idx].linkfd = (int) rg->regs[0];
            g_tab[idx].linkraw[0] = '\0';
            read_tracee(pid, rg->regs[1], g_tab[idx].linkraw, sizeof g_tab[idx].linkraw);
        }
        int rc = tr_multi(pid, rg, nr, PATHTAB[i][1], PATHTAB[i][2], r, s1, s2);
        if (nr == 291) {
            statx_begin(pid, rg, idx, s1);
        }
        if (nr == 8 || nr == 9) { /* 记下属性名，退出停点要按名字判 security.selinux */
            s2[0] = '\0';
            read_tracee(pid, rg->regs[1], s2, 256);
        }
        return rc;
    }
    if (nr == 291) statx_begin(pid, rg, idx, NULL);
    return 0;
}

/* SELinux 禁止应用数据目录里做硬链接（宿主侧 ln 也一样报 EPERM），
   dpkg 建 status-old 备份会直接失败，这里降级成复制 */
static int emulate_link(const char *src, const char *dst) {
    int in = open(src, O_RDONLY);
    if (in < 0) return -1;
    struct stat st;
    if (fstat(in, &st) != 0) {
        close(in);
        return -1;
    }
    int out = open(dst, O_WRONLY | O_CREAT | O_TRUNC, st.st_mode & 0777);
    if (out < 0) {
        close(in);
        return -1;
    }
    char buf[65536];
    ssize_t n;
    int ok = 0;
    while ((n = read(in, buf, sizeof buf)) > 0) {
        char *p = buf;
        while (n > 0) {
            ssize_t w = write(out, p, (size_t) n);
            if (w <= 0) {
                ok = -1;
                break;
            }
            p += w;
            n -= w;
        }
        if (ok) break;
    }
    close(in);
    close(out);
    if (ok) return -1;
    chmod(dst, st.st_mode & 07777);
    return 0;
}

/* 退出停点：改返回值 */
static void handle_exit(pid_t pid, long nr, struct user_pt_regs *rg) {
    long v = fake_exit_ret(nr);
    if (v == 1) return;
    if ((long) rg->regs[0] == v) return;
    rg->regs[0] = (unsigned long) v;
    set_regs(pid, rg);
}

/* ---------------- 受控执行：ptrace 监督 + 被拦 syscall 仿真 + 路径翻译 ---------------- */

/* 被 Android 策略拦掉的 syscall 需要伪造返回值。
 * 原则：只有「失败也无害」的才伪造成功，其余一律 ENOSYS 让上层回落老接口。
 * 反例（踩过坑）：439 faddressat2 被拦后若伪造成功，glibc 的 access() 会对
 * 任意路径返回 0，导致 [ -x ]、configure 探测、which 全部误判（python3.postinst
 * 因此在 runtime.d/*.rtupdate 上误判可执行并 exit 4）。*/
static long emu_ret(long nr) {
    switch (nr) {
        case 99:  /* set_robust_list */
        case 293: /* rseq */
            return 0;   /* 声称成功即可，不影响语义 */
        /* 降权类：被拦后伪造成功。guest 本来就跑在 app 的 uid 上，
           没有「降到哪个用户」的语义可言；不伪装的话 nginx / php-fpm 的
           worker 会在 setgid 处直接 fatal（[emerg] setgid(33) failed 38），
           服务根本起不来。getuid/getgid 侧已统一伪造成 0（见 fake_exit_ret）。*/
        case 91:  /* capset */
        case 143: /* setregid */
        case 144: /* setgid */
        case 145: /* setreuid */
        case 146: /* setuid */
        case 147: /* setresuid */
        case 149: /* setresgid */
        case 151: /* setfsuid */
        case 152: /* setfsgid / setpriority */
        case 159: /* setgroups */
            return 0;
        default:
            return -38; /* -ENOSYS：逼 glibc 回落到等价老接口（如 439→faccessat） */
    }
}

/* ---------------- 输出流读取线程 ---------------- */

typedef struct {
    int fd;        /* 管道读端 */
    rep *r;        /* 同时攒一份到返回缓冲（探针用例靠它） */
    int out_fd;    /* 可选：同步写一份到文件，UI 侧边跑边 tail */
    volatile int *done;  /* 主进程已收尾：别再等 EOF，后台进程可能一直占着写端 */
} reader_t;

static void *reader_main(void *arg) {
    reader_t *a = (reader_t *) arg;
    char buf[8192];
    for (;;) {
        /* 一律先 poll 再 read：不能直接阻塞在 read 上——fin 置位若发生在
           「已进阻塞 read」之后，写端被后台进程攥着时 read 永不返回，
           pthread_join 跟着卡死（3.4.58 卡死链的最后一环）。
           fin 置位后 300ms 内必出循环；未置位时 poll(-1) 等价阻塞等待。 */
        int wait_ms = (a->done && *a->done) ? 300 : -1;
        struct pollfd p = {.fd = a->fd, .events = POLLIN};
        int pr = poll(&p, 1, wait_ms);
        if (pr < 0) {
            if (errno == EINTR) continue;
            break;
        }
        if (pr == 0) {
            if (a->done && *a->done) break;   /* 收尾后 300ms 没新数据 = 收工 */
            continue;
        }
        ssize_t n = read(a->fd, buf, sizeof buf);
        if (n > 0) {
            if (a->r) rep_addn(a->r, buf, (size_t) n);   /* 交互会话不攒内存，只落盘 */
            if (a->out_fd >= 0) {
                ssize_t off = 0;
                while (off < n) {
                    ssize_t w = write(a->out_fd, buf + off, (size_t) (n - off));
                    if (w <= 0) break;
                    off += w;
                }
            }
        } else if (n == 0) {
            break;                       /* 所有写端关闭 */
        } else if (errno == EINTR) {
            continue;
        } else {
            break;
        }
    }
    return NULL;
}

/* 取消：UI 点「停止」时置位，监督循环下一轮杀掉整个进程组 */
#define g_run_pid   (g_sess[g_sid].run_pid)
#define g_cancel    (g_sess[g_sid].cancel)
#define g_use_pty   (g_sess[g_sid].use_pty)
#define g_pty_master (g_sess[g_sid].pty_master)

/* 会话槽占用表：CAS 抢一个空槽，槽号写进线程本地的 g_sid */
static volatile int g_slot_used[MAX_SESS];
/* pty 会话只有一个（UI 也只有一个终端），给 JNI 的写入/改窗口用 */
static volatile int g_pty_slot = -1;

/** 抢槽：want>=0 时只认那一个（任务固定 0/1、终端固定 2），want<0 表示随便哪个空槽 */
static int try_take(int s) {
    int expect = 0;
    if (!__sync_bool_compare_and_swap(&g_slot_used[s], expect, 1)) return 0;
    g_sid = s;
    g_sess[s].cancel = 0;
    g_sess[s].run_pid = -1;
    g_sess[s].pty_master = -1;
    g_sess[s].use_pty = 0;
    g_sess[s].tcnt = 0;
    return 1;
}

static int acquire_slot_at(int want, int wait_ms) {
    if (want >= MAX_SESS) return -1;
    int spins = wait_ms / 20;
    for (int i = 0; i <= spins; i++) {
        if (want >= 0) {
            if (try_take(want)) return want;
        } else {
            for (int s = 0; s < MAX_SESS; s++) {
                if (try_take(s)) return s;
            }
        }
        if (i < spins) usleep(20000);
    }
    return -1;
}

static void release_slot(int s) {
    if (s < 0 || s >= MAX_SESS) return;
    g_sess[s].use_pty = 0;
    g_sess[s].pty_master = -1;
    g_sess[s].run_pid = -1;
    g_sess[s].cancel = 0;
    g_sess[s].tcnt = 0;
    g_slot_used[s] = 0;
}

#ifndef TIOCSPTLCK
#define TIOCSPTLCK 0x40045431
#endif
#ifndef TIOCGPTN
#define TIOCGPTN 0x80045430
#endif
#ifndef TIOCSCTTY
#define TIOCSCTTY 0x540E
#endif
#ifndef TIOCSWINSZ
#define TIOCSWINSZ 0x5414
#endif

/* 自己定义一份，避免依赖 bionic 头里 struct winsize 的可见性 */
struct pty_ws {
    unsigned short row, col, xpix, ypix;
};

/* 开一对 pty：主端给监督进程读写，从端给 guest 当 0/1/2 */
static int open_pty(int *slave_out, int *master_out) {
    int m = open("/dev/ptmx", O_RDWR | O_NOCTTY);
    if (m < 0) return -1;
    int lock = 0;
    if (ioctl(m, TIOCSPTLCK, &lock) != 0) {
        close(m);
        return -1;
    }
    int n = 0;
    if (ioctl(m, TIOCGPTN, &n) != 0) {
        close(m);
        return -1;
    }
    char sp[64];
    snprintf(sp, sizeof sp, "/dev/pts/%d", n);
    int s = open(sp, O_RDWR | O_NOCTTY);
    if (s < 0) {
        close(m);
        return -1;
    }
    /* Android 的 pty 默认是 raw，没有 OPOST/ONLCR：程序里的 '\n' 到不了行首，
       多行输出会一行比一行右移（apt 输出尤其明显）。这里补上标准终端行规则：
       ONLCR 把 \n 变 \r\n，ICRNL 把 \r 变 \n，恢复 ISIG/ICANON/ECHO 让行编辑与 ^C 正常 */
    struct termios tio;
    if (tcgetattr(s, &tio) == 0) {
        tio.c_iflag |= (ICRNL | IGNCR | IXON);
        tio.c_oflag |= (OPOST | ONLCR);
        tio.c_lflag |= (ISIG | ICANON | ECHO | ECHOE | ECHOK | IEXTEN);
        tio.c_cc[VINTR] = 3;
        tio.c_cc[VEOF] = 4;
        tio.c_cc[VERASE] = 127;
        tio.c_cc[VKILL] = 21;
        tcsetattr(s, TCSANOW, &tio);
    }
    /* 默认窗口尺寸先给一版，UI 布局完再按真实宽高 ioctl 一次，
       否则 `stty size` 一直是 0 0、readline 折行也算错 */
    struct pty_ws ws = {40, 72, 0, 0};
    ioctl(m, TIOCSWINSZ, &ws);
    *master_out = m;
    *slave_out = s;
    return 0;
}

static int run_supervised(char *const argv[], const char *cwd, rep *r, int *code_out, int out_fd,
                          int *released_out) {
    int fds[2] = {-1, -1};
    int pty_slave = -1;
    g_oldkernel = 0;
    {
        struct utsname un;
        int maj = 0, min = 0;
        if (uname(&un) == 0 && sscanf(un.release, "%d.%d", &maj, &min) == 2)
            g_oldkernel = (maj < 4 || (maj == 4 && min < 9));
    }
    if (g_use_pty) {
        if (open_pty(&pty_slave, &fds[0]) != 0) {
            rep_add(r, "[sup] pty_fail errno=%d\n", errno);
            g_use_pty = 0;
            return -1;
        }
        g_pty_master = fds[0];
    } else if (pipe(fds) != 0) {
        rep_add(r, "[sup] pipe_fail errno=%d\n", errno);
        return -1;
    }

    pid_t pid = fork();
    if (pid < 0) {
        rep_add(r, "[sup] fork_fail errno=%d\n", errno);
        close(fds[0]);
        if (fds[1] >= 0) close(fds[1]);
        if (pty_slave >= 0) close(pty_slave);
        g_pty_master = -1;
        return -1;
    }
    if (pid == 0) {
        if (pty_slave >= 0) {
            /* 交互 shell 要自己的会话 + 控制终端，否则 job control 报 "no job control" */
            setsid();
            ioctl(pty_slave, TIOCSCTTY, 0);
            dup2(pty_slave, 0);
            dup2(pty_slave, 1);
            dup2(pty_slave, 2);
            if (pty_slave > 2) close(pty_slave);
            if (fds[0] > 2) close(fds[0]);
        } else {
            close(fds[0]);
            dup2(fds[1], 1);
            dup2(fds[1], 2);
            close(fds[1]);
            setpgid(0, 0);   /* 自成进程组，取消时一次 kill(-pgid) 收拾干净 */
        }
        if (chdir(cwd) != 0) _exit(125);
        /* guest 需要一套 Linux 的 PATH/HOME，否则会去 Android 的 /product/bin 找命令 */
        setenv("PATH", "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin", 1);
        setenv("HOME", "/root", 1);
        /* Android 会给 App 进程设 TMPDIR=/data/user/0/<pkg>/cache。这条宿主路径
           在 guest 里必死：translate_path 会把它加 rootfs 前缀（rootfs/data/… 不存在），
           mariadb-install-db 的 InnoDB 临时文件直接 ENOENT——3.4.58 新手机装 maccms
           卡【4/8】就是它。guest 一律用 /tmp（会翻译到 rootfs/tmp），宿主路径不进视野。 */
        const char *td = getenv("TMPDIR");
        setenv("TMPDIR", "/tmp", 1);
        if (td && td[0] && access(td, F_OK) != 0) mkdir(td, 0700);
        /* 同类隐患一并清掉：这组 Android 环境变量在 guest 里没有合法用途，而任何
           guest 程序真去拼它们（如 $EXTERNAL_STORAGE）都会被路径翻译加前缀后 ENOENT。
           LD_PRELOAD/LD_LIBRARY_PATH 则可能把宿主 bionic 库喂给 guest 的 glibc loader。 */
        static const char *android_env[] = {
            "ANDROID_DATA", "ANDROID_ROOT", "ANDROID_ART_ROOT", "ANDROID_I18N_ROOT",
            "ANDROID_TZDATA_ROOT", "EXTERNAL_STORAGE", "SECONDARY_STORAGE",
            "CLASSPATH", "BOOTCLASSPATH", "DEX2OATBOOTCLASSPATH",
            "LD_PRELOAD", "LD_LIBRARY_PATH", "PYTHONPATH", NULL
        };
        for (int ei = 0; android_env[ei]; ei++) unsetenv(android_env[ei]);
        /* TERM 由父进程定（pty=xterm-256color / 管道=dumb），子进程只在缺失时兜底。
          pty 场景必须强制纠正：Android 系统环境或登录脚本里残留的 TERM=dumb 会让
          vim/top/htop 全部退化成纯文本（不高亮、不用备用屏），终端就白做了 */
        if (pty_slave >= 0) setenv("TERM", "xterm-256color", 1);
        else if (!getenv("TERM")) setenv("TERM", "dumb", 1);
        setenv("LANG", "C.UTF-8", 1);
        setenv("LC_ALL", "C.UTF-8", 1);
        if (ptrace(PTRACE_TRACEME, 0, 0, 0) != 0) _exit(126);
        raise(SIGSTOP);
        execv(argv[0], argv);
        _exit(127);
    }
    if (pty_slave >= 0) close(pty_slave);
    else close(fds[1]);
    g_run_pid = pid;
    g_cancel = 0;

    /* 边跑边读，否则输出超过管道容量（64 KB）时子进程会卡在 write 上，整条命令挂死 */
    volatile int fin = 0;
    reader_t ra = {fds[0], g_use_pty ? NULL : r, out_fd, &fin};
    pthread_t th;
    int have_th = (pthread_create(&th, NULL, reader_main, &ra) == 0);

    int st = 0;
    if (waitpid(pid, &st, __WALL | __WNOTHREAD) < 0) {
        rep_add(r, "[sup] wait_fail errno=%d\n", errno);
        if (have_th) pthread_join(th, NULL);
        close(fds[0]);
        g_run_pid = -1;
        return -1;
    }
    ptrace(PTRACE_SETOPTIONS, pid, 0,
           (void *) (PTRACE_O_TRACESYSGOOD | PTRACE_O_EXITKILL | PTRACE_O_TRACEFORK |
                     PTRACE_O_TRACEVFORK | PTRACE_O_TRACECLONE));
    ptrace(PTRACE_SYSCALL, pid, 0, 0);

    int emu = 0;
    long seen[32];
    int nseen = 0;
    int main_code = -1;
    int main_done = 0;
    /* keep_mode：主命令退出后仍留着后台子进程（服务）。这时不再"放生"它们，
       而是继续在本线程里服务它们的 syscall 停点——路径翻译一放生就没了，
       服务起来后访问 /opt、/usr/bin 全部 ENOENT（Gitea 报 git 找不到、
       mkdir /opt: read-only 都是这么来的）。任务在 UI 层已算结束，这里只是守着。 */
    int keep_mode = 0;
    int g_tab_full = 0;

    /* 多 tracee：fork/vfork/clone 出来的子进程要一起管，否则管道、子命令全失效 */
    int ntab = 1;
    g_tab[0].pid = pid;
    g_tab[0].enter = 1;
    g_tab[0].nr = -1;
    g_tab[0].pa1[0] = '\0';
    g_tab[0].pa2[0] = '\0';
    long steps = 0;

    /* 步数护栏只防真正失控的死循环（2e9 ≈ 连跑数月），不能设小：
       一次 66 包的 apt install 全树 syscall 轻松上百万，2e6 会在装站中段
       （php8.2-opcache 一带）误触发——循环带着活 tracee 直接退出，全部冻在
       ptrace-stop，读线程等 EOF 等不到，任务永久卡死（3.4.58 新手机 12% 卡死的真凶） */
    while (ntab > 0 && steps < 2000000000L) {
        steps++;
        if (!keep_mode && g_cancel) {
            rep_add(r, "[sup] 用户取消，SIGKILL 进程组 %d\n", (int) g_run_pid);
            if (g_run_pid > 0) kill(-g_run_pid, SIGKILL);
            /* job control 下前台作业不在 bash 的进程组里，得按 tracee 快照补刀 */
            for (int i = 0; i < g_sess[g_sid].tcnt && i < 64; i++) {
                pid_t tp = g_sess[g_sid].tpid[i];
                if (tp > 0) kill(tp, SIGKILL);
            }
            g_cancel = 0;
        }
        /* 刷新本槽 tracee 快照，供 nativeKill 从别的线程一次性收掉整棵树。
           keep_mode 下槽已经还回去了，别的任务可能正在用，绝不能写 */
        if (!keep_mode) {
            for (int i = 0; i < ntab && i < 64; i++) g_sess[g_sid].tpid[i] = g_tab[i].pid;
            g_sess[g_sid].tcnt = ntab < 64 ? ntab : 64;
        }
        int st = 0;
        long wr;
        do {
            wr = waitpid(-1, &st, __WALL | __WNOTHREAD);
        } while (wr < 0 && errno == EINTR);
        if (wr < 0) break;
        pid_t p = (pid_t) wr;

        int idx = -1;
        for (int i = 0; i < ntab; i++)
            if (g_tab[i].pid == p) idx = i;

        if (WIFEXITED(st) || WIFSIGNALED(st)) {
            if (p == pid) {
                main_done = 1;
                main_code = WIFEXITED(st) ? WEXITSTATUS(st) : 128 + WTERMSIG(st);
            }
            if (idx >= 0) {
                for (int i = idx; i < ntab - 1; i++) g_tab[i] = g_tab[i + 1];
                ntab--;
            }
            /* 命令本体（argv[0] 那条 shell）退出 = 任务结束。剩下的都是用户自己放到后台的
               服务（http.server、守护脚本…），不能跟着任务一起算「还在运行」，也不能打断。
               以前这里是「挂起后 PTRACE_DETACH 放生」——放生后没人再翻译路径，服务进程眼里
               的 /opt、/usr/bin 就没了（Gitea 的 git 自检、JWT 落盘全栽在这）。
               现在改成：把任务槽还掉（UI 立刻显示结束），本线程继续守着这些 tracee，
               一直服务它们的 syscall 停点，直到它们自己死掉或用户停服务。 */
            if (main_done && ntab > 0 && !keep_mode) {
                keep_mode = 1;
                /* 诊断继续开着：服务才是需要长时间观察的对象。行数只限失败项，
                   写到 files/diag.log，任务输出文件被回收也不影响。 */
                /* 3.4.74：槽还回去后 g_tabs[g_sid] 会被新任务复用——先拷一份到本线程私有表 */
                struct tracee_slot *priv = (struct tracee_slot *) malloc(sizeof(struct tracee_slot) * MAXT);
                if (priv) {
                    memcpy(priv, g_tabs[g_sid], sizeof(struct tracee_slot) * ntab);
                    t_tab = priv;
                }
                release_slot(g_sid);
                if (released_out) *released_out = 1;
                /* 3.4.74：告诉 Java「主命令已结束」——任务立刻算完成、归还任务槽；
                   后台服务的路径翻译仍由本线程守着，直到它们自己退出（或被杀）。 */
                notify_main_exit(g_sid, main_code);
                if (g_verbose)
                    rep_add(r, "[sup] 主命令已退出，继续守着 %d 个后台进程\n", ntab);
            }
            continue;
        }

        if (idx < 0) {
            /* 新出现的 tracee（刚被 fork 出来） */
            if (g_trace > 1) diag_line("[new] p=%d sig=%d ev=%u\n", (int) p, WSTOPSIG(st), (unsigned) st >> 16);
            if (ntab < MAXT) {
                g_tab[ntab].pid = p;
                g_tab[ntab].enter = 1;
                g_tab[ntab].nr = -1;
                g_tab[ntab].emu = 0;
                g_tab[ntab].emu_val = 0;
                ntab++;
            } else if (!g_tab_full) {
                /* 表满了：这个进程从此不再被翻译，等于「半瞎」。一定要喊出来，
                   不然表现就是服务里某条命令莫名其妙看不到 /opt。 */
                g_tab_full = 1;
                if (g_diag_fd >= 0) diag_line("[sup] tracee 表满 %d，pid=%d 起不再翻译\n", MAXT, (int) p);
                if (g_verbose) rep_add(r, "[sup] 进程太多（%d），新进程不再做路径翻译，建议重启服务\n", MAXT);
            }
            ptrace(PTRACE_SYSCALL, p, 0, 0);
            continue;
        }

        int sig = WSTOPSIG(st);
        unsigned ev = (unsigned) st >> 16;

        /* execve 成功后会收到 PTRACE_EVENT_EXEC，而被替换掉的 execve 没有 syscall-exit 停点，
           不重置相位就会从此把 entry 当 exit，路径翻译整体失效 */
        if (sig == SIGTRAP && ev == PTRACE_EVENT_EXEC) {
            g_tab[idx].enter = 1;
            g_tab[idx].nr = -1;
            ptrace(PTRACE_SYSCALL, p, 0, 0);
            continue;
        }

        if (sig == (SIGTRAP | 0x80)) {
            struct user_pt_regs rg;
            if (get_regs(p, &rg) != 0) {
                ptrace(PTRACE_SYSCALL, p, 0, 0);
                continue;
            }
            /* 旧内核上被 seccomp 拦掉/内核不认识的 syscall 没有出口停点，只靠 enter 翻转
               会把后面所有 syscall 的入口/出口认反。NT_ARM_SYSTEM_CALL 能读出本次停点的
               syscallno：正常出口停点仍等于入口时的编号，而「漏了出口」后的下一站是新的
               入口停点，编号不一样——据此识别并自动对齐。 */
            long sn = get_sysno(p);
            int is_entry;
            if (g_tab[idx].enter) is_entry = 1;
            else if (sn >= 0 && g_tab[idx].nr >= 0 && sn != g_tab[idx].nr) {
                is_entry = 1;
                if (g_trace > 1) diag_line("[realign] p=%d prev=%ld now=%ld\n", (int) p,
                                           g_tab[idx].nr, sn);
            } else is_entry = 0;

            if (is_entry) {
                g_tab[idx].nr = (sn >= 0) ? sn : (long) rg.regs[8];
                g_tab[idx].pa1[0] = '\0';
                g_tab[idx].pa2[0] = '\0';
                if (g_trace > 1) diag_line("[E] p=%d nr=%ld/%s sn=%ld x0=%ld\n", (int) p, g_tab[idx].nr,
                                       nr_name(g_tab[idx].nr), sn, (long) rg.regs[0]);
                g_tab[idx].cwdbuf = 0;
                handle_entry(p, &rg, r, g_tab[idx].pa1, g_tab[idx].pa2, idx);
            } else {
                handle_exit(p, g_tab[idx].nr, &rg);
                if (g_tab[idx].emu) {
                    g_tab[idx].emu = 0;
                    rg.regs[0] = (unsigned long) g_tab[idx].emu_val;
                    set_regs(p, &rg);
                }
                /* getcwd：内核写的是宿主路径 /data/.../rootfs/usr，guest 应该看到 /usr。
                   不翻译的话 bash 提示符、pwd、python os.getcwd() 全是宿主路径。 */
                if (g_tab[idx].nr == 17 && g_tab[idx].cwdbuf && (long) rg.regs[0] > 0) {
                    char cw[4200];
                    cw[0] = '\0';
                    read_tracee(p, g_tab[idx].cwdbuf, cw, sizeof cw);
                    ensure_root_real();
                    if (g_root_real[0]) {
                        size_t rl = strlen(g_root_real);
                        if (rl && strncmp(cw, g_root_real, rl) == 0) {
                            const char *rest = cw + rl;
                            if (!rest[0]) rest = "/";
                            wr_mem(p, g_tab[idx].cwdbuf, rest, strlen(rest) + 1);
                            rg.regs[0] = (unsigned long) (strlen(rest) + 1);
                            set_regs(p, &rg);
                        }
                    }
                    g_tab[idx].cwdbuf = 0;
                }
                /* statx 模拟：内核那边必然是失败（被 seccomp 拦或压根没实现），
                   这里把结果与缓冲区改成我们拼好的那份 */
                if (g_tab[idx].nr == 291 && g_tab[idx].stx) {
                    if (g_tab[idx].stx_ret == 0 && g_tab[idx].stxbuf)
                        wr_mem(p, g_tab[idx].stxbuf, &g_tab[idx].stxb, sizeof g_tab[idx].stxb);
                    rg.regs[0] = (unsigned long) g_tab[idx].stx_ret;
                    set_regs(p, &rg);
                    g_tab[idx].stx = 0;
                }
                /* Android 上 rootfs 里的文件没有 security.selinux 标签，lgetxattr 返回 ENOENT，
                   coreutils 会当成致命错误给每个文件多打一行 "No such file or directory"。
                   真机上没有标签的语义是 ENODATA，改成 ENODATA 它就安静了。 */
                if ((g_tab[idx].nr == 8 || g_tab[idx].nr == 9) && (long) rg.regs[0] == -2 &&
                    strncmp(g_tab[idx].pa2, "security.selinux", 16) == 0) {
                    rg.regs[0] = (unsigned long) -61; /* -ENODATA */
                    set_regs(p, &rg);
                }
                if (g_trace > 1) diag_line("[X] p=%d nr=%ld/%s sn=%ld x0=%ld\n", (int) p, g_tab[idx].nr,
                                       nr_name(g_tab[idx].nr), get_sysno(p), (long) rg.regs[0]);
                /* execve 失败（改写后的目标不存在/没权限）：把目标与 errno 打出来，
                   「git-upload-pack: Permission denied」这类问题一眼能定位 */
                if (g_trace && g_tab[idx].nr == 221 && (long) rg.regs[0] < 0 &&
                    (long) rg.regs[0] > -4096 && g_lep[0])
                    diag_line("[exec-fail] ret=%ld %s\n", (long) rg.regs[0], g_lep);
                if (g_trace && (long) rg.regs[0] < 0 && (long) rg.regs[0] > -4096 &&
                    (g_tab[idx].pa1[0] || g_tab[idx].pa2[0]))
                    diag_line("[fail] %s(%ld) ret=%ld a1=%s a2=%s\n", nr_name(g_tab[idx].nr),
                              g_tab[idx].nr, (long) rg.regs[0],
                              g_tab[idx].pa1[0] ? g_tab[idx].pa1 : "-",
                              g_tab[idx].pa2[0] ? g_tab[idx].pa2 : "-");
                /* 硬链接被 SELinux 挡掉（EPERM/EACCES）时，退化成复制，让 dpkg 能建 status-old 备份。
                   3.4.84：Qt 6 的 QSaveFile（qBittorrent 5.x 存配置/categories/feeds 全走它）先用
                   O_TMPFILE 建临时文件，再 linkat(fd 或 "/proc/self/fd/N", 目标) 落名——源路径是空串或 /proc
                   不参与翻译，SELinux 又拦硬链接（EACCES），这里从 /proc/<pid>/fd/N 把内容复制到目标。
                   不修的话 qbt 日志一直刷「An access error occurred while trying to write the configuration file」。 */
                if (g_tab[idx].nr == 37 && (long) rg.regs[0] < 0 && (long) rg.regs[0] > -4096) {
                    int linked = 0;
                    if (g_tab[idx].pa1[0] && g_tab[idx].pa2[0]) {
                        linked = (emulate_link(g_tab[idx].pa1, g_tab[idx].pa2) == 0);
                    } else if (!g_tab[idx].pa1[0] && g_tab[idx].pa2[0]) {
                        int lfd = -1;
                        const char *raw = g_tab[idx].linkraw;
                        const char *pf = strstr(raw, "/fd/");
                        if (raw[0] == '\0') lfd = g_tab[idx].linkfd;
                        else if (pf) lfd = atoi(pf + 4);
                        if (lfd >= 0) {
                            char sp[64];
                            snprintf(sp, sizeof sp, "/proc/%d/fd/%d", (int) p, lfd);
                            linked = (emulate_link(sp, g_tab[idx].pa2) == 0);
                        }
                    }
                    if (linked) {
                        rg.regs[0] = 0;
                        set_regs(p, &rg);
                        if (g_verbose && g_tr_shown < 10) {
                            g_tr_shown++;
                            rep_add(r, "[link] 复制代替硬链接 %s <- %s\n", g_tab[idx].pa2,
                                    g_tab[idx].pa1[0] ? g_tab[idx].pa1 : g_tab[idx].linkraw);
                        }
                    }
                }
            }
            g_tab[idx].enter = is_entry ? 0 : 1;
            ptrace(PTRACE_SYSCALL, p, 0, 0);
            continue;
        }

        if (sig == SIGSYS) {
            siginfo_t si;
            memset(&si, 0, sizeof si);
            long snr = -1;
            if (ptrace(PTRACE_GETSIGINFO, p, 0, &si) == 0) snr = si.si_syscall;

            struct user_pt_regs regs;
            struct iovec io = {&regs, sizeof(regs)};
            if (ptrace(PTRACE_GETREGSET, p, (void *) 1, &io) == 0) {
                /* accept(202)：这台设备的 seccomp 直接拦掉它（拦在 ptrace 入口停点之前，
                   所以在 handle_entry 里改成 242 来不及）。这里退一步——把 svc 指令重新执行
                   一遍，只把 x8 换成 accept4(242)：参数位完全一致，flags 传 0 就是老语义。
                   svc 是 4 字节定长，pc 回退 4 即可。不修的话 glibc 的 accept() 永远 ENOSYS，
                   aria2c 的 RPC 就"端口在听、连上来没人接"（AriaNg 加不了任务）。 */
                if (snr == 202) {
                    regs.regs[8] = 242;
                    regs.regs[3] = 0;  /* accept 只有 3 个参数，x3 是脏值；accept4 的 flags 必须干净，否则 EINVAL */
                    regs.pc -= 4;
                    if (ptrace(PTRACE_SETREGSET, p, (void *) 1, &io) == 0) {
                        if (g_trace) diag_line("[remap] sigsys 202 accept -> 242 accept4 (retry)\n");
                        ptrace(PTRACE_SYSCALL, p, 0, 0);
                        continue;
                    }
                }
                regs.regs[0] = (unsigned long) emu_ret(snr); /* 伪造返回值 */
                ptrace(PTRACE_SETREGSET, p, (void *) 1, &io);
            }

            emu++;
            int dup = 0;
            for (int i = 0; i < nseen; i++)
                if (seen[i] == snr) dup = 1;
            if (!dup && nseen < 32) seen[nseen++] = snr;
            if (g_verbose)
                rep_add(r, "[sup] blocked_sys=%ld/%s n=%d%s\n",
                        snr, nr_name(snr), emu, dup ? " (again)" : "");

            ptrace(PTRACE_SYSCALL, p, 0, 0); /* 抑制 SIGSYS，继续跑 */
            continue;
        }

        /* SIGSTOP（新子进程初始停）/ SIGTRAP（exec、fork 事件）抑制；其它信号原样转发 */
        int deliver = (sig == SIGSTOP || sig == SIGTRAP) ? 0 : sig;
        ptrace(PTRACE_SYSCALL, p, 0, (void *) (long) deliver);
    }

    int code = main_done ? main_code : -1;

    /* 循环退出时若还有活 tracee（步数护栏误杀 / waitpid 异常），必须 SIGKILL 收尾：
       冻在 ptrace-stop 的进程会一直攥着管道/pty 写端，读线程 EOF 等不到，
       pthread_join 就永远不返回（3.4.58 的卡死现场）；dpkg 锁也会悬着。 */
    if (ntab > 0) {
        if (g_verbose) rep_add(r, "[sup] 循环退出仍有 %d 个 tracee，SIGKILL 收尾\n", ntab);
        if (g_run_pid > 0) kill(-g_run_pid, SIGKILL);
        for (int i = 0; i < ntab && i < MAXT; i++)
            if (g_tab[i].pid > 0) kill(g_tab[i].pid, SIGKILL);
    }

    /* 监督循环结束：通知读线程别再等 EOF（后台服务可能仍攥着 pty/管道写端） */
    fin = 1;

    /* 所有 tracee 都已退出 → 管道写端全关 → 读线程读到 EOF 自行返回 */
    if (have_th) pthread_join(th, NULL);
    close(fds[0]);
    /* 3.4.74：keep_mode 里槽早还了，g_sess[g_sid] 可能已归新任务——这里绝不能再写它的字段 */
    if (!released_out || !*released_out) {
        if (g_use_pty) {
            g_pty_master = -1;
            g_use_pty = 0;
        }
        g_run_pid = -1;
    }
    if (t_tab) {
        free(t_tab);
        t_tab = NULL;
    }

    *code_out = code;
    return 0;
}

JNIEXPORT jstring JNICALL
Java_com_agentos_vmprobe_MainActivity_nativeGuest(JNIEnv *env, jclass clazz, jstring jfiles, jint idx) {
    const char *files = (*env)->GetStringUTFChars(env, jfiles, NULL);
    if (!files) return NULL;

    char ld[512], libpath[1300], prog[600], cwd[512];
    snprintf(ld, sizeof ld, "%s/rootfs/lib/ld-linux-aarch64.so.1", files);
    snprintf(libpath, sizeof libpath, "%s/rootfs/usr/lib/aarch64-linux-gnu:%s/rootfs/lib/aarch64-linux-gnu",
             files, files);
    snprintf(cwd, sizeof cwd, "%s/rootfs", files);
    snprintf(g_root, sizeof g_root, "%s/rootfs", files);
    g_root_real[0] = '\0';
    g_scratch = 0;
    g_tr_ok = g_tr_fail = g_tr_shown = 0;
    g_dbg = 0;

    const char *rel;
    if (idx == 0) rel = "usr/bin/cat";
    else if (idx == 1) rel = "usr/bin/uname";
    else if (idx == 4) rel = "usr/bin/sh";
    else if (idx == 5) rel = "usr/bin/sh";
    else if (idx == 6) rel = "usr/bin/sh";
    else if (idx == 7) rel = "usr/bin/sh";
    else if (idx == 8) rel = "usr/bin/sh";
    else rel = "usr/bin/ls";
    snprintf(prog, sizeof prog, "%s/rootfs/%s", files, rel);

    char *argv[8];
    int n = 0;
    argv[n++] = ld;
    argv[n++] = "--library-path";
    argv[n++] = libpath;
    argv[n++] = prog;
    if (idx == 0) argv[n++] = "etc/os-release";
    else if (idx == 1) argv[n++] = "-a";
    else if (idx == 3) argv[n++] = "/";          /* 绝对路径：验证翻译 */
    else if (idx == 4) {
        argv[n++] = "-c";
        argv[n++] = "exec /usr/bin/ls /";        /* 验证 execve 改写 */
    } else if (idx == 5) {
        argv[n++] = "-c";
        argv[n++] = "ls / | wc -l";              /* 验证 fork + 管道 */
    } else if (idx == 6) {
        argv[n++] = "-c";
        argv[n++] = "dpkg-query -W | wc -l";     /* rootfs 里装了多少个包 */
    } else if (idx == 7) {
        argv[n++] = "-c";
        argv[n++] = "apt-get --version | head -1"; /* apt 能不能起来（含 uid 伪装） */
    } else if (idx == 8) {
        argv[n++] = "-c";
        argv[n++] = "python3 -m pip install --no-cache-dir six markupsafe 2>&1 | tail -4; "
                    "python3 -c \"import six,markupsafe;print('pkgs_ok',six.__version__,markupsafe.__version__)\" 2>&1;";
    } else {
        argv[n++] = "-1";
        argv[n++] = "usr/bin";
    }
    argv[n] = NULL;

    rep r;
    rep_init(&r);
    int code = -1;
    run_supervised(argv, cwd, &r, &code, -1, NULL);
    rep_add(&r, "[tr] total_ok=%d fail=%d\n", g_tr_ok, g_tr_fail);
    rep_add(&r, "exit=%d\n", code);

    jstring out = (*env)->NewStringUTF(env, r.buf ? r.buf : "[fatal] oom");
    free(r.buf);
    (*env)->ReleaseStringUTFChars(env, jfiles, files);
    return out;
}

/* ---------------- 入口 ---------------- */

/* UI 用：在 guest 里执行一条 `sh -c <cmd>`，返回命令输出 + exit 码（阻塞，调用方放后台线程）。
 * jout 非空时，输出会同步写进该文件，Java 侧可边跑边 tail 实现流式回显。 */
static jstring run_guest(JNIEnv *env, jstring jfiles, jstring jcmd, jstring jout, int pty, int want_slot);

JNIEXPORT jstring JNICALL
Java_com_agentos_vmprobe_MainActivity_nativeExec(JNIEnv *env, jclass clazz, jstring jfiles, jstring jcmd,
                                                jstring jout, jint slot) {
    return run_guest(env, jfiles, jcmd, jout, 0, (int) slot);
}

/* 环境页那种「随手查一下」的调用：走专用槽 3，不跟任务(0/1)、终端(2)抢位，
   两任务 + 终端全占着时界面刷新也不会回「[繁忙]」 */
JNIEXPORT jstring JNICALL
Java_com_agentos_vmprobe_MainActivity_nativeExecAny(JNIEnv *env, jclass clazz, jstring jfiles, jstring jcmd,
                                                   jstring jout) {
    return run_guest(env, jfiles, jcmd, jout, 0, 3);
}

/* 交互模式：起一个挂在 pty 上的 sh -i，输入走 nativePtyWrite */
JNIEXPORT jstring JNICALL
Java_com_agentos_vmprobe_MainActivity_nativeExecPty(JNIEnv *env, jclass clazz, jstring jfiles, jstring jcmd,
                                                    jstring jout) {
    return run_guest(env, jfiles, jcmd, jout, 1, 2);
}

/* UI 用：往 pty 主端写一行（末尾的 \n 由 Java 侧补） */
JNIEXPORT jint JNICALL
Java_com_agentos_vmprobe_MainActivity_nativePtyWrite(JNIEnv *env, jclass clazz, jstring jtext) {
    int ps = g_pty_slot;
    if (ps < 0 || ps >= MAX_SESS || g_sess[ps].pty_master < 0 || !jtext) return -1;
    int master = g_sess[ps].pty_master;
    const char *s = (*env)->GetStringUTFChars(env, jtext, NULL);
    if (!s) return -1;
    size_t n = strlen(s), off = 0;
    while (off < n) {
        ssize_t w = write(master, s + off, n - off);
        if (w <= 0) break;
        off += (size_t) w;
    }
    (*env)->ReleaseStringUTFChars(env, jtext, s);
    return (jint) off;
}

/* UI 用：按真实可见宽高调整 pty 窗口，让 `stty size` 和折行跟屏幕一致 */
JNIEXPORT jint JNICALL
Java_com_agentos_vmprobe_MainActivity_nativePtyResize(JNIEnv *env, jclass clazz, jint cols, jint rows) {
    int ps = g_pty_slot;
    if (ps < 0 || ps >= MAX_SESS || g_sess[ps].pty_master < 0) return -1;
    int master = g_sess[ps].pty_master;
    if (cols < 20) cols = 20;
    if (rows < 5) rows = 5;
    struct pty_ws ws = {(unsigned short) rows, (unsigned short) cols, 0, 0};
    return ioctl(master, TIOCSWINSZ, &ws) == 0 ? 0 : -2;
}

static jstring run_guest(JNIEnv *env, jstring jfiles, jstring jcmd, jstring jout, int pty, int want_slot) {
    /* 每个会话独占一个槽（最多两个），pty 会话要独占且只能有一个；
       pty 抢不到槽直接失败（切走时会先 kill 终端），任务侧最多等 2 秒 */
    int slot = acquire_slot_at(want_slot, pty ? 0 : 2000);
    if (slot < 0) {
        return (*env)->NewStringUTF(env, "[繁忙] 两个会话（终端/任务）都在跑，先结束一个再提交");
    }
    if (pty) {
        if (g_pty_slot >= 0) {
            release_slot(slot);
            return (*env)->NewStringUTF(env, "[繁忙] 已经有一个终端会话在跑");
        }
        g_pty_slot = slot;
    }
    const char *files = (*env)->GetStringUTFChars(env, jfiles, NULL);
    const char *cmd = jcmd ? (*env)->GetStringUTFChars(env, jcmd, NULL) : "";
    const char *outPath = jout ? (*env)->GetStringUTFChars(env, jout, NULL) : NULL;
    if (!files || !cmd) {
        if (pty) g_pty_slot = -1;
        release_slot(slot);
        return NULL;
    }

    int out_fd = -1;
    if (outPath) {
        out_fd = open(outPath, O_WRONLY | O_CREAT | O_TRUNC, 0600);
    }

    char ld[512], libpath[1300], prog[600], cwd[512];
    snprintf(ld, sizeof ld, "%s/rootfs/lib/ld-linux-aarch64.so.1", files);
    snprintf(libpath, sizeof libpath,
             "%s/rootfs/usr/lib/aarch64-linux-gnu:%s/rootfs/lib/aarch64-linux-gnu", files, files);
    snprintf(prog, sizeof prog, "%s/rootfs/usr/bin/sh", files);
    snprintf(cwd, sizeof cwd, "%s/rootfs", files);

    snprintf(g_root, sizeof g_root, "%s/rootfs", files);
    g_root_real[0] = '\0';
    g_scratch = 0;
    g_tr_ok = g_tr_fail = 0;
    g_tr_shown = 10;   /* UI 模式不打印路径翻译样本 */
    g_dbg = 0;
    g_verbose = 0;
    g_use_pty = pty;
    g_pty_master = -1;
    /* TERM 只在这里定一次，子进程不再覆盖：
       - 终端（pty）：真终端语义，bash/readline 才会开行编辑和 Tab 补全，颜色也才有地方用；
         UI 侧由 TermScreen/TermView 负责解析 ANSI（0.7.6 起）；
       - 批量任务：走管道，dumb + NO_COLOR 避免 coreutils 往输出里塞颜色序列。 */
    if (pty) {
        setenv("TERM", "xterm-256color", 1);
        unsetenv("NO_COLOR");
    } else {
        setenv("TERM", "dumb", 1);
        setenv("NO_COLOR", "1", 1);
    }

    /* files/trace 存在 → 只记失败路径与 exec；files/trace2 存在 → 每条 syscall 都记。
       诊断写 files/diag.log，跟任务输出分开：服务跑几个小时也能回头查。
       用完把这两个文件删掉，否则一直有额外的磁盘写。 */
    char trf[600], trf2[600], dgf[600];
    snprintf(trf, sizeof trf, "%s/trace", files);
    snprintf(trf2, sizeof trf2, "%s/trace2", files);
    snprintf(dgf, sizeof dgf, "%s/diag.log", files);
    g_trace = (access(trf2, F_OK) == 0) ? 2 : (access(trf, F_OK) == 0 ? 1 : 0);
    g_diag_fd = -1;
    if (g_trace) {
        g_diag_fd = open(dgf, O_WRONLY | O_CREAT | O_APPEND, 0600);
        if (g_diag_fd >= 0) diag_line("[diag] 开始 level=%d\n", g_trace);
    }

    char *argv[8];
    int n = 0;
    argv[n++] = ld;
    argv[n++] = "--library-path";
    argv[n++] = libpath;
    argv[n++] = prog;
    if (pty) {
        /* dash 没有行编辑和 Tab 补全，交互会话优先用 bash；没有就退回 sh */
        char bp[600];
        snprintf(bp, sizeof bp, "%s/rootfs/bin/bash", files);
        if (access(bp, X_OK) == 0) {
            snprintf(prog, sizeof prog, "%s", bp);
            argv[3] = prog;
        }
        argv[n++] = "-i";         /* 交互 shell，提示符与作业控制由它自己来 */
    } else {
        argv[n++] = "-c";
        argv[n++] = (char *) cmd;
    }
    argv[n] = NULL;

    rep r;
    rep_init(&r);
    int code = -1;
    int rel = 0;
    long t0 = now_ms();
    if (!g_vm) (*env)->GetJavaVM(env, &g_vm);
    run_supervised(argv, cwd, &r, &code, out_fd, &rel);
    long cost = now_ms() - t0;
    if (out_fd >= 0) close(out_fd);
    rep_add(&r, "\nexit=%d ms=%ld\n", code, cost);

    jstring out = (*env)->NewStringUTF(env, r.buf ? r.buf : "[fatal] oom");
    free(r.buf);
    if (pty && g_pty_slot == slot) g_pty_slot = -1;
    /* 3.4.74：keep_mode 里已经把槽还回去了（之后可能被新任务拿去用），这里绝不能再 release 一次 */
    if (!rel) release_slot(slot);
    (*env)->ReleaseStringUTFChars(env, jfiles, files);
    if (jcmd) (*env)->ReleaseStringUTFChars(env, jcmd, cmd);
    if (outPath) (*env)->ReleaseStringUTFChars(env, jout, outPath);
    return out;
}

/* UI 用：取消指定槽位的命令（杀掉整个进程组）。slot<0 时取消所有会话 */
JNIEXPORT void JNICALL
Java_com_agentos_vmprobe_MainActivity_nativeKill(JNIEnv *env, jclass clazz, jint slot) {
    int lo = 0, hi = MAX_SESS - 1;
    if (slot >= 0) {
        if (slot >= MAX_SESS) return;
        lo = hi = (int) slot;
    }
    for (int s = lo; s <= hi; s++) {
        g_sess[s].cancel = 1;
        pid_t p = g_sess[s].run_pid;
        if (p > 0) kill(-p, SIGKILL);
        /* 终端会话开了 job control，前台作业自成进程组；按 tracee 快照补刀，
           否则「重启终端」后旧作业会变成孤儿继续跑 */
        int n = g_sess[s].tcnt;
        if (n > 64) n = 64;
        for (int i = 0; i < n; i++) {
            pid_t tp = g_sess[s].tpid[i];
            if (tp > 0) kill(tp, SIGKILL);
        }
    }
}

JNIEXPORT jstring JNICALL
Java_com_agentos_vmprobe_MainActivity_nativeDiag(JNIEnv *env, jclass clazz, jstring jfiles) {
    const char *files = (*env)->GetStringUTFChars(env, jfiles, NULL);
    if (!files) return NULL;
    rep r;
    rep_init(&r);
    diag_guest(&r, files);
    jstring out = (*env)->NewStringUTF(env, r.buf ? r.buf : "[fatal] oom");
    free(r.buf);
    (*env)->ReleaseStringUTFChars(env, jfiles, files);
    return out;
}

JNIEXPORT jstring JNICALL
Java_com_agentos_vmprobe_MainActivity_nativeRun(JNIEnv *env, jclass clazz, jstring jfiles) {
    const char *files = (*env)->GetStringUTFChars(env, jfiles, NULL);
    if (!files) return NULL;

    rep r;
    rep_init(&r);

    test_env(&r);
    test_exec(&r, files);
    test_userns(&r, files);
    test_seccomp(&r);
    test_ptrace(&r);
    test_fork_speed(&r);

    const char *verdict = "none";
    if (g_userns_ok) verdict = "userns";
    else if (g_seccomp_ok) verdict = "seccomp_notify";
    else if (g_ptrace_ok) verdict = "ptrace";

    rep_add(&r, "[verdict] runtime=%s exec_appdata=%s\n",
            verdict, g_exec_appdata_ok ? "OK" : "BLOCKED");

    jstring out = (*env)->NewStringUTF(env, r.buf ? r.buf : "[fatal] oom");
    free(r.buf);
    (*env)->ReleaseStringUTFChars(env, jfiles, files);
    return out;
}