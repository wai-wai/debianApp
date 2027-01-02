package com.agentos.vmprobe;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * 3.5.152：主 App 活跃投屏会话持久化（纯 JVM，无 Android 依赖，主机 harness 可直接测试）。
 *
 * <p>仅写入 App 私有目录（由调用方传入 {@code getFilesDir()} 下文件），用于 CastService 被系统杀进程后
 * START_STICKY 重建时恢复上次投屏：接收端 UDN/名称/控制地址、源类型与源地址（含恢复所需 Referer/UA/Cookie）、
 * 标题、字幕轨道、播放队列/下标/模式/下一项、进度、播放状态、远端音量/静音与历史关联。
 * 敏感请求头只落本地私有文件，绝不写入日志或诊断摘要。
 */
public final class CastActiveSessionStore {

    private CastActiveSessionStore() {
    }

    public static final int VERSION = 1;
    /** 快照新鲜窗口：超过 24h 清理且不自动恢复。 */
    public static final long TTL_MS = 24L * 60L * 60L * 1000L;
    /** 进度节流：最多每 5 秒写一次。 */
    public static final long PROGRESS_INTERVAL_MS = 5_000L;
    /** 状态/队列/音量等签名变化的最小写盘间隔，避免高频抖动。 */
    public static final long STATE_MIN_INTERVAL_MS = 300L;
    /** 3.5.152：进程重建恢复窗口/退避纯逻辑（CastService 与主机 harness 共用）。 */
    public static final long RESTORE_WINDOW_MS = 30_000L;
    public static final long RESTORE_BASE_MS = 1_000L;
    public static final long RESTORE_MAX_MS = 6_000L;

    public static long restoreRetryDelayMs(int attempt) {
        int n = Math.max(1, Math.min(attempt, 6));
        return Math.min(RESTORE_MAX_MS, RESTORE_BASE_MS << (n - 1));
    }

    public static boolean restoreWindowExpired(long elapsedMs) {
        return Math.max(0L, elapsedMs) >= RESTORE_WINDOW_MS;
    }

    public static final class Snapshot {
        public int version = VERSION;
        public long savedAtMs;

        public String deviceUdn = "";
        public String deviceName = "";
        public String deviceIp = "";
        public String deviceLocation = "";
        public String avControlUrl = "";
        public String avServiceType = "";
        public String avEventUrl = "";
        public String rcControlUrl = "";
        public String rcServiceType = "";
        public String rcEventUrl = "";

        public boolean direct;
        public String directMime = "";
        public String sourceUrl = "";
        public String kind = "";
        public String title = "";
        public String pageUrl = "";
        public String userAgent = "";
        public String referer = "";
        public String cookie = "";
        public String subtitleUrl = "";
        public String subtitleName = "";
        public String subtitleMime = "";
        public String subtitleLang = "zh-CN";
        public String subtitleEncoding = "auto";

        public String proxySessionId = "";
        public String proxyToken = "";
        public String proxyUrl = "";
        public String proxyLanIp = "";
        public int proxyPort;

        public String histId = "";
        public String histSource = "";
        public String histPath = "";
        public String histTitle = "";
        public String histPageUrl = "";
        public String histDeviceName = "";
        public String histDeviceIp = "";
        public String histUdn = "";
        public String histKind = "";
        public String histPlayMode = "seq";
        public int histPlaylistIndex = -1;
        public List<String> histQueue = new ArrayList<>();
        public long histStartAt;

        public long posMs;
        public long durMs;
        public String state = "";
        /** 3.5.163：中断前播放/暂停意图（PLAYING/PAUSED_PLAYBACK），不依赖瞬时 state=RECONNECTING。 */
        public String rememberedState = "";
        /** 3.5.163：中断上下文写入时间与原因（仅用于本地续播与诊断，不含敏感信息）。 */
        public long interruptedAtMs;
        public String interruptReason = "";
        /** 3.5.164：AutoNext 开关与页面下一集线索（中断续播上下文持久化）。 */
        public boolean autoNextEnabled = true;
        public boolean pageHasNext;
        public int volume = -1;
        public boolean volumeKnown;
        public boolean volumeUnsupported;
        public boolean muted;
        public boolean seenActive;
        /** 3.5.168：睡眠定时绑定的会话标识（进程重建后用于只恢复同一会话的定时，避免误停新投屏）。 */
        public String sleepSessionKey = "";

