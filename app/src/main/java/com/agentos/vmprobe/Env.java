package com.agentos.vmprobe;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * rootfs 环境准备：解包 → 写网络/DNS/国内源/pip 配置。
 * 全部方法都是阻塞的，调用方必须放在后台线程。
 */
final class Env {

    interface Log {
        void line(String s);
    }

    private Env() {
    }

    /** rootfs 是否已解包可用 */
    static boolean ready(File files) {
        return new File(files, "rootfs/usr/bin/sh").exists();
    }

    /** 解包（如果还没解）+ 覆盖写所有必需配置 */
    static void prepare(File files, Log log) {
        File tar = new File(files, "rootfs.tar.gz");
        File dest = new File(files, "rootfs");

        if (!tar.exists()) {
            log.line("[env] 缺少 rootfs.tar.gz，请先把它推到应用私有目录（见 README）");
            return;
        }
        if (!ready(files)) {
            log.line("[env] 首次解包 " + (tar.length() / 1024 / 1024) + " MB…");
            long t0 = System.currentTimeMillis();
            try {
                Rootfs.extract(tar, dest, log::line);
                log.line("[env] 解包完成，耗时 " + (System.currentTimeMillis() - t0) + " ms");
            } catch (Throwable e) {
                log.line("[env] 解包失败: " + e);
                return;
            }
        }
        config(dest, log);
        log.line("[env] 环境就绪");
    }

    /** 每轮启动都校准一次配置，保证换机/换源后行为一致 */
    static void config(File dest, Log log) {
        File etc = new File(dest, "etc");
        if (!etc.isDirectory()) return;

        log.line(fixFile(new File(etc, "resolv.conf"),
                "nameserver 223.5.5.5\nnameserver 119.29.29.29\n", "DNS"));
        log.line(fixFile(new File(etc, "hosts"),
                "127.0.0.1 localhost\n::1 localhost\n127.0.1.1 debian\n", "hosts"));
        // LXC 镜像里 /etc/hostname 是占位符 "LXC_NAME"，guest 里 cat 出来很怪，统一改成 debian
        log.line(fixFile(new File(etc, "hostname"), "debian\n", "hostname"));

        // 默认 deb.debian.org 国内几乎没速度
        File sl = new File(etc, "apt/sources.list");
        try {
            String body = sl.isFile()
                    ? new String(Files.readAllBytes(sl.toPath()), StandardCharsets.UTF_8) : "";
            // 只在「官方源 / 空」时替换成阿里云。用户自己换过（阿里云/清华/中科大）就别动，
            // 否则每次启动都覆盖回去，而 apt 的 lists 还是旧源的索引，install 会 Unable to locate
            boolean done = body.contains("mirrors.aliyun.com")
                    || body.contains("tuna.tsinghua.edu.cn")
                    || body.contains("mirrors.ustc.edu.cn");
            if (!done) {
                log.line(fixFile(sl, "# 国内加速源（阿里云）\n"
                        + "deb http://mirrors.aliyun.com/debian bookworm main contrib non-free non-free-firmware\n"
                        + "deb http://mirrors.aliyun.com/debian bookworm-updates main contrib non-free non-free-firmware\n"
                        + "deb http://mirrors.aliyun.com/debian-security bookworm-security main contrib non-free non-free-firmware\n",
                        "apt 源"));
            }
        } catch (Throwable e) {
            log.line("[env] apt 源处理失败: " + e);
        }

        // 我们不是真 root，apt 切 _apt 用户注定失败
        log.line(fixFile(new File(etc, "apt/apt.conf.d/99sandbox"),
                "APT::Sandbox::User \"root\";\n", "关闭 apt 降权"));

        // pip：国内加速 + 允许装到系统目录
        log.line(fixFile(new File(etc, "pip.conf"),
                "[global]\n"
                        + "index-url = https://pypi.tuna.tsinghua.edu.cn/simple\n"
                        + "trusted-host = pypi.tuna.tsinghua.edu.cn\n"
                        + "break-system-packages = true\n", "pip 源"));

        // git：我们对 guest 假报 uid=0，而仓库目录的真实属主是应用自己的 uid，
        // git 的「属主可疑」检查会把每个仓库都判成别人的（clone 完 push 直接
        // fatal: detected dubious ownership）。给 /etc/gitconfig 补 safe.directory=*，
        // 跟「假装 root」的口径对齐；已有这段就不动，用户自己的配置也不改。
        File gc = new File(etc, "gitconfig");
        try {
            String gbody = gc.isFile()
                    ? new String(Files.readAllBytes(gc.toPath()), StandardCharsets.UTF_8) : "";
            if (!gbody.contains("directory = *")) {
                String add = (gbody.isEmpty() || gbody.endsWith("\n") ? "" : "\n")
                        + "[safe]\n\tdirectory = *\n";
                try (FileWriter w = new FileWriter(gc, true)) {
                    w.write(add);
                }
                log.line("[env] git 安全目录已放开（safe.directory=*）");
            }
        } catch (Throwable e) {
            log.line("[env] git 配置失败: " + e);
        }

        File[] pys = new File(dest, "usr/lib").listFiles((d, n) -> n.startsWith("python3."));
        if (pys != null) {
            for (File p : pys) {
                File em = new File(p, "EXTERNALLY-MANAGED");
                if (em.exists() && em.delete()) log.line("[env] 已删 " + p.getName() + "/EXTERNALLY-MANAGED");
            }
        }
    }

