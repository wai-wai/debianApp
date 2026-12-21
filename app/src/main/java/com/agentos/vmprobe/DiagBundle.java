package com.agentos.vmprobe;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.DisplayMetrics;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

/**
 * 一键诊断包：把「复现一次问题」需要的信息全塞进一个 txt，用户直接发回来就能定位。
 * 内容全部是可读文本，不上传、不联网。写入优先走 MediaStore 的 Download（不需要权限，
 * 文件管理器能直接看到），失败再退化到应用自己的外部目录。
 */
final class DiagBundle {

    private DiagBundle() {
    }

    /** 打包结果：文本本体 + 落在哪。visiblePath 为空说明只有私有副本（文件管理器看不到） */
    static final class Result {
        final String name;
        final byte[] data;
        final String visiblePath;
        final String privatePath;

        Result(String name, byte[] data, String visiblePath, String privatePath) {
            this.name = name;
            this.data = data;
            this.visiblePath = visiblePath;
            this.privatePath = privatePath;
        }

        boolean visible() {
            return visiblePath != null;
        }
    }

    static Result build(Context ctx, File filesDir, String nativeDiag, String uiLog) {
        StringBuilder sb = new StringBuilder(64 * 1024);
        String ts = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());

        header(sb, ctx, ts);
        envSection(sb, filesDir);
        tasksSection(sb, filesDir);
        termSection(sb, filesDir);
        runLogSection(sb, filesDir);
        sb.append("===== UI 日志（最近 300 行）=====\n").append(tail(uiLog, 300)).append('\n');
        sb.append("===== native 自检 =====\n").append(nativeDiag == null ? "(无)\n" : nativeDiag).append('\n');
        sb.append("===== END =====\n");

        byte[] data = sb.toString().getBytes(StandardCharsets.UTF_8);
        String name = "agentos-diag-" + ts + ".txt";