        /** 下一项快照（来自队列/预载信息，best-effort；敏感 URL 仅本地落盘）。 */
        public String nextRel = "";
        public String nextTitle = "";
        public String nextUrl = "";
        public String nextKind = "";

        public boolean isFresh(long now) {
            if (savedAtMs <= 0) return false;
            long age = now - savedAtMs;
            return age >= -60_000L && age <= TTL_MS;
        }

        public long ageMs(long now) {
            return Math.max(0L, now - savedAtMs);
        }

        /** 无敏感头的可读摘要（用于诊断/日志）。 */
        public String redactedSummary() {
            String dev = deviceName.isEmpty() ? deviceIp : deviceName;
            return safe(title).isEmpty() ? "(无标题)" : safe(title)
                    + " · " + (dev.isEmpty() ? "未知设备" : dev)
                    + " · " + (!state.isEmpty() ? state : "未知状态")
                    + (durMs > 0 ? (" · " + formatMs(posMs) + "/" + formatMs(durMs)) : "");
        }

        /** 按队列/当前下标/模式推算“下一项”路径（仅用于快照保存；随机/单曲模式保守返回）。 */
        public void computeNextHint() {
            nextRel = "";
            nextTitle = "";
            nextUrl = "";
            nextKind = "";
            if (histQueue == null || histQueue.isEmpty()) return;
            int idx = histPlaylistIndex;
            if (idx < 0 || idx >= histQueue.size()) return;
            String mode = safe(histPlayMode).trim().toLowerCase(java.util.Locale.ROOT);
            if (!"list".equals(mode) && !"one".equals(mode) && !"shuffle".equals(mode)) mode = "seq";
            int ni = -1;
            if ("one".equals(mode)) ni = idx;
            else if ("list".equals(mode)) ni = (idx + 1) % histQueue.size();
            else if ("seq".equals(mode)) ni = idx + 1 < histQueue.size() ? idx + 1 : -1;
            else if ("shuffle".equals(mode)) ni = histQueue.size() > 1 ? ((idx + 1) % histQueue.size()) : idx;
            if (ni >= 0 && ni < histQueue.size()) {
                String rel = safe(histQueue.get(ni)).trim();
                if (!rel.isEmpty()) {
                    nextRel = rel;
                    int slash = rel.lastIndexOf('/');
                    nextTitle = slash >= 0 && slash + 1 < rel.length() ? rel.substring(slash + 1) : rel;
                }
            }
        }
    }

    /** 进度 5 秒 / 状态签名变化节流的纯逻辑控制器。 */
    public static final class Throttle {
        private long lastSaveAt;
        private long lastPos = -1;
        private String lastSig = "";

        public void reset() {
            lastSaveAt = 0;
            lastPos = -1;
            lastSig = "";
        }

        public long lastSaveAt() {
            return lastSaveAt;
        }

        public boolean shouldSave(long now, long posMs, String signature, boolean force) {
            long p = Math.max(0L, posMs);
            String sig = signature == null ? "" : signature;
            if (force) return true;
            if (lastSaveAt <= 0) return true;
            long elapsed = now - lastSaveAt;
            if (!sig.equals(lastSig)) {
                return elapsed >= STATE_MIN_INTERVAL_MS;
            }
            return elapsed >= PROGRESS_INTERVAL_MS && p != lastPos;
        }

        public void markSaved(long now, long posMs, String signature) {
            lastSaveAt = now;
            lastPos = Math.max(0L, posMs);
            lastSig = signature == null ? "" : signature;
        }
    }

    /** 原子写入（同目录临时文件 → rename）；失败抛 IOException 由调用方静默降级。 */
    public static void save(File file, Snapshot s) throws Exception {
        if (file == null || s == null) throw new IllegalArgumentException("file/snapshot null");
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        Properties p = encode(s);
        File tmp = new File(parent, file.getName() + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(tmp);
             Writer w = new OutputStreamWriter(fos, StandardCharsets.UTF_8)) {
            p.store(w, null);
            w.flush();
            try { fos.getFD().sync(); } catch (Throwable ignored) {}
        }
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (Throwable atomicFail) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        try { tmp.delete(); } catch (Throwable ignored) {}
    }

