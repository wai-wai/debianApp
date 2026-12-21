package com.agentos.vmprobe;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.system.Os;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * 3.5.5 网盘备份：rclone 上传引擎 + WebDAV / S3 目标 + 可选备用目标。
 *
 * <p>为什么不直接在 Java 里实现 WebDAV/S3：rclone 已经覆盖 WebDAV、S3 兼容对象存储、
 * 断点续传/重试、限速和 crypt 端到端加密，并且一个 arm64 静态二进制就能在 guest 里跑。
 * App 只负责管理配置、打包关键数据、组织命令和解析结果。
 *
 * <p>安全约定：WebDAV 密码与 crypt 口令/盐交给 guest 里的 rclone obscure 处理，
 * 命令字符串里不出现明文；配置写在 rootfs 私有路径且 chmod 600；日志不打印密码。
 */
final class CloudBackup {

    interface Log {
        void line(String s);
    }

    static final String PREF = "cloudbackup";
    static final String GUEST_DIR = "/opt/cloudbackup";
    static final String RCLONE_BIN = "/usr/local/bin/rclone";
    static final String RCLONE_ASSET = "rclone/rclone-arm64.bin";
    static final long RCLONE_BIN_SIZE = 77332640L;
    /* 3.5.6：restic 0.20.0 linux-arm64（guest 内运行，仓库通过 rclone 后端访问网盘） */
    static final String RESTIC_BIN = "/usr/local/bin/restic";
    static final String RESTIC_ASSET = "restic/restic-arm64.bin";
    static final long RESTIC_BIN_SIZE = 35979424L;
    static final String RESTIC_PASS_FILE = "/root/.config/agentos/restic.pass";

    static final class Target {
        String type = "webdav"; // webdav | s3
        String url = "";        // WebDAV URL 或 S3 endpoint
        String bucket = "";
        String user = "";       // WebDAV 用户名 或 S3 access_key_id
        String pass = "";       // WebDAV 密码 或 S3 secret_access_key
        String region = "us-east-1";

        boolean valid() {
            String u = trim(url);
            if (u.isEmpty()) return false;
            if ("s3".equals(type)) {
                return !trim(bucket).isEmpty() && !trim(user).isEmpty() && !trim(pass).isEmpty();
            }
            return true;
        }

