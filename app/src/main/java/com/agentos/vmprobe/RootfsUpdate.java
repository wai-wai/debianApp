package com.agentos.vmprobe;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * 3.4.60-c rootfs 热更新：Gitee Release 附件分卷 + manifest。
 *
 * 背景：rootfs.tar.gz 148MB 超 Gitee 单附件 100MB 上限，切成 ≤80MB 分卷；
 * manifest.json 记录版本、整包与分卷的 size/sha256。App 侧逐卷下载、逐卷校验、
 * 合并后校验整包，替换 rootfs.tar.gz，再走 rebuild 流程重解包。
 *
 * 版本口径：本地 files/rootfs-version.txt 存当前 rootfs 对应的 manifest.version，
 * 缺省视为 "bundled"（随 APK 内置镜像装的）。manifest.version 与本地不同 → 有新版。
 * 整个类都是阻塞 IO，调用方必须放在后台线程。
 */
final class RootfsUpdate {

    /** manifest 附件地址（release tag 固定为 rootfs，每次发新 rootfs 就更新这个 release 的附件） */
    static final String MANIFEST_URL =
            "https://gitee.com/smalleryuan/debian-app/releases/download/rootfs/manifest.json";
    /** 分卷附件的目录前缀，与 MANIFEST_URL 同一 release */
    static final String PARTS_BASE =
            "https://gitee.com/smalleryuan/debian-app/releases/download/rootfs/";

    interface Log {
        void line(String s);
    }

    private RootfsUpdate() {
    }

    // ---------------- 版本 ----------------

    static String localVersion(File files) {
        File vf = new File(files, "rootfs-version.txt");
        try (FileInputStream in = new FileInputStream(vf)) {
            byte[] buf = new byte[128];
            int n = in.read(buf);
            String s = n <= 0 ? "" : new String(buf, 0, n, "UTF-8").trim();
            return s.isEmpty() ? "bundled" : s;
        } catch (Throwable e) {
            return "bundled";
        }
    }

    static void markLocal(File files, String version) {
        try (FileOutputStream out = new FileOutputStream(new File(files, "rootfs-version.txt"))) {
            out.write(version.getBytes("UTF-8"));
        } catch (Throwable ignored) {
        }
    }

    /** 首次启用版本记录：只有还没写过版本文件时才落 "bundled"，别覆盖热更新写进去的值 */
    static void ensureInitialMark(File files) {
        if (!new File(files, "rootfs-version.txt").exists()) {
            markLocal(files, "bundled");
        }
    }

    // ---------------- 检查 ----------------

    /**
     * 拉 manifest 比版本。网络失败 / 解析失败 / 已是最新都返回 null（原因打日志），
     * 有新版时返回 manifest 对象。只拉 manifest（几 KB），不下载分卷。
     */
    static JSONObject check(File files, Log log) {
        String body = httpGet(MANIFEST_URL, 12000);
        if (body == null) {
            log.line("[rootfs] 更新检查失败：manifest 拉不到（网络或仓库侧）");
            return null;
        }
        try {
            JSONObject m = new JSONObject(body);
            String v = m.getString("version");
            if (!m.has("sha256") || !m.has("parts")) {
                log.line("[rootfs] manifest 缺字段（sha256/parts），跳过");
                return null;
            }
            String local = localVersion(files);
            if (v.equals(local)) {
                log.line("[rootfs] 已是最新版本 " + v);
                return null;
            }
            log.line("[rootfs] 有新版：manifest=" + v + "，本地=" + local);
            return m;
        } catch (Throwable e) {
            log.line("[rootfs] manifest 解析失败: " + e);
            return null;
        }
    }

    // ---------------- 下载与合并 ----------------