    public static Snapshot load(File file) {
        if (file == null || !file.isFile()) return null;
        try (FileInputStream fis = new FileInputStream(file);
             Reader r = new InputStreamReader(fis, StandardCharsets.UTF_8)) {
            Properties p = new Properties();
            p.load(r);
            return decode(p);
        } catch (Throwable e) {
            return null;
        }
    }

    public static void clear(File file) {
        if (file == null) return;
        try { if (file.exists()) file.delete(); } catch (Throwable ignored) {}
        try { File tmp = new File(file.getParentFile(), file.getName() + ".tmp"); if (tmp.exists()) tmp.delete(); }
        catch (Throwable ignored) {}
    }

    /** 过期清理：返回 true 表示已清理过期/损坏/缺失版本文件。 */
    public static boolean cleanupIfExpired(File file, long now) {
        Snapshot s = load(file);
        if (file != null && file.exists() && s == null) {
            clear(file);
            return true;
        }
        if (s == null) return false;
        if (!s.isFresh(now)) {
            clear(file);
            return true;
        }
        return false;
    }

    public static Properties encode(Snapshot s) {
        Properties p = new Properties();
        p.setProperty("version", String.valueOf(VERSION));
        p.setProperty("savedAtMs", String.valueOf(s.savedAtMs));
        p.setProperty("deviceUdn", safe(s.deviceUdn));
        p.setProperty("deviceName", safe(s.deviceName));
        p.setProperty("deviceIp", safe(s.deviceIp));
        p.setProperty("deviceLocation", safe(s.deviceLocation));
        p.setProperty("avControlUrl", safe(s.avControlUrl));
        p.setProperty("avServiceType", safe(s.avServiceType));
        p.setProperty("avEventUrl", safe(s.avEventUrl));
        p.setProperty("rcControlUrl", safe(s.rcControlUrl));
        p.setProperty("rcServiceType", safe(s.rcServiceType));
        p.setProperty("rcEventUrl", safe(s.rcEventUrl));
        p.setProperty("direct", String.valueOf(s.direct));
        p.setProperty("directMime", safe(s.directMime));
        p.setProperty("sourceUrl", safe(s.sourceUrl));
        p.setProperty("kind", safe(s.kind));
        p.setProperty("title", safe(s.title));
        p.setProperty("pageUrl", safe(s.pageUrl));
        p.setProperty("userAgent", safe(s.userAgent));
        p.setProperty("referer", safe(s.referer));
        p.setProperty("cookie", safe(s.cookie));
        p.setProperty("subtitleUrl", safe(s.subtitleUrl));
        p.setProperty("subtitleName", safe(s.subtitleName));
        p.setProperty("subtitleMime", safe(s.subtitleMime));
        p.setProperty("subtitleLang", safe(s.subtitleLang));
        p.setProperty("subtitleEncoding", safe(s.subtitleEncoding));
        p.setProperty("proxySessionId", safe(s.proxySessionId));
        p.setProperty("proxyToken", safe(s.proxyToken));
        p.setProperty("proxyUrl", safe(s.proxyUrl));
        p.setProperty("proxyLanIp", safe(s.proxyLanIp));
        p.setProperty("proxyPort", String.valueOf(s.proxyPort));
        p.setProperty("histId", safe(s.histId));
        p.setProperty("histSource", safe(s.histSource));
        p.setProperty("histPath", safe(s.histPath));
        p.setProperty("histTitle", safe(s.histTitle));
        p.setProperty("histPageUrl", safe(s.histPageUrl));
        p.setProperty("histDeviceName", safe(s.histDeviceName));
        p.setProperty("histDeviceIp", safe(s.histDeviceIp));
        p.setProperty("histUdn", safe(s.histUdn));
        p.setProperty("histKind", safe(s.histKind));
        p.setProperty("histPlayMode", safe(s.histPlayMode));
        p.setProperty("histPlaylistIndex", String.valueOf(s.histPlaylistIndex));
        p.setProperty("histStartAt", String.valueOf(s.histStartAt));
        p.setProperty("histQueueCount", String.valueOf(s.histQueue == null ? 0 : s.histQueue.size()));
        if (s.histQueue != null) {
            for (int i = 0; i < s.histQueue.size(); i++) {
                p.setProperty("histQueue." + i, safe(s.histQueue.get(i)));
            }
        }
        p.setProperty("posMs", String.valueOf(Math.max(0L, s.posMs)));
        p.setProperty("durMs", String.valueOf(Math.max(0L, s.durMs)));
        p.setProperty("state", safe(s.state));
        p.setProperty("rememberedState", safe(s.rememberedState));
        p.setProperty("interruptedAtMs", String.valueOf(Math.max(0L, s.interruptedAtMs)));
        p.setProperty("interruptReason", safe(s.interruptReason));
        p.setProperty("autoNextEnabled", String.valueOf(s.autoNextEnabled));
        p.setProperty("pageHasNext", String.valueOf(s.pageHasNext));
        p.setProperty("volume", String.valueOf(s.volume));
        p.setProperty("volumeKnown", String.valueOf(s.volumeKnown));
        p.setProperty("volumeUnsupported", String.valueOf(s.volumeUnsupported));
        p.setProperty("muted", String.valueOf(s.muted));
        p.setProperty("seenActive", String.valueOf(s.seenActive));
        p.setProperty("sleepSessionKey", safe(s.sleepSessionKey));
        p.setProperty("nextRel", safe(s.nextRel));
        p.setProperty("nextTitle", safe(s.nextTitle));
        p.setProperty("nextUrl", safe(s.nextUrl));
        p.setProperty("nextKind", safe(s.nextKind));
        return p;
    }

