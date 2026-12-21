package com.agentos.vmprobe;

import android.system.Os;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * 极简 tar.gz 解包器（支持 ustar / GNU longname / PAX）。
 * 关键点：归档里的绝对符号链接会被改写成相对链接，否则解到 Android 私有目录后
 * /lib/xxx 会被解析到宿主根目录而失效。
 */
public final class Rootfs {

    public interface Log {
        void onLine(String line);
    }

    private Rootfs() {
    }

    public static void extract(File tarGz, File dest, Log log) throws IOException {
        Path root = dest.toPath();
        Files.createDirectories(root);

        String paxPath = null, paxLink = null, gnuName = null, gnuLink = null;
        long paxSize = -1;
        int entries = 0;

        try (InputStream raw = new FileInputStream(tarGz);
             InputStream in = new BufferedInputStream(new GZIPInputStream(raw, 1 << 16), 1 << 20)) {

            byte[] hdr = new byte[512];
            while (true) {
                if (!readFully(in, hdr)) break;
                if (isZero(hdr)) {
                    if (!readFully(in, hdr) || isZero(hdr)) break;
                }

                String name = cstr(hdr, 0, 100);
                int mode = (int) parseOctal(hdr, 100, 8);
                long size = parseOctal(hdr, 124, 12);
                int type = hdr[156] & 0xff;
                String link = cstr(hdr, 157, 100);
                String prefix = cstr(hdr, 345, 155);

                if (type == 'x' || type == 'g') {
                    byte[] data = readData(in, size);
                    String text = new String(data, StandardCharsets.UTF_8);
                    for (String rec : text.split("\n")) {
                        int sp = rec.indexOf(' ');
                        if (sp <= 0) continue;
                        String kv = rec.substring(sp + 1);
                        int eq = kv.indexOf('=');
                        if (eq < 0) continue;
                        String k = kv.substring(0, eq);
                        String v = kv.substring(eq + 1);
                        if ("path".equals(k)) paxPath = v;
                        else if ("linkpath".equals(k)) paxLink = v;
                        else if ("size".equals(k)) paxSize = Long.parseLong(v.trim());
                    }
                    if (type == 'g') {
                        paxPath = null;
                        paxLink = null;
                        paxSize = -1;
                    }
                    continue;
                }
                if (type == 'L') {
                    gnuName = new String(readData(in, size), StandardCharsets.UTF_8).replace("\0", "").trim();
                    continue;
                }
                if (type == 'K') {
                    gnuLink = new String(readData(in, size), StandardCharsets.UTF_8).replace("\0", "").trim();
                    continue;
                }

                if (!prefix.isEmpty() && !name.startsWith("/")) {
                    name = prefix + "/" + name;
                }
                if (paxPath != null) name = paxPath;
                else if (gnuName != null) name = gnuName;
                if (paxSize >= 0) size = paxSize;

                String linkTarget = paxLink != null ? paxLink : (gnuLink != null ? gnuLink : link);

                paxPath = null;
                paxLink = null;
                paxSize = -1;
                gnuName = null;
                gnuLink = null;

                if (name.isEmpty()) continue;
                while (name.startsWith("./")) name = name.substring(2);
                if (name.isEmpty() || ".".equals(name)) continue;

                Path out = root.resolve(name);
                if (!out.normalize().startsWith(root)) {
                    log.onLine("[extract] skip unsafe entry: " + name);
                    skipData(in, size);
                    continue;
                }

                try {
                    if (type == '5' || name.endsWith("/")) {
                        Files.createDirectories(out);
                        chmod(out, mode);
                        skipData(in, size);
                    } else if (type == '2') {
                        Files.createDirectories(out.getParent());
                        Files.deleteIfExists(out);
                        Files.createSymbolicLink(out, Paths.get(relativize(root, out, linkTarget)));
                    } else if (type == '1') {
                        Files.createDirectories(out.getParent());
                        Path src = root.resolve(linkTarget);
                        if (Files.exists(src)) {
                            Files.copy(src, out, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        }
                        skipData(in, size);
                    } else {
                        Files.createDirectories(out.getParent());
                        try (OutputStream os = new FileOutputStream(out.toFile())) {
                            copyExact(in, os, size);
                        }
                        if ((mode & 0111) != 0) {
                            //noinspection ResultOfMethodCallIgnored
                            out.toFile().setExecutable(true, false);
                        }
                        // Android 应用进程默认 umask 0077，只靠 open() 会把 644/755 落成 600/700
                        chmod(out, mode);
                        skipPadding(in, size);
                    }
                } catch (Exception e) {
                    log.onLine("[extract] " + name + " -> " + e);
                    skipData(in, size);
                }

                entries++;
                if (entries % 500 == 0) log.onLine("[extract] entries=" + entries);
            }
        }
        chmod(root, 0755);
        log.onLine("[extract] done entries=" + entries);
    }

    private static void chmod(Path p, int mode) {
        try {
            Os.chmod(p.toString(), mode & 0777);
        } catch (Throwable ignored) {
        }
    }

    /** 绝对链接目标改为相对，避免解析到宿主根目录 */
    private static String relativize(Path root, Path linkPath, String target) {
        if (!target.startsWith("/")) return target;
        Path parent = linkPath.getParent();
        int depth = 0;
        if (parent != null) {
            Path rel = root.relativize(parent);
            depth = rel.getNameCount();
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < depth; i++) sb.append("../");
        return sb.append(target.substring(1)).toString();
    }

    // ---------------- 冒烟执行 ----------------

    public static List<String> smoke(File rootfs) {
        List<String> out = new ArrayList<>();
        String ld = new File(rootfs, "lib/ld-linux-aarch64.so.1").getAbsolutePath();
        String libPath = new File(rootfs, "usr/lib/aarch64-linux-gnu").getAbsolutePath()
                + ":" + new File(rootfs, "lib/aarch64-linux-gnu").getAbsolutePath();

        out.add(run(new String[]{ld, "--library-path", libPath,
                new File(rootfs, "usr/bin/cat").getAbsolutePath(), "etc/os-release"}, rootfs));
        out.add(run(new String[]{ld, "--library-path", libPath,
                new File(rootfs, "usr/bin/uname").getAbsolutePath(), "-a"}, rootfs));
        out.add(run(new String[]{ld, "--library-path", libPath,
                new File(rootfs, "usr/bin/ls").getAbsolutePath(), "-1", "usr/bin"}, rootfs));
        return out;
    }

    private static String run(String[] cmd, File cwd) {
        StringBuilder sb = new StringBuilder();
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.directory(cwd);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = p.getInputStream().read(buf)) > 0) bos.write(buf, 0, n);
            int code = p.waitFor();
            String text = new String(bos.toByteArray(), StandardCharsets.UTF_8);
            sb.append("exit=").append(code).append('\n').append(text);
        } catch (Exception e) {
            sb.append("FAILED: ").append(e);
        }
        return sb.toString();
    }

    // ---------------- tar 辅助 ----------------

    private static boolean readFully(InputStream in, byte[] buf) throws IOException {
        int off = 0;
        while (off < buf.length) {
            int n = in.read(buf, off, buf.length - off);
            if (n < 0) return false;
            off += n;
        }
        return true;
    }

    private static boolean isZero(byte[] b) {
        for (byte v : b) if (v != 0) return false;
        return true;
    }

    private static String cstr(byte[] b, int off, int len) {
        int end = off;
        while (end < off + len && b[end] != 0) end++;
        return new String(b, off, end - off, StandardCharsets.UTF_8);
    }

    private static long parseOctal(byte[] b, int off, int len) {
        long v = 0;
        for (int i = off; i < off + len; i++) {
            int c = b[i] & 0xff;
            if (c == 0 || c == ' ') continue;
            if (c < '0' || c > '7') break;
            v = v * 8 + (c - '0');
        }
        return v;
    }

    private static byte[] readData(InputStream in, long size) throws IOException {
        byte[] data = new byte[(int) size];
        int off = 0;
        while (off < size) {
            int n = in.read(data, off, (int) size - off);
            if (n < 0) break;
            off += n;
        }
        skipPadding(in, size);
        return data;
    }

    private static void copyExact(InputStream in, OutputStream os, long size) throws IOException {
        byte[] buf = new byte[65536];
        long left = size;
        while (left > 0) {
            int n = in.read(buf, 0, (int) Math.min(buf.length, left));
            if (n < 0) break;
            os.write(buf, 0, n);
            left -= n;
        }
    }

    private static void skipData(InputStream in, long size) throws IOException {
        long left = size;
        while (left > 0) {
            long skip = in.skip(left);
            if (skip <= 0) break;
            left -= skip;
        }
        skipPadding(in, size);
    }

    private static void skipPadding(InputStream in, long size) throws IOException {
        long pad = (512 - (size % 512)) % 512;
        long left = pad;
        while (left > 0) {
            long skip = in.skip(left);
            if (skip <= 0) break;
            left -= skip;
        }
    }
}