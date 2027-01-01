package com.agentos.vmprobe;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 3.5.164：投屏中断会话上下文持久化（App 私有 JSON，纯 JVM，无 Android 依赖）。
 *
 * <p>在 3.5.163 中断续播快照基础上，把媒体 URL/页面 URL/标题/位置/时长/队列/音量/静音/AutoNext/
 * 播放暂停态/历史线索/时间戳写入独立 JSON 文件，供主 App 进程被杀或重启后仍可在首页与 LanPortal
 * 中断面板显示并切换其他在线接收端续播。24h TTL、版本号、损坏/缺字段/IO 异常安全降级并清理；
 * 敏感字段仅保存在 App 私有目录，不写日志、不对外回显。
 */
public final class CastInterruptedSwitchStore {

    private CastInterruptedSwitchStore() {
    }

    public static final int VERSION = 1;
    public static final long TTL_MS = CastDeviceSwitchPolicy.CONTEXT_TTL_MS;
    public static final String FILE_NAME = "cast_interrupted_switch.json";
    public static final int MAX_QUEUE = 100;
    public static final int MAX_STRING_LEN = 8192;
    public static final int MAX_REASON_LEN = 300;

    public static final String STATUS_OK = "ok";
    public static final String STATUS_MISSING = "missing";
    public static final String STATUS_CORRUPT = "corrupt";
    public static final String STATUS_UNKNOWN_VERSION = "unknown_version";
    public static final String STATUS_MISSING_FIELDS = "missing_fields";
    public static final String STATUS_EXPIRED = "expired";
    public static final String STATUS_IO_ERROR = "io_error";
    public static final String STATUS_MIGRATED = "migrated";

    /** JSON 解码结果（含错误分类，供测试与安全降级使用）。 */
    public static final class Decoded {
        public CastActiveSessionStore.Snapshot snapshot;
        public String status = STATUS_OK;
        public boolean ok() { return snapshot != null; }
    }

    /** 文件读取/清理结果（仅本地逻辑，不含任何敏感内容）。 */
    public static final class LoadResult {
        public CastActiveSessionStore.Snapshot snapshot;
        public String status = STATUS_MISSING;
        public boolean cleaned;
        public boolean ok() { return snapshot != null; }
    }

    /**
     * 生命周期策略：中断时保存；切换成功/手动放弃/显式停止/新投屏清理；切换失败保留可重试。
     * 返回 "save" / "keep" / "clear"。
     */
    public static String lifecycleAction(String event) {
        String e = event == null ? "" : event.trim().toLowerCase(java.util.Locale.ROOT);
        if ("interrupted".equals(e) || "interrupt".equals(e)) return "save";
        if ("switch_failed".equals(e) || "switch_fail".equals(e)) return "keep";
        if ("switch_ok".equals(e) || "switch_success".equals(e)
                || "abandon".equals(e) || "abandoned".equals(e)
                || "stop".equals(e) || "stopped".equals(e)
                || "explicit_stop".equals(e) || "new_cast".equals(e)
                || "newcast".equals(e) || "expired".equals(e)
                || e.startsWith("end_")) return "clear";
        // 未知生命周期事件默认清理，避免旧中断卡幽灵残留。
        return "clear";
    }

    /** 按生命周期事件执行文件状态变更（纯 JVM，可用于单测与统一收口）。 */
    public static void applyLifecycle(File jsonFile, File legacyFile, String event,
                                      CastActiveSessionStore.Snapshot snapshot, long now) throws Exception {
        String action = lifecycleAction(event);
        if ("save".equals(action)) {
            if (snapshot == null) return;
            save(jsonFile, snapshot);
            clear(legacyFile);
        } else if ("keep".equals(action)) {
            // 保留原文件供重试，不覆盖。
        } else {
            clear(jsonFile);
            clear(legacyFile);
        }
    }

