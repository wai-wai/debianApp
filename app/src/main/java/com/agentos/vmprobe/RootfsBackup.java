package com.agentos.vmprobe;

import android.system.Os;
import android.system.StructStat;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.zip.Deflater;
import java.util.zip.GZIPOutputStream;

/**
 * rootfs 整包备份 / 恢复。
 *
 * <p>解包后的 rootfs 有 900 MB、上万个文件，一旦装包把 dpkg 状态搞坏，只能从 148 MB 的
 * 原始镜像重建——先前 apt 装的 250 多个包全部白装。这里把当前 rootfs 打成
 * ustar(+GNU longname) + gzip（最快档压缩）的 tar.gz 放进 files/backups/，
 * 恢复时清空 rootfs 再用 {@link Rootfs#extract} 解回来，路径与符号链接规则和首装完全一致。
 */
final class RootfsBackup {

    interface Log {
        void line(String s);
    }

    static final String DIR = "backups";

    private RootfsBackup() {
    }

    static File dir(File files) {
        File d = new File(files, DIR);
        if (!d.exists() && !d.mkdirs()) {
            // 创建失败也返回路径，后续写文件会报出真实原因
        }
        return d;
    }

    /** 现有备份，新的在前 */
    static List<File> list(File files) {
        File[] arr = dir(files).listFiles((d, n) -> n.endsWith(".tar.gz"));
        List<File> out = new ArrayList<>();
        if (arr != null) out.addAll(Arrays.asList(arr));
        out.sort((a, b) -> b.getName().compareTo(a.getName()));
        return out;
    }

    /** 打包整个 rootfs；返回生成的 tar.gz。阻塞，放后台线程 */
    static File create(File files, Log log) throws IOException {
        File root = new File(files, "rootfs");
        if (!root.isDirectory()) throw new IOException("rootfs 还没解包");

        String stamp = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date());
        File out = new File(dir(files), "rootfs-" + stamp + ".tar.gz");
        long t0 = System.currentTimeMillis();
        final long[] bytes = {0};
        final int[] count = {0};
        final Path base = root.toPath();
        final File tmp = new File(out.getAbsolutePath() + ".part");

        try (OutputStream fos = new BufferedOutputStream(new FileOutputStream(tmp), 1 << 20);
             GZIPOutputStream gz = new GZIPOutputStream(fos, 1 << 20) {
                 {
                     def.setLevel(Deflater.BEST_SPEED);   // 900 MB 走最快档，别让手机烫起来
                 }
             }) {
            Files.walkFileTree(base, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult preVisitDirectory(Path p, BasicFileAttributes a)
                        throws IOException {
                    if (!p.equals(base)) {
                        writeEntry(gz, base, p, true, bytes);
                        count[0]++;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path p, BasicFileAttributes a) throws IOException {
                    writeEntry(gz, base, p, false, bytes);
                    count[0]++;
                    if ((count[0] & 1023) == 0) {
                        log.line("[backup] " + count[0] + " 项 · 已读 " + (bytes[0] >> 20) + " MB");
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path p, IOException e) {
                    log.line("[backup] 跳过 " + p + ": " + e.getMessage());
                    return FileVisitResult.CONTINUE;
                }
            });
            gz.write(new byte[1024]);      // 两个空块收尾
        } catch (IOException | RuntimeException e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw e;
        }
        if (out.exists()) //noinspection ResultOfMethodCallIgnored
            out.delete();
        if (!tmp.renameTo(out)) throw new IOException("重命名失败: " + tmp);
        log.line("[backup] 完成 " + out.getName() + " · " + Env.human(out.length())
                + " · " + count[0] + " 项 · " + (System.currentTimeMillis() - t0) + " ms");
        return out;
    }

    /** 用备份覆盖当前 rootfs。阻塞，放后台线程 */
    static void restore(File files, File tarGz, Log log) throws IOException {
        if (tarGz == null || !tarGz.isFile()) throw new IOException("备份文件不存在");
        File root = new File(files, "rootfs");
        log.line("[restore] 清空当前 rootfs（" + Env.human(Env.sizeOf(root)) + "）…");
        deleteTree(root);
        log.line("[restore] 解包 " + tarGz.getName() + "（" + Env.human(tarGz.length()) + "）…");
        Rootfs.extract(tarGz, root, log::line);
        // 换机/换源后 DNS、apt 源、pip 配置都得重新校准，和首装走同一套
        Env.config(root, log::line);
        GuestEtc.ensureGroupNames(root);
        log.line("[restore] 完成 · " + Env.human(Env.sizeOf(root)));
    }