    /**
     * 覆盖写配置文件。Debian 镜像里 /etc/resolv.conf 常是指向 systemd stub 的悬空软链接，
     * 直接写会 ENOENT，必须先删链接再建普通文件。内容一致就跳过，避免每轮都动盘。
     */
    static String fixFile(File f, String content, String label) {
        try {
            boolean link = Files.isSymbolicLink(f.toPath());
            if (f.exists() || link) {
                String old = f.isFile()
                        ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : "";
                if (!link && content.equals(old)) return "";
                Files.deleteIfExists(f.toPath());
            }
            File parent = f.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                return "[env] " + label + " 失败: 无法创建目录 " + parent;
            }
            try (FileWriter w = new FileWriter(f)) {
                w.write(content);
            }
            return "[env] " + label + " 已写入";
        } catch (Throwable e) {
            return "[env] " + label + " 失败: " + e;
        }
    }

    /** 目录占用（递归求和），用于环境页展示 */
    static long sizeOf(File dir) {
        return sizeOf(dir, 0, new java.util.HashSet<String>());
    }

    /**
     * 带护栏的递归求和：限深、跳过软链接、按规范路径去重。
     * 之前直接递归会在 guest 跑起来后（/proc、/sys 挂进 rootfs，或上传目录里有软链接回环）
     * 一路递归到底把栈撑爆，整机 SIGABRT 闪退。
     */
    private static long sizeOf(File dir, int depth, java.util.Set<String> seen) {
        if (dir == null || depth > 24) return 0;
        try {
            if (!dir.exists()) return 0;
            if (dir.isFile()) return dir.length();
            if (!seen.add(dir.getCanonicalPath())) return 0;
            File[] kids = dir.listFiles();
            if (kids == null) return 0;
            long sum = 0;
            for (File k : kids) {
                String n = k.getName();
                if (depth == 0 && ("proc".equals(n) || "sys".equals(n) || "dev".equals(n))) continue;
                sum += sizeOf(k, depth + 1, seen);
            }
            return sum;
        } catch (Throwable e) {
            return 0;
        }
    }

    static String human(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(java.util.Locale.US, "%.0f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(java.util.Locale.US, "%.1f MB", mb);
        return String.format(java.util.Locale.US, "%.2f GB", mb / 1024.0);
    }

    static void writeLog(File files, String text) throws IOException {
        Files.write(new File(files, "run.log").toPath(), text.getBytes(StandardCharsets.UTF_8));
    }
}