    public static Snapshot decode(Properties p) {
        if (p == null) return null;
        try {
            int ver = parseInt(p.getProperty("version"), 0);
            if (ver != VERSION) return null;
            Snapshot s = new Snapshot();
            s.savedAtMs = parseLong(p.getProperty("savedAtMs"), 0);
            if (s.savedAtMs <= 0) return null;
            s.deviceUdn = p.getProperty("deviceUdn", "");
            s.deviceName = p.getProperty("deviceName", "");
            s.deviceIp = p.getProperty("deviceIp", "");
            s.deviceLocation = p.getProperty("deviceLocation", "");
            s.avControlUrl = p.getProperty("avControlUrl", "");
            s.avServiceType = p.getProperty("avServiceType", "");
            s.avEventUrl = p.getProperty("avEventUrl", "");
            s.rcControlUrl = p.getProperty("rcControlUrl", "");
            s.rcServiceType = p.getProperty("rcServiceType", "");
            s.rcEventUrl = p.getProperty("rcEventUrl", "");
            s.direct = parseBool(p.getProperty("direct"));
            s.directMime = p.getProperty("directMime", "");
            s.sourceUrl = p.getProperty("sourceUrl", "");
            s.kind = p.getProperty("kind", "");
            s.title = p.getProperty("title", "");
            s.pageUrl = p.getProperty("pageUrl", "");
            s.userAgent = p.getProperty("userAgent", "");
            s.referer = p.getProperty("referer", "");
            s.cookie = p.getProperty("cookie", "");
            s.subtitleUrl = p.getProperty("subtitleUrl", "");
            s.subtitleName = p.getProperty("subtitleName", "");
            s.subtitleMime = p.getProperty("subtitleMime", "");
            s.subtitleLang = p.getProperty("subtitleLang", "zh-CN");
            s.subtitleEncoding = p.getProperty("subtitleEncoding", "auto");
            s.proxySessionId = p.getProperty("proxySessionId", "");
            s.proxyToken = p.getProperty("proxyToken", "");
            s.proxyUrl = p.getProperty("proxyUrl", "");
            s.proxyLanIp = p.getProperty("proxyLanIp", "");
            s.proxyPort = parseInt(p.getProperty("proxyPort"), 0);
            s.histId = p.getProperty("histId", "");
            s.histSource = p.getProperty("histSource", "");
            s.histPath = p.getProperty("histPath", "");
            s.histTitle = p.getProperty("histTitle", "");
            s.histPageUrl = p.getProperty("histPageUrl", "");
            s.histDeviceName = p.getProperty("histDeviceName", "");
            s.histDeviceIp = p.getProperty("histDeviceIp", "");
            s.histUdn = p.getProperty("histUdn", "");
            s.histKind = p.getProperty("histKind", "");
            s.histPlayMode = p.getProperty("histPlayMode", "seq");
            s.histPlaylistIndex = parseInt(p.getProperty("histPlaylistIndex"), -1);
            s.histStartAt = parseLong(p.getProperty("histStartAt"), 0);
            int qc = Math.max(0, Math.min(100, parseInt(p.getProperty("histQueueCount"), 0)));
            s.histQueue = new ArrayList<>();
            for (int i = 0; i < qc; i++) {
                String one = p.getProperty("histQueue." + i, "").trim();
                if (!one.isEmpty()) s.histQueue.add(one);
            }
            s.posMs = Math.max(0L, parseLong(p.getProperty("posMs"), 0));
            s.durMs = Math.max(0L, parseLong(p.getProperty("durMs"), 0));
            s.state = p.getProperty("state", "");
            s.rememberedState = p.getProperty("rememberedState", "");
            s.interruptedAtMs = Math.max(0L, parseLong(p.getProperty("interruptedAtMs"), 0));
            s.interruptReason = p.getProperty("interruptReason", "");
            s.autoNextEnabled = !"false".equalsIgnoreCase(safe(p.getProperty("autoNextEnabled", "true")).trim());
            s.pageHasNext = parseBool(p.getProperty("pageHasNext"));
            s.volume = parseInt(p.getProperty("volume"), -1);
            s.volumeKnown = parseBool(p.getProperty("volumeKnown"));
            s.volumeUnsupported = parseBool(p.getProperty("volumeUnsupported"));
            s.muted = parseBool(p.getProperty("muted"));
            s.seenActive = parseBool(p.getProperty("seenActive"));
            s.sleepSessionKey = p.getProperty("sleepSessionKey", "");
            s.nextRel = p.getProperty("nextRel", "");
            s.nextTitle = p.getProperty("nextTitle", "");
            s.nextUrl = p.getProperty("nextUrl", "");
            s.nextKind = p.getProperty("nextKind", "");
            return s;
        } catch (Throwable e) {
            return null;
        }
    }