    static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        // 软链只删链接本身：rootfs 里 /bin→usr/bin 一旦跟进就会把目标目录清掉
        try {
            android.system.StructStat st = android.system.Os.lstat(f.getAbsolutePath());
            if (android.system.OsConstants.S_ISLNK(st.st_mode)
                    || !android.system.OsConstants.S_ISDIR(st.st_mode)) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
                return;
            }
        } catch (Throwable ignored) {
        }
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    // ---------------- ustar 写入 ----------------

    private static void writeEntry(OutputStream out, Path base, Path p, boolean dir,
                                   long[] bytes) throws IOException {
        String name = base.relativize(p).toString().replace(File.separatorChar, '/');
        StructStat st = null;
        try {
            st = Os.lstat(p.toString());
        } catch (Throwable ignored) {
        }
        int mode = st != null ? st.st_mode & 07777 : (dir ? 0755 : 0644);
        long size = 0;
        char type = '0';
        String link = "";

        if (dir) {
            type = '5';
        } else if (st != null && (st.st_mode & 0170000) == 0120000) {
            type = '2';
            try {
                link = Files.readSymbolicLink(p).toString();
            } catch (Throwable ignored) {
            }
            if (link.length() > 99) link = link.substring(0, 99);   // 超长链接地址极少见，截断保命
        } else {
            try {
                size = Files.size(p);
            } catch (Throwable ignored) {
            }
        }

        // 名字超过 100 字节：先写一个 GNU longname 条目，extract 端认 'L'
        if (name.length() > 100) {
            byte[] data = (name + "\0").getBytes(StandardCharsets.UTF_8);
            out.write(header("././@LongLink", 0, data.length, 'L', ""));
            out.write(data);
            pad(out, data.length);
        }

        String shortName = name.length() > 100 ? name.substring(name.length() - 100) : name;
        out.write(header(shortName, mode, size, type, link));

        if (type == '0' && size > 0) {
            byte[] buf = new byte[65536];
            try (InputStream in = new FileInputStream(p.toFile())) {
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            bytes[0] += size;
            pad(out, size);
        }
    }

    private static void pad(OutputStream out, long size) throws IOException {
        int p = (int) ((512 - (size % 512)) % 512);
        if (p > 0) out.write(new byte[p]);
    }

    private static byte[] header(String name, int mode, long size, char type, String link) {
        byte[] b = new byte[512];
        putStr(b, 0, 100, name);
        putOctal(b, 100, 8, mode & 07777);
        putOctal(b, 108, 8, 0);                    // uid
        putOctal(b, 116, 8, 0);                    // gid
        putOctal(b, 124, 12, size);
        putOctal(b, 136, 12, System.currentTimeMillis() / 1000);
        for (int i = 148; i < 156; i++) b[i] = ' ';
        b[156] = (byte) type;
        putStr(b, 157, 100, link);
        putStr(b, 257, 6, "ustar");
        b[262] = 0;
        putStr(b, 263, 2, "00");
        putStr(b, 265, 32, "root");
        putStr(b, 297, 32, "root");
        int sum = 0;
        for (byte v : b) sum += v & 0xff;
        // 校验和字段的惯例：6 位八进制 + NUL + 空格
        String oct = String.format(Locale.US, "%06o", sum);
        for (int i = 0; i < 6; i++) b[148 + i] = (byte) oct.charAt(i);
        b[154] = 0;
        b[155] = ' ';
        return b;
    }

    private static void putStr(byte[] b, int off, int len, String s) {
        byte[] d = s.getBytes(StandardCharsets.UTF_8);
        int n = Math.min(len, d.length);
        System.arraycopy(d, 0, b, off, n);
    }

    private static void putOctal(byte[] b, int off, int len, long v) {
        String s = Long.toOctalString(v);
        int digits = len - 1;                          // 留一位给结尾的 NUL/空格
        while (s.length() < digits) s = "0" + s;
        if (s.length() > digits) s = s.substring(s.length() - digits);
        byte[] d = s.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(d, 0, b, off, d.length);
        b[off + len - 1] = 0;
    }
}