    public static String encode(CastActiveSessionStore.Snapshot s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(1024);
        sb.append("{\n");
        kvNum(sb, "version", VERSION, true);
        kvNum(sb, "savedAtMs", Math.max(0L, s.savedAtMs), true);
        kvNum(sb, "interruptedAtMs", Math.max(0L, s.interruptedAtMs), true);
        kvStr(sb, "interruptReason", limit(s.interruptReason, MAX_REASON_LEN), true);
        kvStr(sb, "rememberedState", normalizeRemembered(s), true);
        kvStr(sb, "state", safe(s.state), true);
        kvBool(sb, "autoNextEnabled", s.autoNextEnabled, true);
        kvBool(sb, "pageHasNext", s.pageHasNext, true);
        kvNum(sb, "posMs", Math.max(0L, s.posMs), true);
        kvNum(sb, "durMs", Math.max(0L, s.durMs), true);
        kvNum(sb, "volume", s.volume, true);
        kvBool(sb, "volumeKnown", s.volumeKnown, true);
        kvBool(sb, "volumeUnsupported", s.volumeUnsupported, true);
        kvBool(sb, "muted", s.muted, true);
        kvBool(sb, "seenActive", s.seenActive, true);
        kvStr(sb, "title", limit(s.title, MAX_STRING_LEN), true);
        kvStr(sb, "pageUrl", limit(s.pageUrl, MAX_STRING_LEN), true);
        kvStr(sb, "sourceUrl", limit(s.sourceUrl, MAX_STRING_LEN), true);
        kvStr(sb, "kind", safe(s.kind), true);
        kvBool(sb, "direct", s.direct, true);
        kvStr(sb, "directMime", safe(s.directMime), true);
        // 原接收端信息（用于候选过滤排除故障设备）
        kvStr(sb, "deviceUdn", safe(s.deviceUdn), true);
        kvStr(sb, "deviceName", safe(s.deviceName), true);
        kvStr(sb, "deviceIp", safe(s.deviceIp), true);
        kvStr(sb, "deviceLocation", limit(s.deviceLocation, MAX_STRING_LEN), true);
        kvStr(sb, "avControlUrl", limit(s.avControlUrl, MAX_STRING_LEN), true);
        kvStr(sb, "avServiceType", safe(s.avServiceType), true);
        kvStr(sb, "avEventUrl", limit(s.avEventUrl, MAX_STRING_LEN), true);
        kvStr(sb, "rcControlUrl", limit(s.rcControlUrl, MAX_STRING_LEN), true);
        kvStr(sb, "rcServiceType", safe(s.rcServiceType), true);
        kvStr(sb, "rcEventUrl", limit(s.rcEventUrl, MAX_STRING_LEN), true);
        // 代理/直连恢复所需（仅私有文件，不写日志）
        kvStr(sb, "userAgent", limit(s.userAgent, MAX_STRING_LEN), true);
        kvStr(sb, "referer", limit(s.referer, MAX_STRING_LEN), true);
        kvStr(sb, "cookie", limit(s.cookie, MAX_STRING_LEN), true);
        kvStr(sb, "subtitleUrl", limit(s.subtitleUrl, MAX_STRING_LEN), true);
        kvStr(sb, "subtitleName", safe(s.subtitleName), true);
        kvStr(sb, "subtitleMime", safe(s.subtitleMime), true);
        kvStr(sb, "subtitleLang", safe(s.subtitleLang), true);
        kvStr(sb, "subtitleEncoding", safe(s.subtitleEncoding), true);
        kvStr(sb, "proxySessionId", safe(s.proxySessionId), true);
        kvStr(sb, "proxyToken", safe(s.proxyToken), true);
        kvStr(sb, "proxyUrl", limit(s.proxyUrl, MAX_STRING_LEN), true);
        kvStr(sb, "proxyLanIp", safe(s.proxyLanIp), true);
        kvNum(sb, "proxyPort", s.proxyPort, true);
        // 历史线索
        kvStr(sb, "histId", safe(s.histId), true);
        kvStr(sb, "histSource", safe(s.histSource), true);
        kvStr(sb, "histPath", limit(s.histPath, MAX_STRING_LEN), true);
        kvStr(sb, "histTitle", limit(s.histTitle, MAX_STRING_LEN), true);
        kvStr(sb, "histPageUrl", limit(s.histPageUrl, MAX_STRING_LEN), true);
        kvStr(sb, "histDeviceName", safe(s.histDeviceName), true);
        kvStr(sb, "histDeviceIp", safe(s.histDeviceIp), true);
        kvStr(sb, "histUdn", safe(s.histUdn), true);
        kvStr(sb, "histKind", safe(s.histKind), true);
        kvStr(sb, "histPlayMode", CastDeviceSwitchPolicy.normalizePlayMode(s.histPlayMode), true);
        kvNum(sb, "histPlaylistIndex", s.histPlaylistIndex, true);
        kvNum(sb, "histStartAt", Math.max(0L, s.histStartAt), true);
        kvStr(sb, "nextRel", limit(s.nextRel, MAX_STRING_LEN), true);
        kvStr(sb, "nextTitle", limit(s.nextTitle, MAX_STRING_LEN), true);
        kvStr(sb, "nextUrl", limit(s.nextUrl, MAX_STRING_LEN), true);
        kvStr(sb, "nextKind", safe(s.nextKind), true);
        // 队列数组（截断到 MAX_QUEUE）
        sb.append("  \"histQueue\": [");
        List<String> q = cleanedQueue(s.histQueue);
        for (int i = 0; i < q.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('\n').append("    ").append(jstr(limit(q.get(i), MAX_STRING_LEN)));
        }
        if (!q.isEmpty()) sb.append('\n').append("  ");
        sb.append("]\n}");
        return sb.toString();
    }