        String label() {
            if (!valid()) return "未配置";
            if ("s3".equals(type)) return "S3 · " + trim(url) + " / " + trim(bucket);
            return "WebDAV · " + trim(url);
        }

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("type", type);
                o.put("url", url);
                o.put("bucket", bucket);
                o.put("user", user);
                o.put("pass", pass);
                o.put("region", region);
            } catch (Throwable ignored) {
            }
            return o;
        }

        static Target fromJson(JSONObject o) {
            Target t = new Target();
            if (o == null) return t;
            t.type = "s3".equals(o.optString("type")) ? "s3" : "webdav";
            t.url = o.optString("url", "");
            t.bucket = o.optString("bucket", "");
            t.user = o.optString("user", "");
            t.pass = o.optString("pass", "");
            t.region = o.optString("region", "us-east-1");
            if (t.region.trim().isEmpty()) t.region = "us-east-1";
            return t;
        }
    }

    static final class Settings {
        Target primary = new Target();
        Target backup = new Target();
        boolean encrypt = true;
        String cryptPass = "";
        String path = "agentos-backup";
        int keep = 5;
        boolean wifiOnly = true;
        boolean daily = false;
        long lastSuccess = 0;
        String lastResult = "";
        String lastTarget = "";
        long lastAttempt = 0;
        /* 3.5.6 restic 增量快照 */
        String resticPass = "";
        boolean resticDaily = false;
        long resticLastSuccess = 0;
        String resticLastResult = "";
        String resticLastTarget = "";
        String resticLastSnap = "";
        long resticLastAdded = 0;
    }

    static final class BackupResult {
        boolean ok;
        String target = "";
        String message = "";
        String file = "";
        long bytes = 0;
        String snap = "";
        long added = 0;

        static BackupResult fail(String msg) {
            BackupResult r = new BackupResult();
            r.message = msg == null ? "未知错误" : msg;
            return r;
        }
    }

    /** restic snapshots --json 解析出来的一条快照 */
    static final class ResticSnap {
        String id = "";
        String shortId = "";
        String time = "";
        String targetLabel = "";
        String role = "";
        String paths = "";

        /** restic 返回 UTC 的 RFC3339 时间，展示时转成本地时间 yyyy-MM-dd HH:mm */
        String localTime() {
            String raw = time == null ? "" : time;
            try {
                java.time.Instant in = java.time.Instant.parse(raw);
                return java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                        .withZone(java.time.ZoneId.systemDefault()).format(in);
            } catch (Throwable ignored) {
                String t = raw.replace("T", " ");
                return t.length() > 16 ? t.substring(0, 16) : t;
            }
        }

        String label() {
            return localTime() + " · " + shortId + " · " + role;
        }
    }

    private CloudBackup() {
    }

    static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    static Settings load(Context c) {
        Settings s = new Settings();
        try {
            String raw = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("cfg", "");
            if (raw != null && !raw.isEmpty()) {
                JSONObject o = new JSONObject(raw);
                s.primary = Target.fromJson(o.optJSONObject("primary"));
                s.backup = Target.fromJson(o.optJSONObject("backup"));
                s.encrypt = o.optBoolean("encrypt", true);
                s.cryptPass = o.optString("cryptPass", "");
                s.path = o.optString("path", "agentos-backup");
                s.keep = Math.max(1, Math.min(50, o.optInt("keep", 5)));
                s.wifiOnly = o.optBoolean("wifiOnly", true);
                s.daily = o.optBoolean("daily", false);
                s.lastSuccess = o.optLong("lastSuccess", 0);
                s.lastResult = o.optString("lastResult", "");
                s.lastTarget = o.optString("lastTarget", "");
                s.lastAttempt = o.optLong("lastAttempt", 0);
                s.resticPass = o.optString("resticPass", "");
                s.resticDaily = o.optBoolean("resticDaily", false);
                s.resticLastSuccess = o.optLong("resticLastSuccess", 0);
                s.resticLastResult = o.optString("resticLastResult", "");
                s.resticLastTarget = o.optString("resticLastTarget", "");
                s.resticLastSnap = o.optString("resticLastSnap", "");
                s.resticLastAdded = o.optLong("resticLastAdded", 0);
            }
        } catch (Throwable ignored) {
        }
        if (trim(s.path).isEmpty()) s.path = "agentos-backup";
        return s;
    }

    static void save(Context c, Settings s) {
        JSONObject o = new JSONObject();
        try {
            o.put("primary", s.primary.toJson());
            o.put("backup", s.backup.toJson());
            o.put("encrypt", s.encrypt);
            o.put("cryptPass", s.cryptPass == null ? "" : s.cryptPass);
            o.put("path", trim(s.path));
            o.put("keep", Math.max(1, Math.min(50, s.keep)));
            o.put("wifiOnly", s.wifiOnly);
            o.put("daily", s.daily);
            o.put("lastSuccess", s.lastSuccess);
            o.put("lastResult", s.lastResult == null ? "" : s.lastResult);
            o.put("lastTarget", s.lastTarget == null ? "" : s.lastTarget);
            o.put("lastAttempt", s.lastAttempt);
            o.put("resticPass", s.resticPass == null ? "" : s.resticPass);
            o.put("resticDaily", s.resticDaily);
            o.put("resticLastSuccess", s.resticLastSuccess);
            o.put("resticLastResult", s.resticLastResult == null ? "" : s.resticLastResult);
            o.put("resticLastTarget", s.resticLastTarget == null ? "" : s.resticLastTarget);
            o.put("resticLastSnap", s.resticLastSnap == null ? "" : s.resticLastSnap);
            o.put("resticLastAdded", s.resticLastAdded);
        } catch (Throwable ignored) {
        }
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("cfg", o.toString()).apply();
    }

    static String randomPass() {
        final String cs = "23456789abcdefghjkmnpqrstuvwxyzABCDEFGHJKMNPQRSTUVWXYZ";
        java.security.SecureRandom r = new java.security.SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 24; i++) sb.append(cs.charAt(r.nextInt(cs.length())));
        return sb.toString();
    }

    static Target firstValid(Settings s) {
        if (s.primary != null && s.primary.valid()) return s.primary;
        if (s.backup != null && s.backup.valid()) return s.backup;
        return null;
    }

    static List<Target> validTargets(Settings s) {
        List<Target> out = new ArrayList<>();
        if (s.primary != null && s.primary.valid()) out.add(s.primary);
        if (s.backup != null && s.backup.valid()) out.add(s.backup);
        return out;
    }

    static String targetKindLabel(Target t, boolean backup) {
        String p = backup ? "备用目标" : "主目标";
        if (t == null || !t.valid()) return p + "：未配置";
        return p + "：" + t.label();
    }

    /** 当前是否 Wi‑Fi（有线也算） */
    static boolean onWifi(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            NetworkInfo ni = cm.getActiveNetworkInfo();
            if (ni == null || !ni.isConnected()) return false;
            int ty = ni.getType();
            return ty == ConnectivityManager.TYPE_WIFI || ty == ConnectivityManager.TYPE_ETHERNET;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static String today() {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
    }

    /** 每日自动备份是否到点（只判日期和 Wi‑Fi，不真正执行） */
    static boolean due(Context c) {
        Settings s = load(c);
        if (!s.daily || firstValid(s) == null) return false;
        if (s.wifiOnly && !onWifi(c)) return false;
        SharedPreferences p = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        return !today().equals(p.getString("lastAttemptDay", ""));
    }

    static void markAttemptDay(Context c) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString("lastAttemptDay", today()).apply();
    }

    /** 每日自动增量备份是否到点 */
    static boolean resticDue(Context c) {
        Settings s = load(c);
        if (!s.resticDaily || firstValid(s) == null) return false;
        if (s.wifiOnly && !onWifi(c)) return false;
        SharedPreferences p = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        return !today().equals(p.getString("lastAttemptDayRestic", ""));
    }

    static void markResticAttemptDay(Context c) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString("lastAttemptDayRestic", today()).apply();
    }

    static void writeLog(Context c, String line) {
        try {
            File f = new File(c.getFilesDir(), "cloudbackup.log");
            if (f.exists() && f.length() > 512 * 1024) {
                File old = new File(c.getFilesDir(), "cloudbackup.log.old");
                //noinspection ResultOfMethodCallIgnored
                old.delete();
                //noinspection ResultOfMethodCallIgnored
                f.renameTo(old);
            }
            String ts = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date());
            try (OutputStream out = new FileOutputStream(f, true)) {
                out.write(("[" + ts + "] " + (line == null ? "" : line) + "\n")
                        .getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
        }
    }

    static String readLogTail(Context c, int maxLines) {
        try {
            File f = new File(c.getFilesDir(), "cloudbackup.log");
            if (!f.isFile()) return "";
            byte[] all = new byte[(int) Math.min(f.length(), 8192)];
            try (InputStream in = new FileInputStream(f)) {
                int off = 0;
                while (off < all.length) {
                    int n = in.read(all, off, all.length - off);
                    if (n < 0) break;
                    off += n;
                }
                String txt = new String(all, 0, off, StandardCharsets.UTF_8);
                String[] lines = txt.split("\n");
                StringBuilder sb = new StringBuilder();
                int start = Math.max(0, lines.length - maxLines);
                for (int i = start; i < lines.length; i++) {
                    if (lines[i].trim().isEmpty()) continue;
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(lines[i]);
                }
                return sb.toString();
            }
        } catch (Throwable ignored) {
            return "";
        }
    }

    // ---------------- rclone 释放与配置 ----------------

    /** 把 APK 里的 rclone-arm64.gz 释放到 rootfs /usr/local/bin/rclone；已有且大小对就跳过 */
    static void ensureRclone(Context c, Log log) throws IOException {
        File rootfs = new File(c.getFilesDir(), "rootfs");
        if (!Env.ready(c.getFilesDir())) throw new IOException("rootfs 还没解包，先等环境就绪");
        File bin = new File(rootfs, "usr/local/bin/rclone");
        if (bin.isFile() && bin.length() == RCLONE_BIN_SIZE) return;
        File parent = bin.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("创建 /usr/local/bin 失败");
        }
        File tmp = new File(rootfs, "usr/local/bin/rclone.tmp");
        if (log != null) log.line("[cloud] 首次释放 rclone 引擎（约 77 MB）…");
        try (InputStream raw = c.getAssets().open(RCLONE_ASSET);
             InputStream in = new GZIPInputStream(raw);
             OutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[1 << 16];
            int n;
            long total = 0;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                total += n;
            }
            out.flush();
            if (total < 50_000_000L) throw new IOException("rclone 解压异常，只得到 " + total + " 字节");
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw e;
        }
        try {
            Os.chmod(tmp.getAbsolutePath(), 0755);
        } catch (Throwable ignored) {
            //noinspection ResultOfMethodCallIgnored
            tmp.setExecutable(true, false);
        }
        if (bin.exists()) //noinspection ResultOfMethodCallIgnored
            bin.delete();
        if (!tmp.renameTo(bin)) throw new IOException("安装 rclone 失败");
        try {
            Os.chmod(bin.getAbsolutePath(), 0755);
        } catch (Throwable ignored) {
        }
        if (log != null) log.line("[cloud] rclone 引擎已就绪");
    }

    private static String sanitizeConfig(String s) {
        return (s == null ? "" : s).replace("\r", "").replace("\n", "").trim();
    }

    private static String basePath(Settings s, Target t) {
        String p = sanitizeConfig(s.path);
        while (p.startsWith("/")) p = p.substring(1);
        if ("s3".equals(t.type)) {
            String b = sanitizeConfig(t.bucket);
            return b + (p.isEmpty() ? "" : "/" + p);
        }
        return p;
    }

    private static void writeRootfsFile(File rootfs, String guestAbs, String text) throws IOException {
        File f = new File(rootfs, guestAbs.startsWith("/") ? guestAbs.substring(1) : guestAbs);
        File p = f.getParentFile();
        if (p != null && !p.exists() && !p.mkdirs()) throw new IOException("无法创建目录 " + p);
        try (OutputStream out = new FileOutputStream(f)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * 按指定目标重写 rclone.conf；返回 rclone 远端名（crypt: 或 base:<path>）。
     * 每次只保留一个目标配置，主备切换时重新生成即可，避免多套 remote 互相干扰。
     */
    static String setupRclone(Context c, Settings s, Target t, Log log) throws IOException {
        ensureRclone(c, log);
        File rootfs = new File(c.getFilesDir(), "rootfs");
        String path = basePath(s, t);
        boolean enc = s.encrypt;
        String cryptPass = s.cryptPass == null ? "" : s.cryptPass.trim();
        if (enc && cryptPass.isEmpty()) throw new IOException("加密口令为空，请先在网盘配置里查看/生成口令");

        StringBuilder tpl = new StringBuilder();
        tpl.append("[base]\n");
        if ("s3".equals(t.type)) {
            tpl.append("type = s3\n");
            tpl.append("provider = Other\n");
            tpl.append("env_auth = false\n");
            tpl.append("access_key_id = ").append(sanitizeConfig(t.user)).append("\n");
            // S3 的 secret_access_key 在 rclone 配置中就是明文值（文件会 chmod 600）
            tpl.append("secret_access_key = ").append(sanitizeConfig(t.pass)).append("\n");
            tpl.append("endpoint = ").append(sanitizeConfig(t.url)).append("\n");
            tpl.append("region = ").append(sanitizeConfig(t.region.isEmpty() ? "us-east-1" : t.region)).append("\n");
        } else {
            tpl.append("type = webdav\n");
            tpl.append("url = ").append(sanitizeConfig(t.url)).append("\n");
            tpl.append("vendor = other\n");
            tpl.append("user = ").append(sanitizeConfig(t.user)).append("\n");
            tpl.append("pass = __BASE_PASS__\n");
        }
        if (enc) {
            tpl.append("\n[crypt]\n");
            tpl.append("type = crypt\n");
            tpl.append("remote = base:").append(path).append("\n");
            tpl.append("filename_encryption = standard\n");
            tpl.append("directory_name_encryption = true\n");
            tpl.append("password = __CRYPT_PASS__\n");
            tpl.append("password2 = __CRYPT_SALT__\n");
        }
        writeRootfsFile(rootfs, GUEST_DIR + "/rclone.conf.tpl", tpl.toString());

        if (!"s3".equals(t.type)) {
            writeRootfsFile(rootfs, GUEST_DIR + "/base.pass", sanitizeConfig(t.pass));
        } else {
            // 避免上一次 WebDAV 残留文件
            File old = new File(rootfs, GUEST_DIR.substring(1) + "/base.pass");
            //noinspection ResultOfMethodCallIgnored
            old.delete();
        }
        if (enc) {
            writeRootfsFile(rootfs, GUEST_DIR + "/crypt.pass", cryptPass);
            writeRootfsFile(rootfs, GUEST_DIR + "/crypt.salt", cryptPass + "#agentos");
        } else {
            for (String n : new String[]{"crypt.pass", "crypt.salt"}) {
                //noinspection ResultOfMethodCallIgnored
                new File(rootfs, GUEST_DIR.substring(1) + "/" + n).delete();
            }
        }

        StringBuilder cmd = new StringBuilder();
        cmd.append("mkdir -p /root/.config/rclone /opt/cloudbackup; cd /opt/cloudbackup || exit 1; ");
        if (!"s3".equals(t.type)) {
            cmd.append("B=$(").append(RCLONE_BIN).append(" obscure \"$(cat base.pass)\") || { echo __SETUP_FAIL__; exit 1; }; ");
        }
        if (enc) {
            cmd.append("C=$(").append(RCLONE_BIN).append(" obscure \"$(cat crypt.pass)\") || { echo __SETUP_FAIL__; exit 1; }; ");
            cmd.append("S=$(").append(RCLONE_BIN).append(" obscure \"$(cat crypt.salt)\") || { echo __SETUP_FAIL__; exit 1; }; ");
        }
        cmd.append("sed");
        if (!"s3".equals(t.type)) cmd.append(" -e \"s|__BASE_PASS__|$B|g\"");
        if (enc) cmd.append(" -e \"s|__CRYPT_PASS__|$C|g\" -e \"s|__CRYPT_SALT__|$S|g\"");
        cmd.append(" rclone.conf.tpl > /root/.config/rclone/rclone.conf || { echo __SETUP_FAIL__; exit 1; }; ");
        cmd.append("chmod 600 /root/.config/rclone/rclone.conf; ");
        cmd.append("rm -f base.pass crypt.pass crypt.salt rclone.conf.tpl; ");
        cmd.append("echo __SETUP_OK__");
        String out = guest(c, cmd.toString());
        if (!out.contains("__SETUP_OK__")) {
            throw new IOException("生成 rclone 配置失败：" + brief(out));
        }
        File conf = new File(rootfs, "root/.config/rclone/rclone.conf");
        try {
            Os.chmod(conf.getAbsolutePath(), 0600);
        } catch (Throwable ignored) {
        }
        String remote = enc ? "crypt:" : "base:" + path;
        if (log != null) log.line("[cloud] 目标就绪：" + t.label() + (enc ? "（加密）" : "（未加密）"));
        return remote;
    }

    private static String shq(String s) {
        return "'" + (s == null ? "" : s.replace("'", "'\\''")) + "'";
    }

    /** 在 guest 里跑命令并把 stdout/stderr 收集回来（nativeExecAny 槽，不占任务队列） */
    static String guest(Context c, String cmd) throws IOException {
        File out = new File(c.getCacheDir(), "cloudbackup-" + Thread.currentThread().getId() + ".out");
        String last = "";
        // 槽 3 偶尔会被环境页刷新/自检占用（返回「繁忙」），这里等它空出来再跑，最多约 15 秒
        for (int attempt = 0; attempt < 16; attempt++) {
            //noinspection ResultOfMethodCallIgnored
            out.delete();
            String ret;
            try {
                ret = MainActivity.nativeExecAnyExternal(c.getFilesDir().getAbsolutePath(),
                        cmd, out.getAbsolutePath());
            } catch (Throwable t) {
                throw new IOException("guest 执行失败：" + t);
            }
            String txt = readText(out);
            if (txt.isEmpty() && ret != null) txt = ret;
            if (!txt.contains("[繁忙]")) return txt;
            last = txt;
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new IOException(last.isEmpty() ? "guest 繁忙" : last);
    }

    private static String readText(File f) {
        if (f == null || !f.isFile()) return "";
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return "";
        }
    }

    /** 把 APK 里的 restic-arm64.bin 释放到 rootfs /usr/local/bin/restic；已有且大小对就跳过 */
    static void ensureRestic(Context c, Log log) throws IOException {
        File rootfs = new File(c.getFilesDir(), "rootfs");
        if (!Env.ready(c.getFilesDir())) throw new IOException("rootfs 还没解包，先等环境就绪");
        File bin = new File(rootfs, "usr/local/bin/restic");
        if (bin.isFile() && bin.length() == RESTIC_BIN_SIZE) return;
        File parent = bin.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("创建 /usr/local/bin 失败");
        }
        File tmp = new File(rootfs, "usr/local/bin/restic.tmp");
        if (log != null) log.line("[cloud] 首次释放 restic 引擎（约 36 MB）…");
        try (InputStream raw = c.getAssets().open(RESTIC_ASSET);
             InputStream in = new GZIPInputStream(raw);
             OutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[1 << 16];
            int n;
            long total = 0;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                total += n;
            }
            out.flush();
            if (total < 20_000_000L) throw new IOException("restic 解压异常，只得到 " + total + " 字节");
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw e;
        }
        try {
            Os.chmod(tmp.getAbsolutePath(), 0755);
        } catch (Throwable ignored) {
            //noinspection ResultOfMethodCallIgnored
            tmp.setExecutable(true, false);
        }
        if (bin.exists()) //noinspection ResultOfMethodCallIgnored
            bin.delete();
        if (!tmp.renameTo(bin)) throw new IOException("安装 restic 失败");
        try {
            Os.chmod(bin.getAbsolutePath(), 0755);
        } catch (Throwable ignored) {
        }
        if (log != null) log.line("[cloud] restic 引擎已就绪");
    }

    /** 把 restic 仓库密码写入 guest 0600 文件；为空则生成并保存。不在命令行出现明文 */
    static String writeResticPass(Context c, Settings s) throws IOException {
        if (s.resticPass == null || trim(s.resticPass).isEmpty()) {
            s.resticPass = randomPass();
            save(c, s);
        }
        File rootfs = new File(c.getFilesDir(), "rootfs");
        writeRootfsFile(rootfs, RESTIC_PASS_FILE, trim(s.resticPass));
        File pf = new File(rootfs, RESTIC_PASS_FILE.substring(1));
        try {
            Os.chmod(pf.getAbsolutePath(), 0600);
        } catch (Throwable ignored) {
            //noinspection ResultOfMethodCallIgnored
            pf.setReadable(true, true);
            //noinspection ResultOfMethodCallIgnored
            pf.setWritable(true, true);
        }
        return trim(s.resticPass);
    }

    private static String resticRepo(String remote) {
        if (remote == null) remote = "";
        if ("crypt:".equals(remote)) return "rclone:crypt:restic";
        String r = remote.startsWith("rclone:") ? remote : "rclone:" + remote;
        while (r.endsWith("/")) r = r.substring(0, r.length() - 1);
        return r + "/restic";
    }

    /** restic 公共环境与仓库地址；密码走 0600 文件，命令里没有明文 */
    private static String resticEnv(String remote) {
        return "export HOME=/root PATH=/usr/local/bin:$PATH " +
                "RESTIC_REPOSITORY=" + shq(resticRepo(remote)) + " " +
                "RESTIC_PASSWORD_FILE=" + shq(RESTIC_PASS_FILE) + " " +
                "RESTIC_CACHE_DIR=/opt/cloudbackup/restic-cache " +
                "RESTIC_PROGRESS_FPS=0 2>/dev/null; cd /opt/cloudbackup || exit 1; ";
    }

    private static String shortSnap(String s) {
        if (s == null) return "";
        return s.length() > 8 ? s.substring(0, 8) : s;
    }

    private static String brief(String out) {
        if (out == null) return "";
        String s = out.replace('\r', '\n').trim();
        String[] lines = s.split("\n");
        StringBuilder sb = new StringBuilder();
        for (int i = Math.max(0, lines.length - 4); i < lines.length; i++) {
            if (lines[i].trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append(" | ");
            sb.append(lines[i].trim());
        }
        if (sb.length() > 260) sb.setLength(260);
        return sb.toString();
    }

    /** restic --json 失败时优先提取告警/错误文本（避免被状态 JSON 行淹没） */
    private static String resticDetail(String out) {
        if (out == null) return "";
        StringBuilder sb = new StringBuilder();
        int cnt = 0;
        for (String raw : out.replace('\r', '\n').split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            String low = line.toLowerCase(Locale.US);
            boolean hit = low.startsWith("warning") || low.contains("permission denied") || low.contains("error")
                    || low.contains("failed") || low.contains("could not") || low.contains("cannot");
            if (hit && !line.startsWith("{")) {
                if (cnt < 6) {
                    if (sb.length() > 0) sb.append(" | ");
                    sb.append(line);
                    cnt++;
                }
            }
        }
        if (sb.length() > 520) sb.setLength(520);
        if (sb.length() == 0) return brief(out);
        return sb.toString();
    }

    private static int rcOf(String out) {
        if (out == null) return -1;
        int i = out.lastIndexOf("__RC=");
        if (i < 0) return -1;
        int j = i + 5;
        int k = j;
        while (k < out.length() && Character.isDigit(out.charAt(k))) k++;
        try {
            return Integer.parseInt(out.substring(j, k));
        } catch (Throwable ignored) {
            return -1;
        }
    }

    // ---------------- 对外操作 ----------------

    /** 测试主/备目标连通性；返回多行人类可读结果 */
    static String testTargets(Context c, Settings s, Log log) {
        List<Target> list = validTargets(s);
        if (list.isEmpty()) return "还没有配置网盘目标";
        StringBuilder sb = new StringBuilder();
        int idx = 0;
        for (Target t : list) {
            idx++;
            String role = idx == 1 ? "主目标" : "备用目标";
            try {
                String remote = setupRclone(c, s, t, log);
                String cmd = RCLONE_BIN + " mkdir " + shq(remote) +
                        " --contimeout 15s --timeout 60s --retries 1 --low-level-retries 2 2>&1; rc=$?; echo __RC=$rc";
                String out = guest(c, cmd);
                int rc = rcOf(out);
                if (rc == 0) {
                    sb.append("✓ ").append(role).append("（").append(t.label()).append("）：连接成功\n");
                } else {
                    sb.append("✗ ").append(role).append("（").append(t.label()).append("）：")
                            .append(brief(out)).append("\n");
                }
            } catch (Throwable e) {
                sb.append("✗ ").append(role).append("：").append(e.getMessage()).append("\n");
            }
        }
        return sb.toString().trim();
    }

    /** 打包关键数据并上传；主目标失败自动尝试备用目标。阻塞，放后台线程 */
    static BackupResult backupData(Context c, Settings s, Log log) {
        List<Target> targets = validTargets(s);
        if (targets.isEmpty()) return BackupResult.fail("还没有配置网盘目标");
        if (s.wifiOnly && !onWifi(c)) return BackupResult.fail("已开启仅 Wi‑Fi，当前不是 Wi‑Fi 网络");
        s.lastAttempt = System.currentTimeMillis();
        StringBuilder errs = new StringBuilder();
        String pkgRel = "";
        File pkgFile = null;
        try {
            ensureRclone(c, log);
            String cmd =
                    "mkdir -p /opt/cloudbackup; " +
                    "if [ -f /opt/backup-site.sh ]; then sh /opt/backup-site.sh >/tmp/cloudbackup-site.log 2>&1 || true; fi; " +
                    "rm -f /opt/cloudbackup/maccms-latest.tar.gz; " +
                    "LATEST=$(ls -1t /opt/backups/maccms-*.tar.gz 2>/dev/null | head -n 1); " +
                    "if [ -n \"$LATEST\" ] && [ -f \"$LATEST\" ]; then cp -f \"$LATEST\" /opt/cloudbackup/maccms-latest.tar.gz; fi; " +
                    "TS=$(date +%Y%m%d-%H%M%S); OUT=/opt/cloudbackup/agentos-data-$TS.tar.gz; LIST=\"\"; " +
                    // 3.5.5 实测教训：/opt/<服务> 下混着二进制和安装包（Gitea/OpenList/qBittorrent 各几十上百 MB），
                    // 整目录打包会得到 600MB+ 的包；这里只挑配置和真正的数据目录，二进制/安装包不重复上传。
                    "for p in etc opt/openlist/data opt/openlist/.admin-pwd opt/gitea/data opt/gitea/custom " +
                    "opt/vaultwarden/data opt/vaultwarden/.admin-pwd opt/vaultwarden/serve.sh " +
                    "opt/qbittorrent/config opt/qbittorrent/.admin-pwd opt/qbittorrent/serve.sh " +
                    "opt/ntfy/auth.db opt/ntfy/cache.db opt/ntfy/attachments opt/ntfy/server.yml opt/ntfy/.admin-pwd opt/ntfy/serve.sh " +
                    "opt/readeck/data opt/readeck/config.toml opt/readeck/.admin-pwd opt/readeck/serve.sh " +
                    "opt/shiori/data opt/shiori/.secret-key opt/shiori/.admin-pwd opt/shiori/serve.sh " +
                    "opt/gatus/config.yaml opt/gatus/.admin-pwd opt/gatus/serve.sh " +
                    "opt/gotify/data opt/gotify/.admin-pwd opt/gotify/serve.sh " +
                    "opt/radicale/data opt/radicale/config opt/radicale/users opt/radicale/.admin-pwd opt/radicale/serve.sh " +
                    "opt/syncthing opt/memos/data opt/navidrome/data opt/aria2 " +
                    "opt/backups/maccms-*.tar.gz; do if [ -e \"/$p\" ]; then LIST=\"$LIST $p\"; fi; done; " +
                    "if [ -f /opt/cloudbackup/maccms-latest.tar.gz ]; then LIST=\"$LIST opt/cloudbackup/maccms-latest.tar.gz\"; fi; " +
                    "if [ -z \"$LIST\" ]; then echo __PKG_ERR__没有可备份的数据目录; exit 1; fi; " +
                    "tar -czf \"$OUT\" --exclude='opt/openlist/data/log' --exclude='opt/openlist/data/temp' " +
                    "--exclude='opt/backups/maccms-*.tar.gz' --exclude='opt/qbittorrent/config/*/logs' $LIST 2>/tmp/cloudbackup-tar.err; " +
                    "rm -f /opt/cloudbackup/maccms-latest.tar.gz; " +
                    "if [ ! -s \"$OUT\" ]; then echo __PKG_ERR__tar失败:$(tail -n 3 /tmp/cloudbackup-tar.err); exit 1; fi; " +
                    "echo __PKG=$OUT";
            String out = guest(c, cmd);
            int pi = out.indexOf("__PKG=/");
            if (pi < 0) {
                String msg = out.contains("__PKG_ERR__") ? out.substring(out.indexOf("__PKG_ERR__") + 11).trim() : brief(out);
                return BackupResult.fail("打包关键数据失败：" + msg);
            }
            int end = out.indexOf('\n', pi);
            String pkg = (end < 0 ? out.substring(pi + 6) : out.substring(pi + 6, end)).trim();
            if (pkg.isEmpty() || !pkg.startsWith("/opt/cloudbackup/")) {
                return BackupResult.fail("打包结果异常：" + brief(out));
            }
            pkgRel = pkg;
            pkgFile = new File(new File(c.getFilesDir(), "rootfs"), pkg.substring(1));
            if (!pkgFile.isFile() || pkgFile.length() <= 0) {
                return BackupResult.fail("打包文件不存在：" + pkg);
            }
            String name = pkgFile.getName();
            long size = pkgFile.length();
            if (log != null) log.line("[cloud] 关键数据包 " + name + " · " + Env.human(size));

            int idx = 0;
            for (Target t : targets) {
                idx++;
                String role = idx == 1 ? "主目标" : "备用目标";
                try {
                    if (log != null) log.line("[cloud] 尝试上传到" + role + "：" + t.label());
                    String remote = setupRclone(c, s, t, log);
                    String upCmd = RCLONE_BIN + " copyto " + shq(pkg) + " " + shq(remote + name) +
                            " --retries 2 --low-level-retries 3 --contimeout 15s --timeout 3m --transfers 1 2>&1; rc=$?; echo __RC=$rc";
                    String upOut = guest(c, upCmd);
                    int rc = rcOf(upOut);
                    if (rc != 0) {
                        String em = brief(upOut);
                        errs.append(role).append("失败：").append(em).append('\n');
                        if (log != null) log.line("[cloud] " + role + "上传失败：" + em);
                        continue;
                    }
                    // 按类型清理远端旧包，只保留最近 keep 份
                    int keep = Math.max(1, Math.min(50, s.keep));
                    String retainCmd = "rclone lsf --files-only " + shq(remote) +
                            " 2>/dev/null | grep '^agentos-data-' | sort -r | tail -n +" + (keep + 1) +
                            " | while IFS= read -r f; do if [ -n \"$f\" ]; then " + RCLONE_BIN +
                            " deletefile " + shq(remote) + "\"$f\" --retries 1 >/dev/null 2>&1 || true; fi; done; echo __RETAIN_OK__";
                    guest(c, retainCmd);
                    s.lastSuccess = System.currentTimeMillis();
                    s.lastTarget = role + " · " + t.label();
                    s.lastResult = "成功 · " + name + " · " + Env.human(size) + " · " + s.lastTarget;
                    save(c, s);
                    writeLog(c, "备份成功：" + s.lastResult);
                    BackupResult r = new BackupResult();
                    r.ok = true;
                    r.target = s.lastTarget;
                    r.file = name;
                    r.bytes = size;
                    r.message = "已上传 " + name + "（" + Env.human(size) + "）到" + role + "：" + t.label();
                    return r;
                } catch (Throwable e) {
                    errs.append(role).append("异常：").append(e.getMessage()).append('\n');
                    if (log != null) log.line("[cloud] " + role + "异常：" + e.getMessage());
                }
            }
            String msg = errs.toString().trim();
            if (msg.isEmpty()) msg = "没有可用的目标";
            s.lastResult = "失败 · " + msg.replace('\n', ' ');
            save(c, s);
            writeLog(c, "备份失败：" + msg.replace('\n', ' '));
            return BackupResult.fail(msg);
        } catch (Throwable t) {
            String msg = "备份异常：" + (t.getMessage() == null ? t.toString() : t.getMessage());
            s.lastResult = "失败 · " + msg.replace('\n', ' ');
            save(c, s);
            writeLog(c, s.lastResult);
            return BackupResult.fail(msg);
        } finally {
            if (!pkgRel.isEmpty()) {
                try {
                    guest(c, "rm -f " + shq(pkgRel) + " /opt/cloudbackup/maccms-latest.tar.gz");
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /** 列出所有目标上的关键数据备份（主→备合并去重，新文件在前） */
    static List<String> listRemote(Context c, Settings s, Log log) {
        Set<String> all = new LinkedHashSet<>();
        for (Target t : validTargets(s)) {
            try {
                String remote = setupRclone(c, s, t, log);
                String cmd = RCLONE_BIN + " lsf --files-only " + shq(remote) +
                        " 2>/dev/null | grep '^agentos-data-'; echo __LS_DONE__";
                String out = guest(c, cmd);
                for (String line : out.split("\n")) {
                    String f = line.trim();
                    if (f.startsWith("agentos-data-")) all.add(f);
                }
            } catch (Throwable e) {
                if (log != null) log.line("[cloud] 列出 " + t.label() + " 失败：" + e.getMessage());
            }
        }
        List<String> list = new ArrayList<>(all);
        Collections.sort(list, Collections.reverseOrder());
        return list;
    }

    /** 从主→备任一目标下载并解压到 guest /；阻塞，放后台线程 */
    static String restoreData(Context c, Settings s, String name, Log log) throws IOException {
        if (name == null || !name.startsWith("agentos-data-")) throw new IOException("只支持恢复关键数据备份");
        List<Target> targets = validTargets(s);
        if (targets.isEmpty()) throw new IOException("还没有配置网盘目标");
        StringBuilder errs = new StringBuilder();
        String okTarget = "";
        for (Target t : targets) {
            try {
                String remote = setupRclone(c, s, t, log);
                String dl = RCLONE_BIN + " copyto " + shq(remote + name) + " /opt/cloudbackup/restore.tgz" +
                        " --retries 2 --low-level-retries 3 --contimeout 15s --timeout 5m --transfers 1 2>&1; rc=$?; echo __RC=$rc";
                String out = guest(c, dl);
                int rc = rcOf(out);
                if (rc != 0) {
                    errs.append(t.label()).append("：").append(brief(out)).append('\n');
                    continue;
                }
                String extract = "if [ ! -s /opt/cloudbackup/restore.tgz ]; then echo __RESTORE_FAIL__空文件; exit 1; fi; " +
                        "if ! tar -tzf /opt/cloudbackup/restore.tgz >/dev/null 2>&1; then echo __RESTORE_FAIL__不是有效的 tar.gz; exit 1; fi; " +
                        "tar -xzf /opt/cloudbackup/restore.tgz -C / 2>&1 || { echo __RESTORE_FAIL__解压失败; exit 1; }; " +
                        "rm -f /opt/cloudbackup/restore.tgz; echo __RESTORE_OK__";
                String ex = guest(c, extract);
                if (!ex.contains("__RESTORE_OK__")) {
                    throw new IOException("解压失败：" + brief(ex));
                }
                okTarget = t.label();
                return "已从 " + okTarget + " 恢复 " + name + "，建议到概览「全部重启服务」";
            } catch (Throwable e) {
                errs.append(t.label()).append("：").append(e.getMessage()).append('\n');
                if (log != null) log.line("[cloud] 从 " + t.label() + " 恢复失败：" + e.getMessage());
            }
        }
        try {
            guest(c, "rm -f /opt/cloudbackup/restore.tgz");
        } catch (Throwable ignored) {
        }
        throw new IOException("恢复失败：" + (errs.length() == 0 ? "没有可用目标" : errs.toString().trim().replace('\n', ' ')));
    }

    // ---------------- 3.5.6 restic 增量快照 ----------------

    /** 把关键数据按白名单整理到 /opt/cloudbackup/restic-stage（供 restic 增量去重） */
    private static String stageForRestic(Context c, Log log) throws IOException {
        // 站点不再走 backup-site.sh 生成的新 tar.gz（gzip 头和时间戳每次都变，会导致整包 180 MB 无法去重）；
        // 改为暂存站点目录（排除与备份脚本相同的目录）+ 纯文本 SQL 导出，restic 可按文件/数据块去重。
        String cmd =
                "rm -rf /opt/cloudbackup/restic-stage; mkdir -p /opt/cloudbackup/restic-stage/opt/cloudbackup || { echo __STAGE_ERR__无法创建暂存目录; exit 1; }; " +
                "cd / || exit 1; LIST=\"\"; " +
                "for p in etc opt/maccms10 opt/openlist/data opt/openlist/.admin-pwd opt/gitea/data opt/gitea/custom " +
                "opt/vaultwarden/data opt/vaultwarden/.admin-pwd opt/vaultwarden/serve.sh " +
                "opt/qbittorrent/config opt/qbittorrent/.admin-pwd opt/qbittorrent/serve.sh " +
                "opt/ntfy/auth.db opt/ntfy/cache.db opt/ntfy/attachments opt/ntfy/server.yml opt/ntfy/.admin-pwd opt/ntfy/serve.sh " +
                "opt/readeck/data opt/readeck/config.toml opt/readeck/.admin-pwd opt/readeck/serve.sh " +
                "opt/shiori/data opt/shiori/.secret-key opt/shiori/.admin-pwd opt/shiori/serve.sh " +
                "opt/gatus/config.yaml opt/gatus/.admin-pwd opt/gatus/serve.sh " +
                "opt/gotify/data opt/gotify/.admin-pwd opt/gotify/serve.sh " +
                "opt/radicale/data opt/radicale/config opt/radicale/users opt/radicale/.admin-pwd opt/radicale/serve.sh " +
                "opt/syncthing opt/memos/data opt/navidrome/data opt/aria2; do if [ -e \"/$p\" ]; then LIST=\"$LIST $p\"; fi; done; " +
                "if [ -z \"$LIST\" ]; then echo __STAGE_ERR__没有可备份的数据目录; exit 1; fi; " +
                "tar -cf - --exclude='opt/maccms10/runtime' --exclude='opt/maccms10/apk' " +
                "--exclude='opt/maccms10/tests' --exclude='opt/maccms10/docs' " +
                "--exclude='opt/openlist/data/log' --exclude='opt/openlist/data/temp' " +
                "--exclude='opt/qbittorrent/config/*/logs' $LIST 2>/tmp/restic-stage.err | tar -xf - -C /opt/cloudbackup/restic-stage 2>>/tmp/restic-stage.err; " +
                "if [ -d /opt/maccms10 ]; then " +
                "rm -f /opt/cloudbackup/restic-stage/opt/cloudbackup/maccms-db.sql; " +
                "mysqldump --socket=@agentos-mysql -uroot --single-transaction --quick maccms10 > /opt/cloudbackup/restic-stage/opt/cloudbackup/maccms-db.sql 2>/tmp/restic-mysql.err " +
                "|| { rm -f /opt/cloudbackup/restic-stage/opt/cloudbackup/maccms-db.sql; echo __MYSQL_FAIL__$(tail -n 1 /tmp/restic-mysql.err); exit 1; }; fi; " +
                "if [ ! -d /opt/cloudbackup/restic-stage/etc ] && [ ! -d /opt/cloudbackup/restic-stage/opt ]; then echo __STAGE_ERR__整理失败:$(tail -n 2 /tmp/restic-stage.err); exit 1; fi; " +
                "echo __STAGE_OK__";
        String out = guest(c, cmd);
        if (out.contains("__MYSQL_FAIL__")) {
            int mi = out.indexOf("__MYSQL_FAIL__");
            String mw = out.substring(mi + 14).split("\n")[0].trim();
            throw new IOException("站点数据库导出失败：" + mw + "（请先到概览「全部重启服务」再备份）");
        }
        if (!out.contains("__STAGE_OK__")) {
            String msg = out.contains("__STAGE_ERR__") ? out.substring(out.indexOf("__STAGE_ERR__") + 13).trim() : brief(out);
            throw new IOException("整理增量备份数据失败：" + msg);
        }
        return out;
    }

    private static String snapIdFromBackup(String out) {
        String snap = "";
        long added = -1;
        if (out != null) {
            for (String raw : out.split("\n")) {
                String line = raw.trim();
                if (!line.startsWith("{")) continue;
                try {
                    JSONObject j = new JSONObject(line);
                    if ("summary".equals(j.optString("message_type"))) {
                        String id = j.optString("snapshot_id", "");
                        if (!id.isEmpty()) snap = id;
                        if (j.has("data_added")) added = j.optLong("data_added", 0);
                    }
                } catch (Throwable ignored) {
                }
            }
            if (snap.isEmpty()) {
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("\"snapshot_id\"\\s*:\\s*\"([0-9a-fA-F]{8,64})\"").matcher(out);
                if (m.find()) snap = m.group(1);
            }
        }
        return snap + "\u0001" + added;
    }

    /** 增量备份关键数据：主目标失败自动切备用；成功后 forget --prune + check。阻塞，放后台线程 */
    static BackupResult resticBackup(Context c, Settings s, Log log) {
        List<Target> targets = validTargets(s);
        if (targets.isEmpty()) return BackupResult.fail("还没有配置网盘目标");
        if (s.wifiOnly && !onWifi(c)) return BackupResult.fail("已开启仅 Wi‑Fi，当前不是 Wi‑Fi 网络");
        StringBuilder errs = new StringBuilder();
        try {
            ensureRclone(c, log);
            ensureRestic(c, log);
            writeResticPass(c, s);
            if (log != null) log.line("[cloud] 整理增量备份数据…");
            stageForRestic(c, log);
            if (log != null) log.line("[cloud] 数据已整理到暂存目录，开始 restic 增量备份");
            int idx = 0;
            for (Target t : targets) {
                idx++;
                String role = idx == 1 ? "主目标" : "备用目标";
                try {
                    if (log != null) log.line("[cloud] 尝试增量备份到" + role + "：" + t.label());
                    String remote = setupRclone(c, s, t, log);
                    String env = resticEnv(remote);
                    String initCmd = env + RESTIC_BIN + " unlock >/dev/null 2>&1; " + RESTIC_BIN + " cat config >/dev/null 2>&1; if [ $? -ne 0 ]; then " +
                            RESTIC_BIN + " init 2>&1 || { echo __REPO_FAIL__; echo __RC=1; exit 0; }; fi; echo __REPO_OK__; echo __RC=0";
                    String initOut = guest(c, initCmd);
                    if (!initOut.contains("__REPO_OK__")) {
                        errs.append(role).append("初始化仓库失败：").append(brief(initOut)).append('\n');
                        if (log != null) log.line("[cloud] " + role + "初始化 restic 仓库失败：" + brief(initOut));
                        continue;
                    }
                    if (initOut.toLowerCase(Locale.US).contains("created restic repository")) {
                        if (log != null) log.line("[cloud] 已在" + role + "初始化 restic 仓库");
                    }
                    String backupCmd = env + RESTIC_BIN + " backup /opt/cloudbackup/restic-stage --tag agentos --json 2>&1; rc=$?; echo __RC=$rc";
                    String out = guest(c, backupCmd);
                    int rc = rcOf(out);
                    String parsed = snapIdFromBackup(out);
                    int sep = parsed.indexOf('\u0001');
                    String snap = sep >= 0 ? parsed.substring(0, sep) : "";
                    // 必须严格返回 0：restic 在 rc=3 时可能提前退出、未把最后一批索引落盘，导致仓库缺 blob 无法恢复。
                    // （早期 guest 未翻译 llistxattr 路径导致 rc=3 的问题已在 probe.c PATHTAB 补上 listxattr/llistxattr 修复）
                    if (rc != 0) {
                        try (FileOutputStream fo = new FileOutputStream(new File(c.getFilesDir(), "last-restic-backup.log"))) {
                            fo.write(out.getBytes(StandardCharsets.UTF_8));
                        } catch (Throwable ignored) {
                        }
                        errs.append(role).append("增量上传失败：").append(resticDetail(out)).append('\n');
                        if (log != null) log.line("[cloud] " + role + "增量上传失败：" + resticDetail(out));
                        continue;
                    }
                    if (log != null) log.line("[cloud] " + role + "增量快照已生成，开始清理与校验");
                    long added = 0;
                    try {
                        added = Long.parseLong(parsed.substring(sep + 1));
                        if (added < 0) added = 0;
                    } catch (Throwable ignored) {
                    }
                    int keep = Math.max(1, Math.min(50, s.keep));
                    String forgetCmd = env + RESTIC_BIN + " forget --keep-last " + keep + " --prune 2>&1; rc=$?; echo __RC=$rc";
                    String fo = guest(c, forgetCmd);
                    if (rcOf(fo) != 0) {
                        if (log != null) log.line("[cloud] 清理旧快照提示：" + brief(fo));
                    }
                    String checkCmd = env + RESTIC_BIN + " check 2>&1; rc=$?; echo __RC=$rc";
                    String co = guest(c, checkCmd);
                    if (rcOf(co) != 0) {
                        errs.append(role).append("校验失败：").append(brief(co)).append('\n');
                        if (log != null) log.line("[cloud] " + role + "restic 校验失败：" + brief(co));
                        continue;
                    }
                    s.resticLastSuccess = System.currentTimeMillis();
                    s.resticLastTarget = role + " · " + t.label();
                    s.resticLastSnap = shortSnap(snap);
                    s.resticLastAdded = added;
                    s.resticLastResult = "成功 · 快照 " + shortSnap(snap) + " · 新增 " + Env.human(added) + " · " + s.resticLastTarget;
                    save(c, s);
                    writeLog(c, "增量备份成功：" + s.resticLastResult + " · check 通过");
                    BackupResult r = new BackupResult();
                    r.ok = true;
                    r.target = s.resticLastTarget;
                    r.file = shortSnap(snap);
                    r.snap = snap;
                    r.added = added;
                    r.bytes = added;
                    r.message = "增量备份成功：快照 " + shortSnap(snap) + " · 本次新增 " + Env.human(added)
                            + " · check 通过 · " + role + "：" + t.label();
                    return r;
                } catch (Throwable e) {
                    errs.append(role).append("异常：").append(e.getMessage()).append('\n');
                    if (log != null) log.line("[cloud] " + role + "增量备份异常：" + e.getMessage());
                }
            }
            String msg = errs.toString().trim();
            if (msg.isEmpty()) msg = "没有可用的目标";
            s.resticLastResult = "失败 · " + msg.replace('\n', ' ');
            save(c, s);
            writeLog(c, "增量备份失败：" + msg.replace('\n', ' '));
            return BackupResult.fail(msg);
        } catch (Throwable t) {
            String msg = "增量备份异常：" + (t.getMessage() == null ? t.toString() : t.getMessage());
            s.resticLastResult = "失败 · " + msg.replace('\n', ' ');
            save(c, s);
            writeLog(c, s.resticLastResult);
            return BackupResult.fail(msg);
        } finally {
            try {
                guest(c, "rm -rf /opt/cloudbackup/restic-stage /opt/cloudbackup/maccms-latest.tar.gz");
            } catch (Throwable ignored) {
            }
        }
    }

    /** 列出主/备目标上的 restic 快照，按时间倒序合并 */
    static List<ResticSnap> resticList(Context c, Settings s, Log log) {
        List<ResticSnap> all = new ArrayList<>();
        List<Target> targets = validTargets(s);
        if (targets.isEmpty()) return all;
        try {
            ensureRclone(c, log);
            ensureRestic(c, log);
            writeResticPass(c, s);
        } catch (Throwable e) {
            if (log != null) log.line("[cloud] " + e.getMessage());
            return all;
        }
        int idx = 0;
        for (Target t : targets) {
            idx++;
            String role = idx == 1 ? "主目标" : "备用目标";
            try {
                String remote = setupRclone(c, s, t, log);
                String env = resticEnv(remote);
                String out = guest(c, env + RESTIC_BIN + " unlock >/dev/null 2>&1; " + RESTIC_BIN + " snapshots --json 2>/dev/null; echo __RC=$?");
                if (rcOf(out) != 0) continue;
                int a = out.indexOf('[');
                int b = out.lastIndexOf(']');
                if (a < 0 || b <= a) continue;
                JSONArray arr = new JSONArray(out.substring(a, b + 1));
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    ResticSnap rs = new ResticSnap();
                    rs.id = o.optString("id", "");
                    rs.shortId = o.optString("short_id", shortSnap(rs.id));
                    rs.time = o.optString("time", "");
                    rs.paths = o.optString("paths", "");
                    rs.targetLabel = t.label();
                    rs.role = role;
                    if (!rs.id.isEmpty()) all.add(rs);
                }
            } catch (Throwable e) {
                if (log != null) log.line("[cloud] 列出 " + t.label() + " 增量快照失败：" + e.getMessage());
            }
        }
        Collections.sort(all, (x, y) -> {
            String a = x.time == null ? "" : x.time;
            String b = y.time == null ? "" : y.time;
            return b.compareTo(a);
        });
        return all;
    }

    /** 从指定 restic 快照恢复关键数据；主→备自动尝试。阻塞，放后台线程 */
    static String resticRestore(Context c, Settings s, ResticSnap snap, Log log) throws IOException {
        if (snap == null || snap.id == null || !snap.id.matches("[0-9a-fA-F]{4,64}")) {
            throw new IOException("快照 ID 不合法");
        }
        List<Target> targets = validTargets(s);
        if (targets.isEmpty()) throw new IOException("还没有配置网盘目标");
        ensureRclone(c, log);
        ensureRestic(c, log);
        writeResticPass(c, s);
        StringBuilder errs = new StringBuilder();
        int idx = 0;
        for (Target t : targets) {
            idx++;
            String role = idx == 1 ? "主目标" : "备用目标";
            try {
                String remote = setupRclone(c, s, t, log);
                String env = resticEnv(remote);
                String cmd = env + RESTIC_BIN + " unlock >/dev/null 2>&1; rm -rf /opt/cloudbackup/restic-restore; mkdir -p /opt/cloudbackup/restic-restore; " +
                        RESTIC_BIN + " restore " + snap.id + " --target /opt/cloudbackup/restic-restore --exclude-xattr '*' 2>&1; rc=$?; echo __RC=$rc";
                String out = guest(c, cmd);
                int rrc = rcOf(out);
                if (rrc != 0) {
                    errs.append(t.label()).append("：").append(brief(out)).append('\n');
                    if (log != null) log.line("[cloud] 从 " + t.label() + " 恢复快照失败：" + brief(out));
                    continue;
                }
                String ex = "SRC=/opt/cloudbackup/restic-restore/opt/cloudbackup/restic-stage; " +
                        "if [ ! -d \"$SRC\" ]; then echo __RESTORE_FAIL__快照里没有数据目录; exit 1; fi; " +
                        "cp -a \"$SRC/.\" / 2>/tmp/restic-restore.err || { echo __RESTORE_FAIL__$(tail -n 2 /tmp/restic-restore.err); exit 1; }; " +
                        "if [ -s /opt/cloudbackup/maccms-db.sql ] && command -v mysql >/dev/null 2>&1; then " +
                        "mysql --socket=@agentos-mysql -uroot maccms10 < /opt/cloudbackup/maccms-db.sql 2>/tmp/restic-mysql-restore.err " +
                        "|| { echo __RESTORE_DB_FAIL__$(tail -n 2 /tmp/restic-mysql-restore.err); exit 1; }; fi; " +
                        "rm -rf /opt/cloudbackup/restic-restore; echo __RESTORE_OK__";
                String exOut = guest(c, ex);
                if (!exOut.contains("__RESTORE_OK__")) {
                    throw new IOException("复制恢复文件失败：" + brief(exOut));
                }
                return "已从" + role + " " + t.label() + " 恢复快照 " + shortSnap(snap.id)
                        + "（" + snap.localTime() + "），建议到概览「全部重启服务」";
            } catch (Throwable e) {
                errs.append((errs.length() == 0 ? "" : "") + role + " · " + t.label() + "：" + e.getMessage()).append('\n');
            }
        }
        try {
            guest(c, "rm -rf /opt/cloudbackup/restic-restore");
        } catch (Throwable ignored) {
        }
        throw new IOException("恢复失败：" + (errs.length() == 0 ? "没有可用目标" : errs.toString().trim().replace('\n', ' ')));
    }

    /** 校验主/备目标上的 restic 仓库；返回多行结果 */
    static String resticCheck(Context c, Settings s, Log log) {
        List<Target> targets = validTargets(s);
        if (targets.isEmpty()) return "还没有配置网盘目标";
        StringBuilder sb = new StringBuilder();
        try {
            ensureRclone(c, log);
            ensureRestic(c, log);
            writeResticPass(c, s);
        } catch (Throwable e) {
            return "准备 restic 失败：" + e.getMessage();
        }
        int idx = 0;
        for (Target t : targets) {
            idx++;
            String role = idx == 1 ? "主目标" : "备用目标";
            try {
                String remote = setupRclone(c, s, t, log);
                String env = resticEnv(remote);
                String cmd = env + RESTIC_BIN + " unlock >/dev/null 2>&1; " + RESTIC_BIN + " cat config >/dev/null 2>&1 || { echo __NO_REPO__; exit 0; }; " +
                        RESTIC_BIN + " check 2>&1; rc=$?; echo __RC=$rc";
                String out = guest(c, cmd);
                if (out.contains("__NO_REPO__")) {
                    sb.append("· ").append(role).append("（").append(t.label()).append("）：尚未初始化增量仓库\n");
                } else if (rcOf(out) == 0) {
                    sb.append("✓ ").append(role).append("（").append(t.label()).append("）：校验通过\n");
                } else {
                    sb.append("✗ ").append(role).append("（").append(t.label()).append("）：").append(brief(out)).append("\n");
                }
            } catch (Throwable e) {
                sb.append("✗ ").append(role).append("：").append(e.getMessage()).append("\n");
            }
        }
        return sb.toString().trim();
    }

    /** 供界面展示的一行摘要 */
    static String summary(Context c, Settings s) {
        if (firstValid(s) == null) return "未配置（支持 WebDAV / S3，可加备用目标）";
        StringBuilder sb = new StringBuilder();
        sb.append("主 ").append(s.primary.valid() ? s.primary.label() : "未配置");
        if (s.backup.valid()) sb.append(" · 备 ").append(s.backup.label());
        sb.append(s.encrypt ? " · 加密开" : " · 加密关");
        sb.append(s.daily ? " · 每日" : " · 手动");
        sb.append(s.wifiOnly ? " · 仅WiFi" : "");
        sb.append(" · 保留 ").append(s.keep).append(" 份");
        if (s.lastSuccess > 0) {
            sb.append("\n上次成功 ").append(new SimpleDateFormat("MM-dd HH:mm", Locale.US)
                    .format(new Date(s.lastSuccess))).append(" · ").append(s.lastTarget);
        } else {
            sb.append("\n还没有成功上传过");
        }
        if (s.lastResult != null && s.lastResult.startsWith("失败")) {
            sb.append("\n").append(s.lastResult);
        }
        sb.append("\n增量快照：");
        if (s.resticLastSuccess > 0) {
            String role = s.resticLastTarget == null ? "" : s.resticLastTarget;
            int cut = role.indexOf(" · ");
            if (cut > 0) role = role.substring(0, cut);
            sb.append(new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(s.resticLastSuccess)))
                    .append(" · ").append(role).append(" · 快照 ").append(s.resticLastSnap)
                    .append(" · 新增 ").append(Env.human(s.resticLastAdded));
            if (s.resticLastResult != null && s.resticLastResult.startsWith("失败")) {
                sb.append("\n").append(s.resticLastResult);
            }
        } else if (s.resticLastResult != null && s.resticLastResult.startsWith("失败")) {
            sb.append("上次失败 · ").append(s.resticLastResult);
        } else {
            sb.append("还没有备份过（restic 增量）");
        }
        return sb.toString();
    }
}