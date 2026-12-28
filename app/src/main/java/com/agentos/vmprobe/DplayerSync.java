package com.agentos.vmprobe;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 3.5.113：把 APK 模板包里的新版 dplayer.html 同步到已安装的 maccms 站点。
 *
 * 升级安装 APK 不会重跑模板 after，老站点的 static/player/dplayer.html 会一直停在上一个版本，
 * 拿不到 3.5.112 的 window.__agentosDp / __agentosHls / __agentosGetMedia 兜底暴露。
 * 这里直接读写 rootfs 文件（与 Templates.after 安装后的路径一致）：
 *   - 以 APK 内 assets/tpl/mycj-10.7.6.zip 的 site/noads/dplayer.html 为唯一权威源；
 *   - 哈希相同 = 已是最新；不同 = 可更新，先备份原文件为 dplayer.html.bak-agentos；
 *   - 写临时文件并校验 SHA-256 后再替换，任何一步失败自动回滚原文件；
 *   - 日志写入 rootfs/var/log/agentos-dplayer-sync.log，并在 SharedPreferences 记录最近结果。
 */
final class DplayerSync {
    private static final String TAG = "DplayerSync";
    private static final String PREFS = "dplayer_sync";
    private static final String TPL_ASSET = "tpl/mycj-10.7.6.zip";
    private static final String TPL_ENTRY = "site/noads/dplayer.html";
    private static final String TARGET_REL = "rootfs/opt/maccms10/static/player/dplayer.html";
    private static final String BACKUP_REL = TARGET_REL + ".bak-agentos";
    private static final String TEMP_REL = TARGET_REL + ".agentos-new";
    private static final String LOG_REL = "rootfs/var/log/agentos-dplayer-sync.log";
    private static final String STATE_UPDATED = "updated";
    private static final String STATE_ROLLEDBACK = "rolledback";

    private DplayerSync() {
    }

    static final class Status {
        boolean installed;
        boolean targetExists;
        boolean upToDate;
        boolean backupExists;
        String templateHash = "";
        String targetHash = "";
        String templateVersion = "";
        String targetVersion = "";
        String state = "未安装";       // 已是最新 / 已更新 / 可更新 / 未安装
        String detail = "";
        String lastResult = "";
        String lastError = "";
        long lastTime;
        long templateSize;
        long targetSize;
    }

    static final class Result {
        boolean ok;
        boolean changed;
        boolean rolledBack;
        String state = "";
        String message = "";
        Status status;
    }

    private static File target(Context c) {
        return new File(c.getFilesDir(), TARGET_REL);
    }

    private static File backup(Context c) {
        return new File(c.getFilesDir(), BACKUP_REL);
    }

    private static File temp(Context c) {
        return new File(c.getFilesDir(), TEMP_REL);
    }