    /**
     * 下载全部分卷 → 逐卷 sha256 → 合并成 rootfs.tar.gz.new → 整包 sha256 →
     * 校验全过才替换正式 tar（旧的保留到最后一刻，中途断网不会把现有镜像弄坏）。
     * 成功返回新版本号；失败抛异常，调用方负责提示。
     */
    static String download(File files, JSONObject manifest, Log log) throws Exception {
        String version = manifest.getString("version");
        String totalSha = manifest.getString("sha256");
        long totalSize = manifest.getLong("size");
        JSONArray parts = manifest.getJSONArray("parts");

        File partDir = new File(files, "cache/rootfs-parts");
        if (!partDir.isDirectory() && !partDir.mkdirs()) {
            throw new Exception("建不了分卷缓存目录 " + partDir);
        }

        File[] downloaded = new File[parts.length()];
        long sum = 0;
        for (int i = 0; i < parts.length(); i++) {
            JSONObject p = parts.getJSONObject(i);
            String name = p.getString("name");
            long size = p.getLong("size");
            String sha = p.getString("sha256");
            File f = new File(partDir, name);
            log.line("[rootfs] 下载分卷 " + (i + 1) + "/" + parts.length()
                    + "（" + size / 1024 / 1024 + " MB）…");
            httpGetToFile(PARTS_BASE + name, f, 30000);
            if (f.length() != size) {
                throw new Exception(name + " 大小不符：要 " + size + " 实得 " + f.length());
            }
            String got = sha256(f);
            if (!got.equals(sha)) {
                throw new Exception(name + " sha256 不符：要 " + sha + " 实得 " + got);
            }
            downloaded[i] = f;
            sum += size;
        }
        if (sum != totalSize) {
            throw new Exception("分卷总大小 " + sum + " ≠ manifest 记录 " + totalSize);
        }

        File out = new File(files, "rootfs.tar.gz.new");
        log.line("[rootfs] 合并分卷并校验整包…");
        try (FileOutputStream o = new FileOutputStream(out)) {
            for (File f : downloaded) {
                try (FileInputStream in = new FileInputStream(f)) {
                    byte[] buf = new byte[1 << 20];
                    int n;
                    while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
                }
            }
            o.flush();
        }
        String got = sha256(out);
        if (!got.equals(totalSha)) {
            out.delete();
            throw new Exception("整包 sha256 不符：要 " + totalSha + " 实得 " + got);
        }

        File tar = new File(files, "rootfs.tar.gz");
        if (tar.exists() && !tar.delete()) {
            throw new Exception("旧 rootfs.tar.gz 删不掉，新包留在 rootfs.tar.gz.new");
        }
        if (!out.renameTo(tar)) {
            throw new Exception("rootfs.tar.gz.new 改名失败");
        }
        for (File f : downloaded) f.delete();
        log.line("[rootfs] 新镜像就位（" + version + "，" + tar.length() / 1024 / 1024 + " MB）");
        return version;
    }

    // ---------------- 基础件 ----------------

    private static HttpURLConnection open(String url, int timeoutMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(timeoutMs);
        c.setReadTimeout(timeoutMs);
        c.setRequestProperty("User-Agent", "AgentOS/1.0 (Android)");
        return c;
    }

    private static String httpGet(String url, int timeoutMs) {
        try {
            HttpURLConnection c = open(url, timeoutMs);
            int code = c.getResponseCode();
            if (code != 200) {
                c.disconnect();
                return null;
            }
            try (InputStream in = c.getInputStream()) {
                StringBuilder sb = new StringBuilder();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) sb.append(new String(buf, 0, n, "UTF-8"));
                return sb.toString();
            } finally {
                c.disconnect();
            }
        } catch (Throwable e) {
            return null;
        }
    }

    private static void httpGetToFile(String url, File f, int timeoutMs) throws Exception {
        HttpURLConnection c = open(url, timeoutMs);
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new Exception("HTTP " + code + " 下载 " + url);
            InputStream in = c.getInputStream();
            FileOutputStream out = new FileOutputStream(f);
            byte[] buf = new byte[1 << 20];
            try {
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                out.flush();
            } finally {
                try { out.close(); } catch (Throwable ignored) {}
                try { in.close(); } catch (Throwable ignored) {}
            }
        } finally {
            c.disconnect();
        }
    }

    private static String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[1 << 20];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
