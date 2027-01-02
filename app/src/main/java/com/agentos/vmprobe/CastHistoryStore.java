package com.agentos.vmprobe;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 3.5.129：投屏历史持久化（SharedPreferences/JSON，最多 30 条，最近优先去重）。
 *
 * <p>所有磁盘读写都放在单独的后台线程执行，主线程只做内存对象组装与异步投递；
 * LanPortal 的 HTTP 线程可通过同步方法读取/删除/清空。
 */
public final class CastHistoryStore {

    private static final String TAG = "CastHistoryStore";
    static final String PREF = "cast_history";
    private static final String KEY_ITEMS = "items";
    public static final int MAX_ITEMS = 30;

    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "cast-history-io");
        t.setDaemon(true);
        return t;
    });
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final AtomicInteger SEQ = new AtomicInteger(0);

    private CastHistoryStore() {
    }

    public static final class Entry {
        public String id = "";
        public String source = "";
        public String title = "";
        public String path = "";
        public String pageUrl = "";
        public String deviceName = "";
        public String deviceIp = "";
        public String udn = "";
        public long startAt;
        public long endAt;
        public long durationMs;
        public String result = "";
        public String reason = "";
        public long positionMs;
        public long mediaDurationMs;
        /** 3.5.147：媒体类型 audio/video/image；历史卡片据此显示「上次听到/接着听」与队列信息。 */
        public String kind = "";
        /** 音频队列播放模式 seq/list/one/shuffle。 */
        public String playMode = "seq";
        /** 音频队列快照（相对路径，按播放顺序最多 100 项）。 */
        public ArrayList<String> queue = new ArrayList<>();
        /** 当前项在队列中的下标（未知 -1）。 */
        public int playlistIndex = -1;
        /** 3.5.165：影视站历史续播所需的原始媒体地址/类型/UA（仅私有存储，接口返回时剔除）。 */
        public String mediaUrl = "";
        public String mediaKind = "";
        public String mediaUa = "";
        /** 3.5.165：历史中的 AutoNext 开关与页面下一集线索。 */
        public boolean autoNextEnabled = true;
        public boolean pageHasNext;

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", safe(id));
                o.put("source", safe(source));
                o.put("title", safe(title));
                o.put("path", safe(path));
                o.put("pageUrl", safe(pageUrl));
                o.put("deviceName", safe(deviceName));
                o.put("deviceIp", safe(deviceIp));
                o.put("udn", safe(udn));
                o.put("startAt", Math.max(0, startAt));
                o.put("endAt", Math.max(0, endAt));
                o.put("durationMs", Math.max(0, durationMs));
                o.put("result", normalizeResult(result));
                o.put("reason", safe(reason));
                o.put("positionMs", Math.max(0, positionMs));
                o.put("mediaDurationMs", Math.max(0, mediaDurationMs));
                String k = normalizeKind(kind, path);
                o.put("kind", k);
                o.put("isAudio", "audio".equals(k));
                o.put("playMode", normalizePlayMode(playMode));
                o.put("playlistIndex", playlistIndex);
                JSONArray q = new JSONArray();
                if (queue != null) {
                    for (String qr : queue) {
                        String one = safe(qr).trim();
                        if (!one.isEmpty() && q.length() < 100) q.put(one);
                    }
                }
                o.put("queue", q);
                o.put("mediaUrl", safe(mediaUrl));
                o.put("mediaKind", safe(mediaKind));
                o.put("mediaUa", safe(mediaUa));
                o.put("autoNextEnabled", autoNextEnabled);
                o.put("pageHasNext", pageHasNext);
            } catch (Throwable ignored) {
            }
            return o;
        }

        static Entry fromJson(JSONObject o) {
            Entry e = new Entry();
            if (o == null) return e;
            e.id = o.optString("id", "");
            e.source = o.optString("source", "other");
            e.title = o.optString("title", "");
            e.path = o.optString("path", "");
            e.pageUrl = sanitizePageUrl(o.optString("pageUrl", ""));
            e.deviceName = o.optString("deviceName", "");
            e.deviceIp = o.optString("deviceIp", "");
            e.udn = o.optString("udn", "");
            e.startAt = o.optLong("startAt", 0);
            e.endAt = o.optLong("endAt", 0);
            e.durationMs = o.optLong("durationMs", 0);
            e.result = normalizeResult(o.optString("result", "stopped"));
            e.reason = o.optString("reason", "");
            e.positionMs = o.optLong("positionMs", 0);
            e.mediaDurationMs = o.optLong("mediaDurationMs", 0);
            e.kind = normalizeKind(o.optString("kind", ""), e.path);
            e.playMode = normalizePlayMode(o.optString("playMode", "seq"));
            e.playlistIndex = o.optInt("playlistIndex", -1);
            e.queue = new ArrayList<>();
            JSONArray qa = o.optJSONArray("queue");
            if (qa != null) {
                for (int i = 0; i < qa.length() && e.queue.size() < 100; i++) {
                    String qr = safe(qa.optString(i, "")).trim();
                    if (!qr.isEmpty()) e.queue.add(qr);
                }
            }
            e.mediaUrl = o.optString("mediaUrl", "");
            String mk = o.optString("mediaKind", "");
            e.mediaKind = ("hls".equals(mk) || "mp4".equals(mk) || "dash".equals(mk)
                    || "flv".equals(mk) || "mkv".equals(mk)) ? mk : "";
            e.mediaUa = o.optString("mediaUa", "");
            e.autoNextEnabled = o.optBoolean("autoNextEnabled", true);
            e.pageHasNext = o.optBoolean("pageHasNext", false);
            return e;
        }

        Entry copy() {
            Entry e = new Entry();
            e.id = id;
            e.source = source;
            e.title = title;
            e.path = path;
            e.pageUrl = pageUrl;
            e.deviceName = deviceName;
            e.deviceIp = deviceIp;
            e.udn = udn;
            e.startAt = startAt;
            e.endAt = endAt;
            e.durationMs = durationMs;
            e.result = result;
            e.reason = reason;
            e.positionMs = positionMs;
            e.mediaDurationMs = mediaDurationMs;
            e.kind = kind;
            e.playMode = playMode;
            e.playlistIndex = playlistIndex;
            e.queue = queue == null ? new ArrayList<>() : new ArrayList<>(queue);
            e.mediaUrl = mediaUrl;
            e.mediaKind = mediaKind;
            e.mediaUa = mediaUa;
            e.autoNextEnabled = autoNextEnabled;
            e.pageHasNext = pageHasNext;
            return e;
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    public static String newId(String prefix) {
        String p = safe(prefix).trim();
        if (p.isEmpty()) p = "cast";
        return p + "-" + Long.toString(System.currentTimeMillis(), 36) + "-"
                + Integer.toString(SEQ.incrementAndGet() & 0xffff, 36);
    }

    public static String sourceFromPage(String pageUrl) {
        String u = safe(pageUrl).trim();
        if (LanCastBridge.PAGE_URL.equals(u)) return "lanportal";
        String low = u.toLowerCase(Locale.ROOT);
        if (low.startsWith("http://") || low.startsWith("https://")) return "maccms";
        return "other";
    }

    public static String sourceLabel(String source) {
        if ("lanportal".equals(source)) return "共享文件";
        if ("maccms".equals(source)) return "影视站";
        return "其他";
    }

    /** 3.5.147：媒体类型归一化；旧记录无 kind 时按共享路径扩展名推断（默认 video）。 */
    public static String normalizeKind(String kind, String path) {
        String k = safe(kind).trim().toLowerCase(Locale.ROOT);
        if ("audio".equals(k) || "video".equals(k) || "image".equals(k)) return k;
        String p = safe(path).trim().toLowerCase(Locale.ROOT);
        int dot = p.lastIndexOf('.');
        String ext = dot >= 0 ? p.substring(dot + 1) : "";
        if (ext.equals("mp3") || ext.equals("m4a") || ext.equals("flac") || ext.equals("wav")
                || ext.equals("aac") || ext.equals("ogg") || ext.equals("opus") || ext.equals("wma")) {
            return "audio";
        }
        if (ext.equals("jpg") || ext.equals("jpeg") || ext.equals("png") || ext.equals("webp")
                || ext.equals("gif") || ext.equals("bmp")) {
            return "image";
        }
        return "video";
    }

    /** 3.5.147：音频队列播放模式归一化。 */
    public static String normalizePlayMode(String mode) {
        String m = safe(mode).trim().toLowerCase(Locale.ROOT);
        if ("seq".equals(m) || "list".equals(m) || "one".equals(m) || "shuffle".equals(m)) return m;
        return "seq";
    }

    /** 结束类别归一化：completed / stopped / failed / interrupted / low_battery / playing（投屏中进度快照）。 */
    public static String resultFromKind(String kind) {
        return normalizeResult(kind);
    }

    public static String normalizeResult(String value) {
        String k = safe(value).trim().toLowerCase(Locale.ROOT);
        if ("playing".equals(k) || "in_progress".equals(k) || "active".equals(k)) return "playing";
        if ("completed".equals(k) || "complete".equals(k) || "page_gone".equals(k)) return "completed";
        if ("stopped".equals(k) || "manual".equals(k) || "notification".equals(k)
                || "navigation".equals(k) || "auto_next_end".equals(k)
                || "sleep_timer".equals(k) || "sleep".equals(k) || "sleep_stop".equals(k)
                || "sleep_end_item".equals(k) || "sleep_item_end".equals(k) || "end_of_item".equals(k)) return "stopped";
        if ("failed".equals(k) || "start_failed".equals(k) || "fail".equals(k)) return "failed";
        if ("interrupted".equals(k) || "interrupt".equals(k)) return "interrupted";
        if ("low_battery".equals(k) || "lowbattery".equals(k)) return "low_battery";
        return "stopped";
    }

    public static String resultLabel(String result) {
        String r = normalizeResult(result);
        if ("playing".equals(r)) return "投屏中";
        if ("completed".equals(r)) return "已完成";
        if ("failed".equals(r)) return "失败";
        if ("interrupted".equals(r)) return "已中断";
        if ("low_battery".equals(r)) return "低电量停止";
        return "已停止";
    }

    /**
     * 去掉页面地址里的临时 token / 敏感参数；非 http(s) 页面（如 lanportal://）不保存。
     */
    public static String sanitizePageUrl(String pageUrl) {
        String raw = safe(pageUrl).trim();
        if (raw.isEmpty()) return "";
        try {
            Uri uri = Uri.parse(raw);
            String scheme = safe(uri.getScheme()).toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) return "";
            String host = safe(uri.getHost());
            if (host.isEmpty()) return "";
            StringBuilder sb = new StringBuilder();
            sb.append(scheme).append("://").append(host);
            int port = uri.getPort();
            boolean defaultPort = ("http".equals(scheme) && port == 80)
                    || ("https".equals(scheme) && port == 443);
            if (port > 0 && !defaultPort) sb.append(':').append(port);
            String path = safe(uri.getEncodedPath());
            if (!path.isEmpty()) sb.append(path);
            String query = uri.getEncodedQuery();
            if (query != null && !query.isEmpty()) {
                boolean first = true;
                for (String pair : query.split("&")) {
                    if (pair == null || pair.isEmpty()) continue;
                    int eq = pair.indexOf('=');
                    String k = eq >= 0 ? pair.substring(0, eq) : pair;
                    String v = eq >= 0 ? pair.substring(eq + 1) : "";
                    if (k.isEmpty()) continue;
                    String kd = Uri.decode(k).toLowerCase(Locale.ROOT);
                    String vd = Uri.decode(v).toLowerCase(Locale.ROOT);
                    if (isSensitiveParam(kd) || looksLikeToken(vd)) continue;
                    sb.append(first ? '?' : '&').append(k);
                    if (eq >= 0) sb.append('=').append(v);
                    first = false;
                }
            }
            return sb.toString();
        } catch (Throwable e) {
            return "";
        }
    }

    private static boolean isSensitiveParam(String key) {
        if (key == null || key.isEmpty()) return true;
        String k = key.toLowerCase(Locale.ROOT);
        if ("t".equals(k) || "ts".equals(k) || "_t".equals(k) || "_ts".equals(k)
                || "time".equals(k) || "timestamp".equals(k) || "rand".equals(k)
                || "random".equals(k) || "r".equals(k) || "cache".equals(k)) return true;
        return k.contains("token") || k.contains("secret") || k.contains("pass")
                || k.contains("pwd") || k.contains("auth") || k.contains("sign")
                || k.contains("sig") || k.contains("key") || k.contains("expire")
                || k.contains("session") || k.contains("sid") || k.contains("nonce")
                || k.contains("ticket") || k.contains("credential") || k.contains("access")
                || k.contains("code") || k.contains("hash") || k.contains("checksum");
    }

    private static boolean looksLikeToken(String value) {
        if (value == null) return false;
        String v = value.trim();
        if (v.length() < 16) return false;
        if (v.matches("[a-f0-9]{16,}")) return true;
        if (v.matches("[A-Za-z0-9_\\-%+]{16,}") && v.length() >= 24) return true;
        return false;
    }

    public static Entry makeEntry(String id, String source, String title, String path, String pageUrl,
                                  String deviceName, String deviceIp, String udn,
                                  long startAt, long endAt, String result, String reason,
                                  long positionMs, long mediaDurationMs) {
        Entry e = new Entry();
        e.id = safe(id).isEmpty() ? newId("cast") : id;
        String src = safe(source).trim();
        if (src.isEmpty()) src = sourceFromPage(pageUrl);
        e.source = src;
        e.title = safe(title);
        e.path = safe(path);
        e.pageUrl = "lanportal".equals(src) ? "" : sanitizePageUrl(pageUrl);
        e.deviceName = safe(deviceName);
        e.deviceIp = safe(deviceIp);
        e.udn = safe(udn);
        e.startAt = Math.max(0, startAt);
        e.endAt = Math.max(0, endAt);
        e.durationMs = Math.max(0, endAt - startAt);
        e.result = normalizeResult(result);
        e.reason = safe(reason);
        e.positionMs = Math.max(0, positionMs);
        e.mediaDurationMs = Math.max(0, mediaDurationMs);
        return e;
    }

    private static Context app(Context c) {
        if (c == null) return null;
        Context a = c.getApplicationContext();
        return a == null ? c : a;
    }

    private static List<Entry> load(SharedPreferences sp) {
        List<Entry> out = new ArrayList<>();
        try {
            String raw = sp.getString(KEY_ITEMS, "");
            if (raw == null || raw.isEmpty()) return out;
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length() && out.size() < MAX_ITEMS; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Entry e = Entry.fromJson(o);
                if (e.id.isEmpty() || e.title.isEmpty() && e.path.isEmpty()) continue;
                out.add(e);
            }
        } catch (Throwable e) {
            Log.w(TAG, "load history failed: " + e.getClass().getSimpleName());
        }
        return out;
    }

    private static void save(SharedPreferences sp, List<Entry> list) {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < list.size() && i < MAX_ITEMS; i++) {
            arr.put(list.get(i).toJson());
        }
        sp.edit().putString(KEY_ITEMS, arr.toString()).commit();
    }

    private static boolean sameSession(Entry a, Entry b) {
        if (a == null || b == null) return false;
        if (!safe(a.id).isEmpty() && a.id.equals(b.id)) return true;
        if (a.startAt > 0 && a.startAt == b.startAt
                && safe(a.source).equals(safe(b.source))
                && safe(a.path).equals(safe(b.path))
                && safe(a.udn).equals(safe(b.udn))) return true;
        return false;
    }

    private static Entry addSync(Context app, Entry input) {
        SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        List<Entry> old = load(sp);
        Entry e = input.copy();
        if (e.id.isEmpty()) e.id = newId(e.source);
        if (e.result.isEmpty()) e.result = "stopped";
        e.result = normalizeResult(e.result);
        e.pageUrl = "lanportal".equals(e.source) ? "" : sanitizePageUrl(e.pageUrl);
        List<Entry> out = new ArrayList<>();
        out.add(e);
        for (Entry x : old) {
            if (out.size() >= MAX_ITEMS) break;
            if (sameSession(x, e)) continue;
            out.add(x);
        }
        save(sp, out);
        return e;
    }

    private static <T> T runSync(Context ctx, Callable<T> task, T fallback) {
        Context app = app(ctx);
        if (app == null) return fallback;
        Future<T> f = null;
        try {
            f = IO.submit(() -> task.call());
            return f.get(5, TimeUnit.SECONDS);
        } catch (Throwable e) {
            if (f != null) f.cancel(true);
            return fallback;
        }
    }

    /** 异步写入，永不阻塞主线程。 */
    public static void recordAsync(Context ctx, Entry entry) {
        final Context app = app(ctx);
        if (app == null || entry == null) return;
        final Entry copy = entry.copy();
        try {
            IO.execute(() -> {
                try {
                    addSync(app, copy);
                } catch (Throwable e) {
                    Log.w(TAG, "record failed: " + e.getClass().getSimpleName());
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private static List<Entry> loadBounded(SharedPreferences sp, int lim) {
        List<Entry> all = load(sp);
        List<Entry> out = new ArrayList<>();
        for (int i = 0; i < all.size() && out.size() < lim; i++) out.add(all.get(i));
        return out;
    }

    /** 仅可在后台/HTTP 线程调用；主线程 UI 请用 listAsync。 */
    public static List<Entry> listSync(Context ctx, int limit) {
        int lim = limit <= 0 ? MAX_ITEMS : Math.min(MAX_ITEMS, limit);
        List<Entry> r = runSync(ctx, () -> {
            Context app = app(ctx);
            if (app == null) return new ArrayList<Entry>();
            SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            return loadBounded(sp, lim);
        }, new ArrayList<Entry>());
        return r == null ? new ArrayList<Entry>() : r;
    }

    public static void listAsync(Context ctx, int limit, java.util.function.Consumer<List<Entry>> cb) {
        if (cb == null) return;
        final Context app = app(ctx);
        if (app == null) {
            MAIN.post(() -> cb.accept(new ArrayList<Entry>()));
            return;
        }
        final int lim = limit <= 0 ? MAX_ITEMS : Math.min(MAX_ITEMS, limit);
        try {
            IO.execute(() -> {
                List<Entry> list;
                try {
                    SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
                    list = loadBounded(sp, lim);
                } catch (Throwable e) {
                    list = new ArrayList<>();
                }
                final List<Entry> out = list;
                MAIN.post(() -> cb.accept(out));
            });
        } catch (Throwable e) {
            MAIN.post(() -> cb.accept(new ArrayList<Entry>()));
        }
    }

    private static boolean deleteInternal(Context app, String target) {
        if (app == null || target == null || target.trim().isEmpty()) return false;
        SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        List<Entry> old = load(sp);
        List<Entry> out = new ArrayList<>();
        boolean removed = false;
        for (Entry x : old) {
            if (target.trim().equals(x.id)) {
                removed = true;
                continue;
            }
            out.add(x);
        }
        if (removed) save(sp, out);
        return removed;
    }

    private static boolean clearInternal(Context app) {
        if (app == null) return false;
        SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        sp.edit().remove(KEY_ITEMS).commit();
        return true;
    }

    public static boolean delete(Context ctx, String id) {
        Boolean r = runSync(ctx, () -> deleteInternal(app(ctx), id), Boolean.FALSE);
        return Boolean.TRUE.equals(r);
    }

    public static boolean clear(Context ctx) {
        Boolean r = runSync(ctx, () -> clearInternal(app(ctx)), Boolean.FALSE);
        return Boolean.TRUE.equals(r);
    }

    /** 主线程 UI 清空历史：后台 commit 后回主线程回调，不阻塞主线程。 */
    public static void clearAsync(Context ctx, java.util.function.Consumer<Boolean> cb) {
        final Context app = app(ctx);
        if (app == null) {
            if (cb != null) MAIN.post(() -> cb.accept(false));
            return;
        }
        try {
            IO.execute(() -> {
                boolean ok;
                try { ok = clearInternal(app); } catch (Throwable e) { ok = false; }
                final boolean r = ok;
                if (cb != null) MAIN.post(() -> cb.accept(r));
            });
        } catch (Throwable e) {
            if (cb != null) MAIN.post(() -> cb.accept(false));
        }
    }

    /** 3.5.165：按 id 读取单条历史（同步，供 HTTP/后台线程使用）。 */
    public static Entry getSync(Context ctx, String id) {
        final String target = safe(id).trim();
        if (target.isEmpty()) return null;
        Entry r = runSync(ctx, () -> {
            Context app = app(ctx);
            if (app == null) return null;
            SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            for (Entry e : load(sp)) {
                if (e != null && target.equals(e.id)) return e.copy();
            }
            return null;
        }, null);
        return r;
    }

    /** 3.5.165：历史记录 → 纯 JVM 续播策略输入。 */
    public static CastHistorySwitchPolicy.HistoryItem switchItem(Entry e, boolean exists) {
        CastHistorySwitchPolicy.HistoryItem h = new CastHistorySwitchPolicy.HistoryItem();
        if (e == null) return h;
        h.id = safe(e.id);
        h.source = safe(e.source);
        h.title = safe(e.title);
        h.path = safe(e.path);
        h.pageUrl = safe(e.pageUrl);
        h.mediaUrl = safe(e.mediaUrl);
        h.mediaKind = safe(e.mediaKind);
        h.mediaUa = safe(e.mediaUa);
        h.deviceName = safe(e.deviceName);
        h.deviceIp = safe(e.deviceIp);
        h.udn = safe(e.udn);
        h.kind = normalizeKind(e.kind, e.path);
        h.positionMs = Math.max(0L, e.positionMs);
        h.mediaDurationMs = Math.max(0L, e.mediaDurationMs);
        h.playMode = normalizePlayMode(e.playMode);
        h.playlistIndex = e.playlistIndex;
        h.queue = e.queue == null ? new ArrayList<>() : new ArrayList<>(e.queue);
        h.exists = exists;
        h.autoNextEnabled = e.autoNextEnabled;
        h.pageHasNext = e.pageHasNext;
        h.result = safe(e.result);
        h.reason = safe(e.reason);
        h.endAt = e.endAt;
        return h;
    }

    private static Entry updateAfterSwitchInternal(Context app, String id, String deviceName,
                                                   String deviceIp, String udn, long resumeMs, long now) {
        if (app == null) return null;
        String target = safe(id).trim();
        if (target.isEmpty()) return null;
        SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        List<Entry> old = load(sp);
        List<Entry> out = new ArrayList<>();
        Entry changed = null;
        for (Entry x : old) {
            if (x == null) continue;
            if (changed == null && target.equals(x.id)) {
                Entry e = x.copy();
                e.deviceName = safe(deviceName);
                e.deviceIp = safe(deviceIp);
                e.udn = safe(udn);
                e.positionMs = Math.max(0L, resumeMs);
                e.result = "playing";
                e.reason = "";
                e.endAt = Math.max(0L, now);
                e.pageUrl = "lanportal".equals(e.source) ? "" : sanitizePageUrl(e.pageUrl);
                changed = e;
                out.add(e);
            } else {
                out.add(x);
            }
        }
        if (changed == null) return null;
        save(sp, out);
        return changed.copy();
    }

    /** 3.5.165：历史换设备续播成功后同步更新目标设备/UDN 与进度（保留队列/AutoNext/存在证据）。 */
    public static Entry updateAfterSwitch(Context ctx, String id, String deviceName, String deviceIp,
                                          String udn, long resumeMs, long nowMs) {
        final long now = nowMs > 0L ? nowMs : System.currentTimeMillis();
        Entry r = runSync(ctx, () -> updateAfterSwitchInternal(app(ctx), id, deviceName, deviceIp,
                udn, resumeMs, now), null);
        return r;
    }

    /** 3.5.165：后台线程异步更新历史目标；失败保留原历史。 */
    public static void updateAfterSwitchAsync(Context ctx, String id, String deviceName, String deviceIp,
                                              String udn, long resumeMs, long nowMs) {
        final Context app = app(ctx);
        if (app == null) return;
        final long now = nowMs > 0L ? nowMs : System.currentTimeMillis();
        try {
            IO.execute(() -> {
                try {
                    updateAfterSwitchInternal(app, id, deviceName, deviceIp, udn, resumeMs, now);
                } catch (Throwable e) {
                    Log.w(TAG, "switch history update failed: " + e.getClass().getSimpleName());
                }
            });
        } catch (Throwable ignored) {
        }
    }

    public static boolean existsInShare(File shareDir, String rel) {        if (shareDir == null) return false;
        String r = safe(rel).replace('\\', '/').trim();
        if (r.isEmpty() || r.startsWith("/") || r.contains("../") || r.equals("..") || r.endsWith("/..")) {
            return false;
        }
        try {
            File f = new File(shareDir, r);
            String rc = shareDir.getCanonicalPath();
            String fc = f.getCanonicalPath();
            return fc.startsWith(rc + File.separator) && f.isFile();
        } catch (Throwable e) {
            return false;
        }
    }

    /** 供 LanPortal Host 使用：返回带 exists/replayable 的 JSON。 */
    public static String json(Context ctx, int limit, File shareDir) {
        int lim = limit <= 0 ? MAX_ITEMS : Math.min(MAX_ITEMS, limit);
        return runSync(ctx, () -> {
            Context app = app(ctx);
            if (app == null) return "{\"ok\":true,\"items\":[],\"total\":0}";
            SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            List<Entry> all = load(sp);
            JSONObject root = new JSONObject();
            JSONArray arr = new JSONArray();
            int n = 0;
            for (Entry e : all) {
                if (n >= lim) break;
                JSONObject o = e.toJson();
                boolean exists = false;
                boolean replayable = false;
                if ("lanportal".equals(e.source) && !safe(e.path).isEmpty()) {
                    exists = existsInShare(shareDir, e.path);
                    replayable = exists;
                }
                o.put("sourceLabel", sourceLabel(e.source));
                o.put("resultLabel", resultLabel(e.result));
                o.put("exists", exists);
                o.put("replayable", replayable);
                // 3.5.165：敏感媒体地址/UA 不通过接口返回；只暴露是否可换设备续播与必要摘要。
                o.remove("mediaUrl");
                o.remove("mediaUa");
                boolean switchable = false;
                if ("lanportal".equals(e.source)) {
                    switchable = exists && !"image".equals(normalizeKind(e.kind, e.path));
                } else if ("maccms".equals(e.source)) {
                    switchable = CastHistorySwitchPolicy.isHttpUrl(e.mediaUrl)
                            && !"image".equals(normalizeKind(e.kind, e.path));
                }
                o.put("switchable", switchable);
                // 3.5.147：按真实媒体类型判定续播（音频/视频可用，图片永不可续播；音频保留续播进度，不被强制归零）。
                String kind = normalizeKind(e.kind, e.path);
                boolean resumeable = CastResumePolicy.isResumeable(kind, e.positionMs, e.mediaDurationMs);
                o.put("kind", kind);
                o.put("isAudio", "audio".equals(kind));
                o.put("resumeable", resumeable);
                o.put("resumeMs", resumeable ? Math.max(0, e.positionMs) : 0);
                o.put("resumeLabel", AudioResumePolicy.resumeActionLabel(kind));
                if (resumeable) o.put("resumeText", AudioResumePolicy.historyResumeLine(kind, Math.max(0, e.positionMs)));
                arr.put(o);
                n++;
            }
            root.put("ok", true);
            root.put("total", all.size());
            root.put("items", arr);
            return root.toString();
        }, "{\"ok\":true,\"items\":[],\"total\":0}");
    }
}