    private static File logFile(Context c) {
        return new File(c.getFilesDir(), LOG_REL);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        } finally {
            try { in.close(); } catch (Throwable ignored) {
            }
        }
    }

    private static byte[] readFile(File f) throws IOException {
        if (f == null || !f.isFile()) return null;
        return readAll(new FileInputStream(f));
    }

    /** 从 APK 内置模板 zip 中取出 dplayer.html（唯一权威源）。 */
    static byte[] readTemplate(Context c) {
        try (InputStream raw = c.getAssets().open(TPL_ASSET);
             ZipInputStream zin = new ZipInputStream(raw)) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                if (!e.isDirectory() && TPL_ENTRY.equals(e.getName())) {
                    return readAll(zin);
                }
            }
        } catch (Throwable e) {
            Log.w(TAG, "read template failed: " + e.getClass().getSimpleName());
        }
        return null;
    }

    static String sha256(byte[] data) {
        if (data == null) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(data);
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) sb.append(String.format(Locale.US, "%02x", b & 0xff));
            return sb.toString();
        } catch (Throwable e) {
            return "";
        }
    }

    private static String versionOf(byte[] data) {
        if (data == null || data.length == 0) return "";
        try {
            int n = Math.min(data.length, 1024);
            String head = new String(data, 0, n, "UTF-8");
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("agentos-dplayer\\s*:\\s*([0-9A-Za-z._-]+)").matcher(head);
            return m.find() ? m.group(1) : "";
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static boolean siteInstalled(Context c) {
        File dir = new File(c.getFilesDir(), "rootfs/opt/maccms10");
        File conf = new File(c.getFilesDir(), "rootfs/etc/nginx/sites-enabled/maccms.conf");
        return dir.isDirectory() || conf.isFile();
    }

    static Status inspect(Context c) {
        Status st = new Status();
        st.installed = siteInstalled(c);
        File tf = target(c);
        File bf = backup(c);
        st.targetExists = tf.isFile();
        st.backupExists = bf.isFile();
        byte[] tpl = readTemplate(c);
        if (tpl != null) {
            st.templateHash = sha256(tpl);
            st.templateSize = tpl.length;
            st.templateVersion = versionOf(tpl);
        }
        byte[] cur = null;
        try {
            cur = readFile(tf);
        } catch (Throwable ignored) {
        }
        if (cur != null) {
            st.targetHash = sha256(cur);
            st.targetSize = cur.length;
            st.targetVersion = versionOf(cur);
        }
        SharedPreferences sp = prefs(c);
        st.lastResult = sp.getString("lastResult", "");
        st.lastError = sp.getString("lastError", "");
        st.lastTime = sp.getLong("lastTime", 0L);
        boolean same = !st.templateHash.isEmpty() && st.templateHash.equals(st.targetHash);
        st.upToDate = st.installed && st.targetExists && same;
        long now = System.currentTimeMillis();
        if (!st.installed) {
            st.state = "未安装";
            st.detail = "尚未安装影视站；安装模板时会自动写入新版播放脚本";
        } else if (!st.upToDate) {
            st.state = "可更新";
            st.detail = st.targetExists
                    ? "站点为旧版 " + (st.targetVersion.isEmpty() ? "（无版本标记）" : st.targetVersion)
                    + "，模板为 " + (st.templateVersion.isEmpty() ? "当前打包版" : st.templateVersion)
                    : "站点缺少 dplayer.html，模板为 " + (st.templateVersion.isEmpty() ? "当前打包版" : st.templateVersion);
            if (!st.lastError.isEmpty()) st.detail += "；上次失败：" + st.lastError;
        } else if (STATE_UPDATED.equals(st.lastResult) && now - st.lastTime >= 0 && now - st.lastTime < 10 * 60 * 1000L) {
            st.state = "已更新";
            st.detail = "已同步为 " + (st.templateVersion.isEmpty() ? "当前打包版" : st.templateVersion)
                    + "（原文件已备份，可回滚）";
        } else {
            st.state = "已是最新";
            st.detail = "版本 " + (st.templateVersion.isEmpty() ? "当前打包版" : st.templateVersion)
                    + (st.backupExists ? " · 有同步前备份可回滚" : "");
        }
        return st;
    }

    private static void writePrefs(Context c, String result, String error, String detail) {
        try {
            prefs(c).edit()
                    .putString("lastResult", result)
                    .putString("lastError", error == null ? "" : error)
                    .putString("lastDetail", detail == null ? "" : detail)
                    .putLong("lastTime", System.currentTimeMillis())
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    static void log(Context c, String msg) {
        String line = stamp() + " " + msg;
        Log.i(TAG, msg);
        try {
            File lf = logFile(c);
            File p = lf.getParentFile();
            if (p != null && !p.isDirectory()) p.mkdirs();
            if (lf.isFile() && lf.length() > 128 * 1024) {
                File old = new File(p, lf.getName() + ".1");
                if (old.exists()) old.delete();
                lf.renameTo(old);
            }
            FileOutputStream fo = new FileOutputStream(lf, true);
            try {
                fo.write((line + "\n").getBytes("UTF-8"));
            } finally {
                fo.close();
            }
        } catch (Throwable ignored) {
        }
    }

    private static String stamp() {
        try {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        } catch (Throwable e) {
            return String.valueOf(System.currentTimeMillis());
        }
    }

    private static boolean writeBytes(File f, byte[] data) throws IOException {
        File p = f.getParentFile();
        if (p != null && !p.isDirectory() && !p.mkdirs() && !p.isDirectory()) {
            throw new IOException("mkdir failed: " + p.getName());
        }
        FileOutputStream fo = new FileOutputStream(f, false);
        try {
            fo.write(data);
            fo.flush();
            try { fo.getFD().sync(); } catch (Throwable ignored) {
            }
        } finally {
            fo.close();
        }
        return f.isFile() && sha256(readFile(f)).equals(sha256(data));
    }

    private static void restoreFrom(Context c, File bk) {
        try {
            byte[] b = readFile(bk);
            if (b != null) writeBytes(target(c), b);
        } catch (Throwable ignored) {
        }
    }

    /** 同步模板里的 dplayer.html 到已安装站点。调用方负责日志/UI 提示。 */
    static synchronized Result sync(Context c, String trigger) {
        Result r = new Result();
        Status before = inspect(c);
        r.status = before;
        if (!before.installed) {
            r.ok = false;
            r.state = "未安装";
            r.message = "未检测到已安装的影视站，跳过 dplayer 同步";
            r.status = inspect(c);
            return r;
        }
        byte[] tpl = readTemplate(c);
        if (tpl == null || tpl.length < 1000) {
            r.ok = false;
            r.state = "可更新";
            r.message = "模板包缺少 dplayer.html（assets/" + TPL_ASSET + " → " + TPL_ENTRY + "）";
            writePrefs(c, "failed", r.message, r.message);
            log(c, "FAIL trigger=" + trigger + " " + r.message);
            r.status = inspect(c);
            return r;
        }
        String th = sha256(tpl);
        File tf = target(c);
        if (tf.isFile() && th.equals(before.targetHash)) {
            r.ok = true;
            r.changed = false;
            r.state = "已是最新";
            r.message = "dplayer.html 已是最新（" + (before.templateVersion.isEmpty() ? "当前打包版" : before.templateVersion) + "）";
            writePrefs(c, "uptodate", "", r.message);
            log(c, "OK trigger=" + trigger + " already latest hash=" + shortHash(th));
            r.status = inspect(c);
            return r;
        }
        File bk = backup(c);
        boolean hadTarget = tf.isFile();
        try {
            if (hadTarget) {
                byte[] cur = readFile(tf);
                if (cur == null) throw new IOException("读取原文件失败");
                if (!writeBytes(bk, cur)) throw new IOException("写入备份校验失败");
                log(c, "backup trigger=" + trigger + " oldHash=" + shortHash(before.targetHash)
                        + " size=" + cur.length + " -> " + bk.getName());
            }
            File tmp = temp(c);
            if (tmp.exists()) tmp.delete();
            if (!writeBytes(tmp, tpl)) throw new IOException("写入临时文件校验失败");
            boolean moved = tmp.renameTo(tf);
            if (!moved) {
                // 部分环境 rename 不能覆盖，退化为直接写并复核
                if (!writeBytes(tf, tpl)) throw new IOException("替换原文件校验失败");
                tmp.delete();
            }
            byte[] after = readFile(tf);
            if (after == null || !th.equals(sha256(after))) throw new IOException("替换后哈希不一致");
            r.ok = true;
            r.changed = true;
            r.state = "已更新";
            r.message = "已同步为 " + (before.templateVersion.isEmpty() ? "当前打包版" : before.templateVersion)
                    + (hadTarget ? "（原文件已备份）" : "（原文件不存在，已新建）");
            writePrefs(c, STATE_UPDATED, "", r.message);
            log(c, "OK trigger=" + trigger + " updated newHash=" + shortHash(th)
                    + " oldHash=" + (before.targetHash.isEmpty() ? "-" : shortHash(before.targetHash))
                    + " backup=" + (hadTarget ? "yes" : "no"));
            r.status = inspect(c);
            return r;
        } catch (Throwable e) {
            r.ok = false;
            r.changed = false;
            r.state = "可更新";
            String err = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            if (hadTarget && bk.isFile()) {
                restoreFrom(c, bk);
                r.rolledBack = true;
                err = err + "（已自动回滚原文件）";
            }
            try { temp(c).delete(); } catch (Throwable ignored) {
            }
            r.message = "dplayer.html 同步失败：" + err;
            writePrefs(c, r.rolledBack ? "rolledback" : "failed", err, r.message);
            log(c, "FAIL trigger=" + trigger + " " + err);
            r.status = inspect(c);
            return r;
        }
    }

    /** 手工回滚到同步前备份（dplayer.html.bak-agentos）。 */
    static synchronized Result rollback(Context c) {
        Result r = new Result();
        File bk = backup(c);
        if (!bk.isFile()) {
            r.ok = false;
            r.message = "没有可回滚的备份（尚未执行过同步）";
            r.state = "无备份";
            r.status = inspect(c);
            return r;
        }
        try {
            byte[] b = readFile(bk);
            if (b == null) throw new IOException("读取备份失败");
            File tf = target(c);
            File tmp = temp(c);
            if (tmp.exists()) tmp.delete();
            if (!writeBytes(tmp, b)) throw new IOException("写入临时文件校验失败");
            if (!tmp.renameTo(tf)) {
                if (!writeBytes(tf, b)) throw new IOException("恢复备份校验失败");
                tmp.delete();
            }
            String bh = sha256(b);
            byte[] after = readFile(tf);
            if (after == null || !bh.equals(sha256(after))) throw new IOException("回滚后哈希不一致");
            r.ok = true;
            r.changed = true;
            r.state = "已回滚";
            r.message = "已回滚到同步前备份（hash=" + shortHash(bh) + "）";
            writePrefs(c, STATE_ROLLEDBACK, "", r.message);
            log(c, "OK rollback restored hash=" + shortHash(bh) + " size=" + b.length);
            r.status = inspect(c);
            return r;
        } catch (Throwable e) {
            String err = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            r.ok = false;
            r.message = "回滚失败：" + err;
            writePrefs(c, "failed", err, r.message);
            log(c, "FAIL rollback " + err);
            r.status = inspect(c);
            return r;
        }
    }

    private static String shortHash(String h) {
        if (h == null || h.length() <= 12) return h == null ? "" : h;
        return h.substring(0, 12);
    }
}