    /** 校验是否具备恢复所需的最小字段；返回空串表示可恢复，否则中文原因。 */
    public static String validateForRestore(Snapshot s) {
        if (s == null) return "快照不存在";
        if (s.direct) {
            if (safe(s.sourceUrl).trim().isEmpty()) return "快照缺少直连媒体地址";
            if (safe(s.deviceUdn).isEmpty() && safe(s.deviceIp).isEmpty()) return "快照缺少接收端信息";
            return "";
        }
        if (safe(s.sourceUrl).trim().isEmpty()) return "快照缺少媒体源地址";
        if (safe(s.deviceUdn).isEmpty() && safe(s.deviceIp).isEmpty()) return "快照缺少接收端信息";
        return "";
    }

    public static String safe(String v) {
        return v == null ? "" : v;
    }

    private static boolean parseBool(String v) {
        return "true".equalsIgnoreCase(safe(v).trim());
    }

    private static int parseInt(String v, int def) {
        try { return Integer.parseInt(safe(v).trim()); } catch (Throwable e) { return def; }
    }

    private static long parseLong(String v, long def) {
        try { return Long.parseLong(safe(v).trim()); } catch (Throwable e) { return def; }
    }

    public static String formatMs(long ms) {
        long t = Math.max(0L, ms);
        long h = t / 3600000L;
        long m = (t / 60000L) % 60L;
        long sec = (t / 1000L) % 60L;
        if (h > 0) return String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, sec);
        return String.format(java.util.Locale.US, "%02d:%02d", m, sec);
    }
}
