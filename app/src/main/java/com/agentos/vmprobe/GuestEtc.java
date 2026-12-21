package com.agentos.vmprobe;

import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * rootfs 的 /etc/group 补丁。
 *
 * 我们以 Android 应用身份（uid 10242、gid 10242 + 一堆 3003/3009 之类的附加组）跑 Debian 用户态，
 * 而 Debian 的 /etc/group 里根本没有这些 gid。glibc 的 id / groups 遇到查不到名字的 gid 就会往
 * stderr 刷 "cannot find name for group ID 3003"，而 /etc/profile 第一行恰好就是 id -u —— 于是每次
 * 开终端都先来一串噪声。
 *
 * 这里在启动时把当前进程的 gid 全部补进 /etc/group（名字用 aid_<gid>），幂等、只做一次。
 */
final class GuestEtc {

    private GuestEtc() {
    }

    /** 读取 /proc/self/status 里当前的附加组，和 rootfs/etc/group 对比后补齐。 */
    static int ensureGroupNames(File rootfs) {
        if (rootfs == null) return 0;
        File groupFile = new File(rootfs, "etc/group");
        if (!groupFile.isFile()) return 0;

        Set<Integer> known = new HashSet<>();
        List<String> lines = new ArrayList<>();
        try (RandomAccessFile raf = new RandomAccessFile(groupFile, "r")) {
            String line;
            while ((line = raf.readLine()) != null) {
                // RandomAccessFile.readLine 按 latin1 读，group 文件本来就是 ASCII，够用
                lines.add(line);
                String[] f = line.split(":");
                if (f.length >= 3) {
                    try {
                        known.add(Integer.parseInt(f[2].trim()));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        } catch (Throwable e) {
            return 0;
        }

        List<Integer> mine = currentGids();
        StringBuilder add = new StringBuilder();
        int added = 0;
        for (int gid : mine) {
            if (known.contains(gid)) continue;
            known.add(gid);
            add.append("aid_").append(gid).append(":x:").append(gid).append(":\n");
            added++;
        }
        if (added == 0) return 0;

        try (FileOutputStream fos = new FileOutputStream(groupFile, true)) {
            fos.write(add.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Throwable e) {
            return 0;
        }
        return added;
    }

    private static List<Integer> currentGids() {
        List<Integer> out = new ArrayList<>();
        File status = new File("/proc/self/status");
        try (RandomAccessFile raf = new RandomAccessFile(status, "r")) {
            String line;
            while ((line = raf.readLine()) != null) {
                if (!line.startsWith("Groups:")) continue;
                String[] parts = line.substring(7).trim().split("\\s+");
                for (String p : parts) {
                    try {
                        out.add(Integer.parseInt(p));
                    } catch (NumberFormatException ignored) {
                    }
                }
                break;
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}