        // 应用私有目录里永远留一份（保证不丢），再尝试写到用户看得见的地方
        String copy = saveToDir(new File(filesDir, "diag"), name, data);
        String shown = saveToDownloads(ctx, name, data);
        if (shown == null) shown = saveToPublicDownloads(name, data);
        return new Result(name, data, shown, copy);
    }

    /** 老系统 / 厂商 ROM 的兜底：直接写公共下载目录（targetSdk 28 + legacy 存储时可用） */
    private static String saveToPublicDownloads(String name, byte[] data) {
        try {
            File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (dir == null) return null;
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            File out = new File(dir, name);
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(data);
            }
            return out.getAbsolutePath();
        } catch (Throwable t) {
            return null;
        }
    }

    private static void header(StringBuilder sb, Context ctx, String ts) {
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        sb.append("===== AgentOS Debian 诊断包 =====\n");
        sb.append("生成时间   ").append(ts).append('\n');
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            sb.append("版本       ").append(pi.versionName).append(" (").append(pi.versionCode).append(")\n");
        } catch (Throwable ignored) {
        }
        sb.append("包名       ").append(ctx.getPackageName()).append('\n');
        sb.append("机型       ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        sb.append("系统       Android ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("ABI        ").append(Arrays.toString(Build.SUPPORTED_ABIS)).append('\n');
        sb.append("屏幕       ").append(dm.widthPixels).append('x').append(dm.heightPixels)
                .append(" @").append(dm.densityDpi).append("dpi\n");
        sb.append("内核       ").append(readFile("/proc/version", 1).trim()).append('\n');
        sb.append("SELinux    ").append(readFile("/sys/fs/selinux/enforce", 1).trim()).append('\n');
        sb.append('\n');
    }

    private static void envSection(StringBuilder sb, File filesDir) {
        sb.append("===== 环境 =====\n");
        File rootfs = new File(filesDir, "rootfs");
        sb.append("rootfs     ").append(rootfs.exists() ? "存在" : "缺失").append('\n');
        if (rootfs.exists()) {
            long[] sz = dirSize(rootfs);
            sb.append("占用       ").append(sz[0] / 1024 / 1024).append(" MB / ").append(sz[1]).append(" 个文件\n");
            sb.append("debian_version  ").append(readFile(new File(rootfs, "etc/debian_version").getAbsolutePath(), 1).trim()).append('\n');
            sb.append("hostname   ").append(readFile(new File(rootfs, "etc/hostname").getAbsolutePath(), 1).trim()).append('\n');
            sb.append("os-release:\n").append(readFile(new File(rootfs, "etc/os-release").getAbsolutePath(), 12));
            sb.append("sources.list:\n").append(grepNoComment(new File(rootfs, "etc/apt/sources.list"), 6));
        }
        File tgz = new File(filesDir, "rootfs.tar.gz");
        sb.append("镜像       ").append(tgz.exists() ? (tgz.length() / 1024 / 1024 + " MB") : "缺失").append('\n');
        sb.append('\n');
    }

    private static void tasksSection(StringBuilder sb, File filesDir) {
        sb.append("===== 任务历史（index.tsv 前 60 行，倒序）=====\n");
        sb.append(head(readFile(new File(filesDir, "tasks/index.tsv").getAbsolutePath(), 2000), 60));
        sb.append('\n');

        File[] outs = new File(filesDir, "tasks").listFiles((d, n) -> n.endsWith(".out"));
        if (outs == null || outs.length == 0) {
            sb.append("(还没有任务输出)\n\n");
            return;
        }
        Arrays.sort(outs, Comparator.comparingLong(File::lastModified).reversed());
        int n = Math.min(3, outs.length);
        for (int i = 0; i < n; i++) {
            File f = outs[i];
            sb.append("----- 任务输出 ").append(f.getName())
                    .append("（").append(f.length()).append(" B，最后 120 行）-----\n");
            sb.append(tail(readFile(f.getAbsolutePath(), 200000), 120)).append('\n');
        }
        sb.append('\n');
    }

    private static void termSection(StringBuilder sb, File filesDir) {
        File f = new File(filesDir, "term.out");
        sb.append("===== 终端会话（term.out 最后 200 行）=====\n");
        if (!f.exists()) {
            sb.append("(没有终端记录)\n\n");
            return;
        }
        sb.append(tail(readFile(f.getAbsolutePath(), 300000), 200)).append('\n');
        sb.append('\n');
    }

    private static void runLogSection(StringBuilder sb, File filesDir) {
        sb.append("===== 应用日志（app.log 最后 400 行）=====\n");
        File f = new File(filesDir, "app.log");
        sb.append(f.exists() ? tail(readFile(f.getAbsolutePath(), 600000), 400) : "(没有 app.log)\n");
        sb.append('\n');

        File old = new File(filesDir, "app.log.1");
        if (old.exists()) {
            sb.append("===== 上一轮日志（app.log.1 最后 150 行）=====\n");
            sb.append(tail(readFile(old.getAbsolutePath(), 600000), 150)).append('\n');
        }

        File run = new File(filesDir, "run.log");
        if (run.exists()) {
            sb.append("===== 安装/解包日志（run.log 最后 200 行）=====\n");
            sb.append(tail(readFile(run.getAbsolutePath(), 300000), 200)).append('\n');
        }
        sb.append('\n');
    }

    /** 优先放进「下载」目录：不需要存储权限，文件管理器里能直接看到并分享 */
    private static String saveToDownloads(Context ctx, String name, byte[] data) {
        return saveToDownloads(ctx, name, "text/plain", data);
    }

    /** 3.4.92：给日志 zip 等非文本文件用——指定 MIME，失败退化到公共下载/返回 null */
    static String saveDownloads(Context ctx, String name, String mime, byte[] data) {
        String shown = saveToDownloads(ctx, name, mime, data);
        if (shown == null) shown = saveToPublicDownloads(name, data);
        return shown;
    }

    private static String saveToDownloads(Context ctx, String name, String mime, byte[] data) {
        if (Build.VERSION.SDK_INT < 29) return null;
        Uri uri = null;
        try {
            ContentResolver cr = ctx.getContentResolver();
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
            cv.put(MediaStore.Downloads.MIME_TYPE, mime);
            cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) return null;
            try (OutputStream os = cr.openOutputStream(uri)) {
                if (os == null) return null;
                os.write(data);
            }
            return "下载/" + name;
        } catch (Throwable t) {
            if (uri != null) {
                try {
                    ctx.getContentResolver().delete(uri, null, null);
                } catch (Throwable ignored) {
                }
            }
            return null;
        }
    }

    private static String saveToDir(File dir, String name, byte[] data) {
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        File out = new File(dir, name);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(data);
            return out.getAbsolutePath();
        } catch (Throwable t) {
            return null;
        }
    }

    private static long[] dirSize(File dir) {
        long total = 0, count = 0;
        File[] kids = dir.listFiles();
        if (kids == null) return new long[]{0, 0};
        for (File k : kids) {
            if (k.isDirectory()) {
                long[] sub = dirSize(k);
                total += sub[0];
                count += sub[1];
            } else {
                total += k.length();
                count++;
            }
        }
        return new long[]{total, count};
    }

    private static String readFile(String path, int maxLines) {
        File f = new File(path);
        if (!f.exists() || !f.canRead()) return "(读不到 " + path + ")";
        StringBuilder sb = new StringBuilder();
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
        } catch (Throwable t) {
            return "(读失败 " + t + ")";
        }
        return head(sb.toString(), maxLines);
    }

    private static String grepNoComment(File f, int maxLines) {
        if (!f.exists()) return "(无 sources.list)\n";
        StringBuilder sb = new StringBuilder();
        int kept = 0;
        for (String line : readFile(f.getAbsolutePath(), 400).split("\n")) {
            String s = line.trim();
            if (s.isEmpty() || s.startsWith("#")) continue;
            sb.append(s).append('\n');
            if (++kept >= maxLines) break;
        }
        return sb.length() == 0 ? "(空)\n" : sb.toString();
    }

    private static String head(String s, int n) {
        if (s == null) return "";
        String[] lines = s.split("\n", -1);
        if (lines.length <= n) return s;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(lines[i]).append('\n');
        sb.append("…（还有 ").append(lines.length - n).append(" 行）\n");
        return sb.toString();
    }

    private static String tail(String s, int n) {
        if (s == null) return "";
        String[] lines = s.split("\n", -1);
        if (lines.length <= n) return s;
        StringBuilder sb = new StringBuilder("…（前 ").append(lines.length - n).append(" 行省略）\n");
        for (int i = lines.length - n; i < lines.length; i++) sb.append(lines[i]).append('\n');
        return sb.toString();
    }

    /** 供未来用：把字节流写进诊断包（现在没用到，保留签名避免误删） */
    static void appendStream(StringBuilder sb, String title, InputStream in) throws Exception {
        sb.append("===== ").append(title).append(" =====\n");
        byte[] buf = new byte[4096];
        int n;
        StringBuilder tmp = new StringBuilder();
        while ((n = in.read(buf)) > 0) tmp.append(new String(buf, 0, n, StandardCharsets.UTF_8));
        sb.append(tail(tmp.toString(), 200)).append('\n');
    }

    static InputStream bytes(byte[] b) {
        return new ByteArrayInputStream(b);
    }
}