    /** 解码并校验版本/必填字段；失败返回 null 与错误分类，不抛异常。 */
    public static Decoded decodeDetailed(String raw) {
        Decoded out = new Decoded();
        if (raw == null || raw.trim().isEmpty()) {
            out.status = STATUS_CORRUPT;
            return out;
        }
        Object root;
        try {
            Parser p = new Parser(raw);
            root = p.parseValue();
            p.skipWs();
            if (!p.eof()) { out.status = STATUS_CORRUPT; return out; }
        } catch (Throwable t) {
            out.status = STATUS_CORRUPT;
            return out;
        }
        if (!(root instanceof Map)) {
            out.status = STATUS_CORRUPT;
            return out;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> o = (Map<String, Object>) root;
        Object verObj = o.get("version");
        if (!(verObj instanceof Number)) {
            out.status = STATUS_MISSING_FIELDS;
            return out;
        }
        long ver = ((Number) verObj).longValue();
        if (ver != VERSION) {
            out.status = STATUS_UNKNOWN_VERSION;
            return out;
        }
        Long savedAt = asLong(o.get("savedAtMs"));
        Long interruptedAt = asLong(o.get("interruptedAtMs"));
        if (savedAt == null || interruptedAt == null || savedAt <= 0 || interruptedAt <= 0) {
            out.status = STATUS_MISSING_FIELDS;
            return out;
        }
        CastActiveSessionStore.Snapshot s = new CastActiveSessionStore.Snapshot();
        s.version = VERSION;
        s.savedAtMs = savedAt;
        s.interruptedAtMs = interruptedAt;
        s.interruptReason = str(o.get("interruptReason"), MAX_REASON_LEN);
        s.rememberedState = normalizeRememberedFrom(o);
        s.state = str(o.get("state"), 64);
        s.autoNextEnabled = bool(o.get("autoNextEnabled"), true);
        s.pageHasNext = bool(o.get("pageHasNext"), false);
        s.posMs = Math.max(0L, longVal(o.get("posMs"), 0L));
        s.durMs = Math.max(0L, longVal(o.get("durMs"), 0L));
        s.volume = intVal(o.get("volume"), -1);
        s.volumeKnown = bool(o.get("volumeKnown"), false);
        s.volumeUnsupported = bool(o.get("volumeUnsupported"), false);
        s.muted = bool(o.get("muted"), false);
        s.seenActive = bool(o.get("seenActive"), false);
        s.title = str(o.get("title"), MAX_STRING_LEN);
        s.pageUrl = str(o.get("pageUrl"), MAX_STRING_LEN);
        s.sourceUrl = str(o.get("sourceUrl"), MAX_STRING_LEN);
        s.kind = str(o.get("kind"), 64);
        s.direct = bool(o.get("direct"), false);
        s.directMime = str(o.get("directMime"), 128);
        s.deviceUdn = str(o.get("deviceUdn"), 512);
        s.deviceName = str(o.get("deviceName"), 512);
        s.deviceIp = str(o.get("deviceIp"), 128);
        s.deviceLocation = str(o.get("deviceLocation"), MAX_STRING_LEN);
        s.avControlUrl = str(o.get("avControlUrl"), MAX_STRING_LEN);
        s.avServiceType = str(o.get("avServiceType"), 256);
        s.avEventUrl = str(o.get("avEventUrl"), MAX_STRING_LEN);
        s.rcControlUrl = str(o.get("rcControlUrl"), MAX_STRING_LEN);
        s.rcServiceType = str(o.get("rcServiceType"), 256);
        s.rcEventUrl = str(o.get("rcEventUrl"), MAX_STRING_LEN);
        s.userAgent = str(o.get("userAgent"), MAX_STRING_LEN);
        s.referer = str(o.get("referer"), MAX_STRING_LEN);
        s.cookie = str(o.get("cookie"), MAX_STRING_LEN);
        s.subtitleUrl = str(o.get("subtitleUrl"), MAX_STRING_LEN);
        s.subtitleName = str(o.get("subtitleName"), 512);
        s.subtitleMime = str(o.get("subtitleMime"), 128);
        s.subtitleLang = str(o.get("subtitleLang"), 32);
        s.subtitleEncoding = str(o.get("subtitleEncoding"), 32);
        s.proxySessionId = str(o.get("proxySessionId"), 256);
        s.proxyToken = str(o.get("proxyToken"), 256);
        s.proxyUrl = str(o.get("proxyUrl"), MAX_STRING_LEN);
        s.proxyLanIp = str(o.get("proxyLanIp"), 128);
        s.proxyPort = intVal(o.get("proxyPort"), 0);
        s.histId = str(o.get("histId"), 256);
        s.histSource = str(o.get("histSource"), 64);
        s.histPath = str(o.get("histPath"), MAX_STRING_LEN);
        s.histTitle = str(o.get("histTitle"), MAX_STRING_LEN);
        s.histPageUrl = str(o.get("histPageUrl"), MAX_STRING_LEN);
        s.histDeviceName = str(o.get("histDeviceName"), 512);
        s.histDeviceIp = str(o.get("histDeviceIp"), 128);
        s.histUdn = str(o.get("histUdn"), 512);
        s.histKind = str(o.get("histKind"), 64);
        s.histPlayMode = CastDeviceSwitchPolicy.normalizePlayMode(str(o.get("histPlayMode"), 64));
        s.histPlaylistIndex = intVal(o.get("histPlaylistIndex"), -1);
        s.histStartAt = Math.max(0L, longVal(o.get("histStartAt"), 0L));
        s.nextRel = str(o.get("nextRel"), MAX_STRING_LEN);
        s.nextTitle = str(o.get("nextTitle"), MAX_STRING_LEN);
        s.nextUrl = str(o.get("nextUrl"), MAX_STRING_LEN);
        s.nextKind = str(o.get("nextKind"), 64);
        List<String> q = new ArrayList<>();
        Object qo = o.get("histQueue");
        if (qo instanceof List) {
            for (Object it : (List<?>) qo) {
                if (it instanceof String) {
                    String one = safe((String) it).trim();
                    if (!one.isEmpty()) {
                        q.add(limit(one, MAX_STRING_LEN));
                        if (q.size() >= MAX_QUEUE) break;
                    }
                }
            }
        }
        s.histQueue = q;
        if (!validRequired(s)) {
            out.status = STATUS_MISSING_FIELDS;
            return out;
        }
        if (s.subtitleLang.isEmpty()) s.subtitleLang = "zh-CN";
        if (s.subtitleEncoding.isEmpty()) s.subtitleEncoding = "auto";
        if (s.histPlayMode.isEmpty()) s.histPlayMode = "seq";
        out.snapshot = s;
        out.status = STATUS_OK;
        return out;
    }

    public static CastActiveSessionStore.Snapshot decode(String raw) {
        return decodeDetailed(raw).snapshot;
    }

    /** 必填字段：时间戳在 decode 前已校验；媒体定位与故障原设备信息必须具备。 */
    public static boolean validRequired(CastActiveSessionStore.Snapshot s) {
        if (s == null) return false;
        if (s.savedAtMs <= 0 || s.interruptedAtMs <= 0) return false;
        boolean media = !safe(s.sourceUrl).trim().isEmpty()
                || (s.direct && !safe(s.histPath).trim().isEmpty());
        if (!media) return false;
        if (safe(s.deviceUdn).trim().isEmpty() && safe(s.deviceIp).trim().isEmpty()) return false;
        return true;
    }

    /** 原子写 JSON（同目录临时文件 → rename）；失败抛异常由调用方静默降级。 */
    public static void save(File file, CastActiveSessionStore.Snapshot s) throws Exception {
        if (file == null || s == null) throw new IllegalArgumentException("file/snapshot null");
        String json = encode(s);
        if (json.isEmpty()) throw new IllegalArgumentException("empty json");
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        File tmp = new File(parent, file.getName() + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(tmp);
             Writer w = new OutputStreamWriter(fos, StandardCharsets.UTF_8)) {
            w.write(json);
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

    /** 读取并校验新鲜度；损坏/缺字段/未知版本/过期/SavedAt 过旧自动清理并返回原因，不抛异常。 */
    public static LoadResult loadFresh(File file, long now) {
        LoadResult res = new LoadResult();
        if (file == null || !file.exists()) {
            res.status = STATUS_MISSING;
            return res;
        }
        if (!file.isFile()) {
            res.status = STATUS_IO_ERROR;
            return res;
        }
        String raw;
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            if (bytes.length == 0 || bytes.length > 4 * 1024 * 1024) {
                res.status = STATUS_CORRUPT;
                res.cleaned = clear(file);
                return res;
            }
            raw = new String(bytes, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            res.status = STATUS_IO_ERROR;
            try { res.cleaned = file.delete(); } catch (Throwable ignored) {}
            return res;
        }
        Decoded d = decodeDetailed(raw);
        if (d.snapshot == null) {
            res.status = d.status;
            res.cleaned = clear(file);
            return res;
        }
        CastActiveSessionStore.Snapshot s = d.snapshot;
        long at = s.interruptedAtMs > 0 ? s.interruptedAtMs : s.savedAtMs;
        if (!CastDeviceSwitchPolicy.contextFresh(at, now) || !CastDeviceSwitchPolicy.contextFresh(s.savedAtMs, now)) {
            res.status = STATUS_EXPIRED;
            res.cleaned = clear(file);
            return res;
        }
        res.snapshot = s;
        res.status = STATUS_OK;
        return res;
    }

    /**
     * 读取新 JSON；若新文件不存在/损坏/过期/缺字段，尝试把 3.5.163 旧 properties 快照迁移为 JSON。
     * 旧文件同样过期/损坏则清理，避免旧中断卡幽灵残留。
     */
    public static LoadResult loadFreshWithLegacy(File jsonFile, File legacyFile, long now) {
        LoadResult r = loadFresh(jsonFile, now);
        if (r.ok()) {
            if (legacyFile != null && legacyFile.exists()) clear(legacyFile);
            return r;
        }
        if (legacyFile == null || !legacyFile.exists()) return r;
        CastActiveSessionStore.Snapshot old = CastActiveSessionStore.load(legacyFile);
        if (old == null) {
            if (r.status.equals(STATUS_MISSING)) r.status = STATUS_CORRUPT;
            clear(legacyFile);
            r.cleaned = true;
            return r;
        }
        if (old.interruptedAtMs <= 0) old.interruptedAtMs = old.savedAtMs;
        if (old.savedAtMs <= 0 && old.interruptedAtMs > 0) old.savedAtMs = old.interruptedAtMs;
        Decoded d = new Decoded();
        if (!validRequired(old)) {
            clear(legacyFile);
            r.status = STATUS_MISSING_FIELDS;
            r.cleaned = true;
            return r;
        }
        if (!CastDeviceSwitchPolicy.contextFresh(old.interruptedAtMs, now)
                || !CastDeviceSwitchPolicy.contextFresh(old.savedAtMs, now)) {
            clear(legacyFile);
            r.status = STATUS_EXPIRED;
            r.cleaned = true;
            return r;
        }
        try {
            save(jsonFile, old);
            clear(legacyFile);
            r.snapshot = old;
            r.status = STATUS_MIGRATED;
            r.cleaned = true;
            return r;
        } catch (Throwable t) {
            clear(jsonFile);
            r.status = STATUS_IO_ERROR;
            return r;
        }
    }

    public static boolean clear(File file) {
        if (file == null) return false;
        boolean any = false;
        try { if (file.exists() && file.isFile() && file.delete()) any = true; } catch (Throwable ignored) {}
        try {
            File tmp = new File(file.getParentFile(), file.getName() + ".tmp");
            if (tmp.exists() && tmp.isFile() && tmp.delete()) any = true;
        } catch (Throwable ignored) {}
        return any;
    }

    /** 过期清理：返回 true 表示已清理过期/损坏/缺失版本文件。 */
    public static boolean cleanupIfExpired(File file, long now) {
        return loadFresh(file, now).cleaned;
    }

    private static List<String> cleanedQueue(List<String> q) {
        List<String> out = new ArrayList<>();
        if (q == null) return out;
        for (String one : q) {
            String s = safe(one).trim();
            if (!s.isEmpty()) {
                out.add(limit(s, MAX_STRING_LEN));
                if (out.size() >= MAX_QUEUE) break;
            }
        }
        return out;
    }

    private static String normalizeRemembered(CastActiveSessionStore.Snapshot s) {
        String rs = safe(s.rememberedState).trim();
        if (rs.isEmpty()) rs = safe(s.state).trim();
        return CastDeviceSwitchPolicy.targetPaused(rs) ? "PAUSED_PLAYBACK" : "PLAYING";
    }

    private static String normalizeRememberedFrom(Map<String, Object> o) {
        String rs = str(o.get("rememberedState"), 64).trim();
        if (rs.isEmpty()) rs = str(o.get("state"), 64).trim();
        return CastDeviceSwitchPolicy.targetPaused(rs) ? "PAUSED_PLAYBACK" : "PLAYING";
    }

    private static void kvNum(StringBuilder sb, String k, long v, boolean comma) {
        sb.append("  ").append(jstr(k)).append(": ").append(v);
        sb.append(comma ? ",\n" : "\n");
    }

    private static void kvStr(StringBuilder sb, String k, String v, boolean comma) {
        sb.append("  ").append(jstr(k)).append(": ").append(jstr(v == null ? "" : v));
        sb.append(comma ? ",\n" : "\n");
    }

    private static void kvBool(StringBuilder sb, String k, boolean v, boolean comma) {
        sb.append("  ").append(jstr(k)).append(": ").append(v);
        sb.append(comma ? ",\n" : "\n");
    }

    private static String jstr(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format(java.util.Locale.US, "\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
        return sb.toString();
    }

    private static String str(Object v, int max) {
        if (v instanceof String) return limit((String) v, max);
        return "";
    }

    private static boolean bool(Object v, boolean def) {
        if (v instanceof Boolean) return (Boolean) v;
        return def;
    }

    private static Long asLong(Object v) {
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) return null;
            return ((Number) v).longValue();
        }
        return null;
    }

    private static long longVal(Object v, long def) {
        Long x = asLong(v);
        return x == null ? def : x;
    }

    private static int intVal(Object v, int def) {
        Long x = asLong(v);
        if (x == null) return def;
        if (x > Integer.MAX_VALUE) return Integer.MAX_VALUE;
        if (x < Integer.MIN_VALUE) return Integer.MIN_VALUE;
        return x.intValue();
    }

    private static String safe(String v) { return v == null ? "" : v; }

    private static String limit(String v, int max) {
        String s = safe(v);
        if (s.length() <= max) return s;
        return s.substring(0, max);
    }

    /** 极简 JSON 解析器：仅支持对象/数组/字符串/数字/布尔/null，用于 App 私有文件安全解码。 */
    private static final class Parser {
        private final String s;
        private int i;

        Parser(String s) { this.s = s; }

        boolean eof() { return i >= s.length(); }

        void skipWs() {
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t') i++;
                else break;
            }
        }

        Object parseValue() {
            skipWs();
            if (i >= s.length()) throw new IllegalArgumentException("eof");
            char c = s.charAt(i);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't') { expect("true"); return Boolean.TRUE; }
            if (c == 'f') { expect("false"); return Boolean.FALSE; }
            if (c == 'n') { expect("null"); return null; }
            if (c == '-' || (c >= '0' && c <= '9')) return parseNumber();
            throw new IllegalArgumentException("bad char");
        }

        private void expect(String w) {
            if (!s.startsWith(w, i)) throw new IllegalArgumentException("expected " + w);
            i += w.length();
        }

        private Map<String, Object> parseObject() {
            Map<String, Object> m = new LinkedHashMap<>();
            i++; // {
            skipWs();
            if (i < s.length() && s.charAt(i) == '}') { i++; return m; }
            while (true) {
                skipWs();
                if (i >= s.length() || s.charAt(i) != '"') throw new IllegalArgumentException("object key");
                String k = parseString();
                skipWs();
                if (i >= s.length() || s.charAt(i) != ':') throw new IllegalArgumentException("colon");
                i++;
                Object v = parseValue();
                m.put(k, v);
                skipWs();
                if (i >= s.length()) throw new IllegalArgumentException("object end");
                char c = s.charAt(i++);
                if (c == '}') break;
                if (c != ',') throw new IllegalArgumentException("object comma");
            }
            return m;
        }

        private List<Object> parseArray() {
            List<Object> a = new ArrayList<>();
            i++; // [
            skipWs();
            if (i < s.length() && s.charAt(i) == ']') { i++; return a; }
            while (true) {
                a.add(parseValue());
                skipWs();
                if (i >= s.length()) throw new IllegalArgumentException("array end");
                char c = s.charAt(i++);
                if (c == ']') break;
                if (c != ',') throw new IllegalArgumentException("array comma");
            }
            return a;
        }

        private String parseString() {
            StringBuilder b = new StringBuilder();
            i++; // "
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') return b.toString();
                if (c == '\\') {
                    if (i >= s.length()) throw new IllegalArgumentException("escape eof");
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"': b.append('"'); break;
                        case '\\': b.append('\\'); break;
                        case '/': b.append('/'); break;
                        case 'b': b.append('\b'); break;
                        case 'f': b.append('\f'); break;
                        case 'n': b.append('\n'); break;
                        case 'r': b.append('\r'); break;
                        case 't': b.append('\t'); break;
                        case 'u':
                            if (i + 4 > s.length()) throw new IllegalArgumentException("unicode");
                            int cp = Integer.parseInt(s.substring(i, i + 4), 16);
                            b.append((char) cp);
                            i += 4;
                            break;
                        default: throw new IllegalArgumentException("escape");
                    }
                } else if (c < 0x20) {
                    throw new IllegalArgumentException("control");
                } else {
                    b.append(c);
                }
            }
            throw new IllegalArgumentException("string eof");
        }

        private Number parseNumber() {
            int start = i;
            if (s.charAt(i) == '-') i++;
            while (i < s.length()) {
                char c = s.charAt(i);
                if ((c >= '0' && c <= '9') || c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') {
                    if ((c == '+' || c == '-') && i == start) break;
                    i++;
                } else break;
            }
            String num = s.substring(start, i);
            if (num.indexOf('.') >= 0 || num.indexOf('e') >= 0 || num.indexOf('E') >= 0) {
                return Double.parseDouble(num);
            }
            try { return Long.parseLong(num); } catch (NumberFormatException e) { return Double.parseDouble(num); }
        }
    }
}
