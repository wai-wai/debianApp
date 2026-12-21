package com.agentos.vmprobe;

import android.content.Context;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 站点的「大文件出口」：8092 端口，只服务 rootfs 里 {@code opt/maccms10/apk/} 这一个目录。
 *
 * <p>为什么不让 nginx（8091）直接送：guest 跑在 probe/ptrace 层里，一次几 MB 的
 * sendfile/read 会把 syscall 队列顶满。实测浏览器点一下 3.68 MB 的 APK，下载完（或刚发完
 * 一个 Range 探测）整站——连首页——几十秒到几分钟全部超时，只能 force-stop 重启 App；
 * curl 单线程没事、6 并发没事、12 并发就死。这个类跑在 Java 层，一条普通 socket 循环写
 * 8 KB，跟 ptrace 无关，几 MB 毫秒级就出去了。
 *
 * <p>协议只做 GET/HEAD，支持 Range（vivo 系浏览器下载器会先发 {@code bytes=0-0} 探一下
 * 再分段拉）。目录外一律 403，不做目录列表。
 */
public final class ApkServer {

    /** 换端口记得同步 site/nginx/maccms.conf 里的 302，以及站点上的下载链接 */
    static final int PORT = 8092;

    private static volatile boolean started;
    private static File dir;
    private static Context appCtx;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);

    private ApkServer() {
    }

    static synchronized void start(Context ctx) {
        if (started) return;
        started = true;
        appCtx = ctx.getApplicationContext();
        dir = new File(ctx.getFilesDir(), "rootfs/opt/maccms10/apk");
        Thread t = new Thread(ApkServer::loop, "apk-server");
        t.setDaemon(true);
        t.start();
    }

    /**
     * 3.4.34：把自己这个 APK 放进站点的 {@code apk/} 目录，并把下载页刷成当前版本。
     *
     * <p>之前每次发版都要手工往设备里塞包，站点的 {@code /apk/agentos.apk} 一直是 404，
     * 给第三台机器装包只能靠 Gitee Release（匿名下载 403）。改成装完 App 自己复制一份：
     * 谁连上站点，打开 {@code /down.html} 就能下到当前这版。
     *
     * <p>只在站点装过（{@code opt/maccms10} 存在）时动手，版本号没变就不重复复制 3.7 MB。
     */
    static void syncSelf(Context ctx) {
        try {
            File site = new File(ctx.getFilesDir(), "rootfs/opt/maccms10");
            if (!site.isDirectory()) return;
            File d = new File(site, "apk");
            if (!d.isDirectory() && !d.mkdirs()) return;

            int vc = 0;
            String vn = "";
            try {
                android.content.pm.PackageInfo pi = ctx.getPackageManager()
                        .getPackageInfo(ctx.getPackageName(), 0);
                vc = pi.versionCode;
                vn = String.valueOf(pi.versionName);
            } catch (Throwable ignored) {
            }
            String stamp = vc + "|" + vn;
            File ver = new File(d, "agentos.ver");
            String old = ver.isFile() ? readSmall(ver) : null;
            File dst = new File(d, "agentos.apk");
            if (old == null || !old.trim().equals(stamp) || !dst.isFile()) {
                copyFile(new File(ctx.getPackageCodePath()), dst);
                writeText(ver, stamp);
            }
            long size = dst.length();
            String human = String.format(Locale.ROOT, "%.1f MB", size / 1024.0 / 1024.0);
            writeText(new File(site, "down.json"),
                    "{\"versionName\":\"" + vn + "\",\"versionCode\":" + vc
                            + ",\"size\":" + size + ",\"sizeHuman\":\"" + human + "\"}");
            copyAsset(ctx, "apk/down.html", new File(site, "down.html"));
        } catch (Throwable ignored) {
        }
    }

    private static String readSmall(File f) {
        try (InputStream in = new java.io.FileInputStream(f)) {
            byte[] b = new byte[(int) Math.min(f.length(), 200)];
            int n = in.read(b);
            return n <= 0 ? null : new String(b, 0, n, "UTF-8");
        } catch (Throwable e) {
            return null;
        }
    }

    private static void copyFile(File src, File dst) throws IOException {
        try (InputStream in = new BufferedInputStream(new java.io.FileInputStream(src));
             OutputStream out = new BufferedOutputStream(new java.io.FileOutputStream(dst), 64 * 1024)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        dst.setReadable(true, false);
    }

    private static void writeText(File f, String text) throws IOException {
        try (OutputStream out = new java.io.FileOutputStream(f)) {
            out.write(text.getBytes("UTF-8"));
        }
        f.setReadable(true, false);
    }

    private static void copyAsset(Context ctx, String name, File dst) {
        try (InputStream in = ctx.getAssets().open(name);
             OutputStream out = new BufferedOutputStream(new java.io.FileOutputStream(dst), 16 * 1024)) {
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            dst.setReadable(true, false);
        } catch (Throwable ignored) {
        }
    }

    private static void loop() {
        ServerSocket ss = null;
        /* 3.4.34：起服务的同时把当前版本同步进站点 apk/ 目录（站点没装就什么也不做） */
        try {
            if (appCtx != null) syncSelf(appCtx);
        } catch (Throwable ignored) {
        }
        while (true) {
            try {
                if (ss == null) {
                    ss = new ServerSocket();
                    ss.setReuseAddress(true);
                    ss.bind(new InetSocketAddress(PORT), 16);
                }
                final Socket s = ss.accept();
                POOL.execute(() -> serve(s));
            } catch (Throwable e) {
                try {
                    if (ss != null) ss.close();
                } catch (Throwable ignored) {
                }
                ss = null;
                // 端口被别人占了（老进程没退干净）就等一会儿再绑，别空转
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    private static void serve(Socket s) {
        try {
            s.setSoTimeout(15000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = new BufferedOutputStream(s.getOutputStream(), 32 * 1024);
            String head = readHead(in);
            if (head == null) return;
            String[] lines = head.split("\r\n");
            if (lines.length == 0) return;
            String[] req = lines[0].split(" ");
            if (req.length < 2) return;
            String method = req[0].toUpperCase(Locale.ROOT);
            String target = req[1];

            int q = target.indexOf('?');
            if (q >= 0) target = target.substring(0, q);
            String path;
            try {
                path = URLDecoder.decode(target, "UTF-8");
            } catch (Throwable e) {
                path = target;
            }

            File f = resolve(path);
            if (f == null) {
                sendText(out, 403, "只提供 /apk/ 下的文件");
                return;
            }
            if (!f.isFile()) {
                sendText(out, 404, "没有这个文件");
                return;
            }

            long size = f.length();
            long start = 0;
            long end = size - 1;
            boolean partial = false;
            String range = header(lines, "range");
            if (range != null && range.toLowerCase(Locale.ROOT).startsWith("bytes=")) {
                String spec = range.substring(6).trim();
                int dash = spec.indexOf('-');
                if (dash >= 0) {
                    try {
                        String a = spec.substring(0, dash).trim();
                        String b = spec.substring(dash + 1).trim();
                        if (a.isEmpty()) {
                            long n = Long.parseLong(b);
                            start = Math.max(0, size - n);
                            end = size - 1;
                        } else {
                            start = Long.parseLong(a);
                            end = b.isEmpty() ? size - 1 : Long.parseLong(b);
                        }
                        partial = true;
                    } catch (NumberFormatException ignored) {
                        start = 0;
                        end = size - 1;
                        partial = false;
                    }
                }
            }
            if (start < 0) start = 0;
            if (end > size - 1) end = size - 1;
            if (size == 0 || start > end || start >= size) {
                out.write(("HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */"
                        + size + "\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                out.flush();
                return;
            }

            long len = end - start + 1;
            StringBuilder h = new StringBuilder(256);
            h.append(partial ? "HTTP/1.1 206 Partial Content\r\n" : "HTTP/1.1 200 OK\r\n");
            h.append("Content-Type: application/vnd.android.package-archive\r\n");
            h.append("Content-Length: ").append(len).append("\r\n");
            h.append("Accept-Ranges: bytes\r\n");
            if (partial) h.append("Content-Range: bytes ").append(start).append('-').append(end)
                    .append('/').append(size).append("\r\n");
            h.append("Content-Disposition: attachment; filename=\"").append(f.getName()).append("\"\r\n");
            h.append("Cache-Control: no-cache\r\n");
            h.append("Connection: close\r\n\r\n");
            out.write(h.toString().getBytes("UTF-8"));
            out.flush();
            if ("HEAD".equals(method)) return;

            RandomAccessFile raf = new RandomAccessFile(f, "r");
            try {
                raf.seek(start);
                byte[] buf = new byte[64 * 1024];
                long left = len;
                while (left > 0) {
                    int want = (int) Math.min(buf.length, left);
                    int n = raf.read(buf, 0, want);
                    if (n < 0) break;
                    out.write(buf, 0, n);
                    left -= n;
                }
                out.flush();
            } finally {
                try {
                    raf.close();
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                s.close();
            } catch (Throwable ignored) {
            }
        }
    }

    /** 只允许 {@code /apk/<单层文件名>}；其余（含 ../、子目录）一律拒绝 */
    private static File resolve(String path) {
        final String prefix = "/apk/";
        if (dir == null || path == null || !path.startsWith(prefix)) return null;
        String name = path.substring(prefix.length());
        if (name.isEmpty() || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0) return null;
        if (name.equals(".") || name.equals("..")) return null;
        File f = new File(dir, name);
        try {
            if (!f.getCanonicalPath().startsWith(dir.getCanonicalPath() + File.separator)) return null;
        } catch (IOException e) {
            return null;
        }
        return f;
    }

    private static String readHead(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder(256);
        int state = 0;
        while (sb.length() < 8192) {
            int c = in.read();
            if (c < 0) return sb.length() == 0 ? null : sb.toString();
            sb.append((char) c);
            if (c == '\r') {
                if (state == 0) state = 1;
                else if (state == 2) state = 3;
            } else if (c == '\n') {
                if (state == 1) state = 2;
                else if (state == 3) return sb.toString();
            } else {
                state = 0;
            }
        }
        return sb.toString();
    }

    private static String header(String[] lines, String name) {
        for (int i = 1; i < lines.length; i++) {
            int c = lines[i].indexOf(':');
            if (c <= 0) continue;
            if (lines[i].substring(0, c).trim().equalsIgnoreCase(name)) {
                return lines[i].substring(c + 1).trim();
            }
        }
        return null;
    }

    private static void sendText(OutputStream out, int code, String msg) throws IOException {
        byte[] body = msg.getBytes("UTF-8");
        String h = "HTTP/1.1 " + code + " X\r\nContent-Type: text/plain; charset=utf-8\r\n"
                + "Content-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
        out.write(h.getBytes("UTF-8"));
        out.write(body);
        out.flush();
    }
}
