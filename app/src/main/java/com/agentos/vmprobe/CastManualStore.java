package com.agentos.vmprobe;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * 3.5.125：手动添加/按 IP 直连的投屏设备存储。
 * 3.5.126：设备别名、上次使用记录、手动设备编辑（更新地址）、连通性元数据支持。
 *
 * <p>手动设备持久化到 SharedPreferences({@code cast_manual_devices/items})；
 * 别名/上次使用/最近设备快照持久化到 {@code cast_device_meta}，自动发现设备与手动设备共用。</p>
 */
final class CastManualStore {

    private static final String TAG = "CastManualStore";
    private static final String PREF = "cast_manual_devices";
    private static final String KEY = "items";
    private static final String META_PREF = "cast_device_meta";
    private static final String META_ALIASES = "aliases";
    private static final String META_LAST_USED = "last_used";
    /** 3.5.173：收藏设备 key 列表（JSON 数组字符串，与别名/上次使用同 meta，旧数据缺失安全回退）。 */
    private static final String META_FAVORITES = "favorites";
    private static final String META_LAST_KEY = "last_key";
    private static final String META_LAST_AT = "last_at";
    private static final String META_LAST_DEVICE = "last_device";
    private static final int MAX_DEVICES = 24;
    private static final int MAX_LAST_USED = 32;
    private static final int MAX_ALIAS_LEN = 32;
    private static final int PROBE_CONNECT_MS = 650;
    private static final int PROBE_READ_MS = 1200;
    private static final int[] DEFAULT_PORTS = {1400, 49152, 49153, 80, 8080, 49154, 49155, 8060, 9197};
    private static final Object LOCK = new Object();

    private CastManualStore() {
    }

    static final class AddResult {
        boolean ok;
        int httpStatus = 200;
        boolean duplicate;
        boolean updated;
        String error = "";
        DlnaSender.Device device;
    }

    static final class RenameResult {
        boolean ok;
        int httpStatus = 200;
        boolean cleared;
        boolean unchanged;
        String error = "";
        String message = "";
        String key = "";
        String alias = "";
    }

    /** 3.5.173：收藏切换/设置结果。 */
    static final class FavoriteResult {
        boolean ok;
        int httpStatus = 200;
        boolean favorite;
        boolean changed;
        String error = "";
        String message = "";
        String key = "";
    }

    private static final class ProbeOutcome {
        DlnaSender.Device found;
        String foundLoc = "";
        String error = "";
        int httpStatus = 200;
    }

    static List<DlnaSender.Device> list(Context ctx) {
        List<DlnaSender.Device> out = new ArrayList<>();
        if (ctx == null) return out;
        synchronized (LOCK) {
            out = loadLocked(ctx);
        }
        return out;
    }

    static AddResult add(Context ctx, String rawInput) {
        AddResult r = new AddResult();
        if (ctx == null) {
            r.httpStatus = 500;
            r.error = "应用上下文不可用";
            return r;
        }
        ProbeOutcome po = probeInput(rawInput);
        if (po.error != null && !po.error.isEmpty()) {
            r.httpStatus = po.httpStatus >= 400 ? po.httpStatus : 404;
            r.error = po.error;
            return r;
        }
        DlnaSender.Device found = po.found;
        found.manual = true;
        found.location = po.foundLoc;
        if (found.udn == null || found.udn.trim().isEmpty()) {
            found.udn = "manual:" + found.ip + ":" + portOf(found.location);
        }
        synchronized (LOCK) {
            List<DlnaSender.Device> cur = loadLocked(ctx);
            for (int i = 0; i < cur.size(); i++) {
                DlnaSender.Device old = cur.get(i);
                if (sameDevice(old, found)) {
                    cur.set(i, found);
                    migrateAliasLocked(ctx, old, found);
                    migrateLastLocked(ctx, old, found);
                    saveLocked(ctx, cur);
                    r.ok = true;
                    r.duplicate = true;
                    r.device = found;
                    Log.i(TAG, "manual device updated udn=" + found.udn + " loc=" + safeUrl(found.location));
                    return r;
                }
            }
            if (cur.size() >= MAX_DEVICES) {
                r.httpStatus = 409;
                r.error = "手动设备数量已达上限（" + MAX_DEVICES + " 台），请先删除不用的设备";
                return r;
            }
            cur.add(found);
            saveLocked(ctx, cur);
        }
        r.ok = true;
        r.device = found;
        Log.i(TAG, "manual device added name=" + found.displayName() + " udn=" + found.udn
                + " loc=" + safeUrl(found.location));
        return r;
    }

    /** 3.5.126：编辑手动设备的 IP/端口；成功才替换并保留别名，失败保留旧记录。 */
    static AddResult update(Context ctx, String rawKey, String rawInput) {
        AddResult r = new AddResult();
        if (ctx == null) {
            r.httpStatus = 500;
            r.error = "应用上下文不可用";
            return r;
        }
        String key = rawKey == null ? "" : rawKey.trim();
        if (key.isEmpty()) {
            r.httpStatus = 400;
            r.error = "缺少要编辑的手动设备标识（UDN）";
            return r;
        }
        if (key.length() > 600) {
            r.httpStatus = 400;
            r.error = "设备标识不合法";
            return r;
        }
        DlnaSender.Device oldSnapshot;
        synchronized (LOCK) {
            oldSnapshot = findByKeyLocked(ctx, key);
        }
        if (oldSnapshot == null) {
            r.httpStatus = 404;
            r.error = "未找到该手动设备，可能已被删除";
            return r;
        }
        ProbeOutcome po = probeInput(rawInput);
        if (po.error != null && !po.error.isEmpty()) {
            r.httpStatus = po.httpStatus >= 400 ? po.httpStatus : 404;
            r.error = po.error;
            return r;
        }
        DlnaSender.Device found = po.found;
        found.manual = true;
        found.location = po.foundLoc;
        if (found.udn == null || found.udn.trim().isEmpty()) {
            found.udn = (oldSnapshot.udn != null && !oldSnapshot.udn.trim().isEmpty())
                    ? oldSnapshot.udn : "manual:" + found.ip + ":" + portOf(found.location);
        }
        synchronized (LOCK) {
            List<DlnaSender.Device> cur = loadLocked(ctx);
            DlnaSender.Device currentOld = null;
            int idx = -1;
            for (int i = 0; i < cur.size(); i++) {
                DlnaSender.Device d = cur.get(i);
                if (d != null && (keyMatches(d, key) || sameDevice(d, oldSnapshot))) {
                    idx = i;
                    currentOld = d;
                    break;
                }
            }
            if (idx < 0 || currentOld == null) {
                r.httpStatus = 404;
                r.error = "未找到该手动设备，可能已被删除";
                return r;
            }
            cur.set(idx, found);
            List<DlnaSender.Device> next = new ArrayList<>();
            for (DlnaSender.Device d : cur) {
                if (d == null) continue;
                if (d == found) {
                    next.add(d);
                } else if (!sameDevice(d, found)) {
                    next.add(d);
                }
            }
            migrateAliasLocked(ctx, currentOld, found);
            migrateLastLocked(ctx, currentOld, found);
            saveLocked(ctx, next);
            r.ok = true;
            r.updated = true;
            r.device = found;
            Log.i(TAG, "manual device updated by key=" + safeUrl(key) + " newUdn=" + found.udn
                    + " loc=" + safeUrl(found.location));
            return r;
        }
    }

    static boolean remove(Context ctx, String key) {
        if (ctx == null || key == null || key.trim().isEmpty()) return false;
        String k = key.trim();
        synchronized (LOCK) {
            List<DlnaSender.Device> cur = loadLocked(ctx);
            boolean removed = false;
            JSONObject aliases = loadAliasesLocked(ctx);
            boolean aliasChanged = false;
            List<String> favs = loadFavoritesLocked(ctx);
            boolean favChanged = false;
            for (int i = cur.size() - 1; i >= 0; i--) {
                DlnaSender.Device d = cur.get(i);
                if (d == null) continue;
                if (keyMatches(d, k)) {
                    for (String dk : deviceKeys(d)) {
                        if (aliases.has(dk)) {
                            aliases.remove(dk);
                            aliasChanged = true;
                        }
                    }
                    // 3.5.173：删除手动设备同步清理收藏，避免幽灵收藏 key 残留。
                    List<String> nextFavs = CastFavoritePolicy.removeKeys(favs, deviceKeys(d));
                    if (nextFavs.size() != favs.size()) {
                        favs = nextFavs;
                        favChanged = true;
                    }
                    clearLastIfMatchesLocked(ctx, d);
                    try { CastFailureStore.clearForDevice(ctx, d); } catch (Throwable ignored) {}
                    cur.remove(i);
                    removed = true;
                }
            }
            if (aliasChanged) saveAliasesLocked(ctx, aliases);
            if (favChanged) saveFavoritesLocked(ctx, favs);
            if (removed) saveLocked(ctx, cur);
            Log.i(TAG, "manual device remove key=" + safeUrl(k) + " removed=" + removed + " left=" + cur.size());
            return removed;
        }
    }

    /**
     * 将手动设备与 SSDP 发现结果按 UDN/location/控制地址去重合并，SSDP 结果优先；
     * 3.5.126 同时注入上次使用设备快照（离线也保留展示）并回填别名/上次使用标记。
     */
    static List<DlnaSender.Device> merge(Context ctx, List<DlnaSender.Device> discovered) {
        List<DlnaSender.Device> out = new ArrayList<>();
        if (discovered != null) {
            for (DlnaSender.Device d : discovered) {
                if (d != null) out.add(d);
            }
        }
        for (DlnaSender.Device m : list(ctx)) {
            boolean dup = false;
            for (DlnaSender.Device x : out) {
                if (sameDevice(x, m)) {
                    x.manual = true;
                    dup = true;
                    break;
                }
            }
            if (!dup) out.add(m);
        }
        synchronized (LOCK) {
            if (ctx != null) {
                DlnaSender.Device last = loadLastDeviceLocked(ctx);
                if (last != null && last.avControlUrl != null && !last.avControlUrl.isEmpty()) {
                    boolean dup = false;
                    for (DlnaSender.Device x : out) {
                        if (sameDevice(x, last)) {
                            if (last.manual) x.manual = true;
                            dup = true;
                            break;
                        }
                    }
                    if (!dup) out.add(last);
                }
                JSONObject aliases = loadAliasesLocked(ctx);
                JSONObject used = loadLastUsedLocked(ctx);
                String lastKey = loadLastKeyLocked(ctx);
                long lastAt = metaSp(ctx).getLong(META_LAST_AT, 0L);
                for (DlnaSender.Device d : out) {
                    if (d == null) continue;
                    String k = keyOf(d);
                    d.alias = aliases.optString(k, "");
                    long t = used.optLong(k, 0L);
                    boolean isLast = !lastKey.isEmpty()
                            && (lastKey.equalsIgnoreCase(k) || keyMatches(d, lastKey));
                    d.lastUsed = isLast;
                    if (isLast && lastAt > 0) t = Math.max(t, lastAt);
                    d.lastUsedAt = t;
                }
            }
        }
        return out;
    }

    static boolean isManual(Context ctx, DlnaSender.Device d) {
        if (d == null) return false;
        if (d.manual) return true;
        for (DlnaSender.Device m : list(ctx)) {
            if (sameDevice(m, d)) return true;
        }
        return false;
    }

    // ---------------- 3.5.126 别名 / 上次使用 / 设备地址文本 ----------------

    static String keyOf(DlnaSender.Device d) {
        if (d == null) return "";
        String u = s(d.udn).trim();
        if (!u.isEmpty()) return u;
        String loc = s(d.location).trim();
        if (!loc.isEmpty()) return loc;
        return s(d.avControlUrl).trim();
    }

    static List<String> deviceKeys(DlnaSender.Device d) {
        List<String> keys = new ArrayList<>();
        if (d == null) return keys;
        for (String k : new String[]{s(d.udn).trim(), s(d.location).trim(), s(d.avControlUrl).trim()}) {
            if (!k.isEmpty() && !keys.contains(k)) keys.add(k);
        }
        return keys;
    }

    private static boolean keyMatches(DlnaSender.Device d, String k) {
        if (d == null || k == null || k.trim().isEmpty()) return false;
        String key = k.trim();
        if (!s(d.udn).trim().isEmpty() && key.equalsIgnoreCase(d.udn.trim())) return true;
        if (!s(d.location).trim().isEmpty() && key.equals(d.location.trim())) return true;
        if (!s(d.avControlUrl).trim().isEmpty() && key.equals(d.avControlUrl.trim())) return true;
        return key.equalsIgnoreCase(keyOf(d));
    }

    static String aliasOf(Context ctx, String key) {
        if (ctx == null || key == null || key.trim().isEmpty()) return "";
        synchronized (LOCK) {
            return loadAliasesLocked(ctx).optString(key.trim(), "");
        }
    }

    static String aliasOfDevice(Context ctx, DlnaSender.Device d) {
        return aliasOf(ctx, keyOf(d));
    }

    /** 列表主标题：有别名优先别名，否则原名。 */
    static String viewName(Context ctx, DlnaSender.Device d) {
        if (d == null) return "";
        String alias = aliasOfDevice(ctx, d);
        return alias.isEmpty() ? d.displayName() : alias;
    }

    /** 列表展示：有别名且与原设备名不同时显示「别名（原名）」。 */
    static String viewLabel(Context ctx, DlnaSender.Device d) {
        if (d == null) return "";
        String orig = d.displayName();
        String alias = aliasOfDevice(ctx, d);
        if (alias.isEmpty() || alias.equals(orig)) return orig;
        return alias + "（" + orig + "）";
    }

    /** 3.5.126：设置/清空设备别名（空别名=清除）。支持中文，限长 32，去首尾空白并合并连续空格。 */
    static RenameResult rename(Context ctx, String rawKey, String rawAlias) {
        RenameResult r = new RenameResult();
        if (ctx == null) {
            r.httpStatus = 500;
            r.error = "应用上下文不可用";
            return r;
        }
        String inputKey = rawKey == null ? "" : rawKey.trim();
        if (inputKey.isEmpty()) {
            r.httpStatus = 400;
            r.error = "缺少要设置别名的设备标识（UDN）";
            return r;
        }
        if (inputKey.length() > 600) {
            r.httpStatus = 400;
            r.error = "设备标识不合法";
            return r;
        }
        String raw = rawAlias == null ? "" : rawAlias.trim();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isISOControl(c)) {
                r.httpStatus = 400;
                r.error = "别名不能包含换行或控制字符";
                return r;
            }
        }
        StringBuilder norm = new StringBuilder();
        boolean lastSpace = false;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isWhitespace(c)) {
                if (norm.length() > 0) lastSpace = true;
            } else {
                if (lastSpace) norm.append(' ');
                lastSpace = false;
                norm.append(c);
            }
        }
        String alias = norm.toString().trim();
        if (alias.length() > MAX_ALIAS_LEN) {
            r.httpStatus = 400;
            r.error = "别名最多 " + MAX_ALIAS_LEN + " 个字符，请缩短后再试";
            return r;
        }
        synchronized (LOCK) {
            String key = inputKey;
            for (DlnaSender.Device d : loadLocked(ctx)) {
                if (keyMatches(d, inputKey)) {
                    key = keyOf(d);
                    break;
                }
            }
            DlnaSender.Device last = loadLastDeviceLocked(ctx);
            if (key.equals(inputKey) && last != null && keyMatches(last, inputKey)) {
                key = keyOf(last);
            }
            JSONObject aliases = loadAliasesLocked(ctx);
            String before = aliases.optString(key, "");
            boolean clear = alias.isEmpty();
            boolean cleared = false;
            if (clear) {
                if (aliases.has(key)) {
                    aliases.remove(key);
                    cleared = true;
                    saveAliasesLocked(ctx, aliases);
                }
                r.message = cleared ? "已清除别名" : "该设备没有别名";
            } else {
                r.unchanged = before.equals(alias);
                try {
                    aliases.put(key, alias);
                } catch (Throwable e) {
                    r.httpStatus = 400;
                    r.error = "别名内容不合法，请重新输入";
                    return r;
                }
                saveAliasesLocked(ctx, aliases);
                r.message = r.unchanged ? "别名未变化" : "已保存别名";
            }
            r.ok = true;
            r.key = key;
            r.alias = alias;
            r.cleared = clear;
            Log.i(TAG, "rename key=" + safeUrl(key) + " clear=" + clear + " len=" + alias.length());
            return r;
        }
    }

    // ---------------- 3.5.173 收藏（统一 key 持久化，与别名/上次使用/手动设备共存） ----------------

    static List<String> favoriteKeys(Context ctx) {
        if (ctx == null) return new ArrayList<>();
        synchronized (LOCK) {
            return loadFavoritesLocked(ctx);
        }
    }

    static boolean isFavoriteKey(Context ctx, String rawKey) {
        if (ctx == null) return false;
        String k = CastFavoritePolicy.normalizeKey(rawKey);
        if (k.isEmpty()) return false;
        synchronized (LOCK) {
            return CastFavoritePolicy.contains(loadFavoritesLocked(ctx), k);
        }
    }

    static boolean isFavorite(Context ctx, DlnaSender.Device d) {
        if (ctx == null || d == null) return false;
        synchronized (LOCK) {
            List<String> favs = loadFavoritesLocked(ctx);
            for (String k : deviceKeys(d)) {
                if (CastFavoritePolicy.contains(favs, k)) return true;
            }
            return false;
        }
    }

    /** 3.5.173：某个 key 是否对应已知设备（手动/上次设备快照，或已收藏 key），用于非法/未知 key 安全回退。 */
    static boolean hasKnownKey(Context ctx, String rawKey) {
        if (ctx == null) return false;
        String key = CastFavoritePolicy.normalizeKey(rawKey);
        if (key.isEmpty()) return false;
        synchronized (LOCK) {
            for (DlnaSender.Device d : loadLocked(ctx)) {
                if (keyMatches(d, key)) return true;
            }
            DlnaSender.Device last = loadLastDeviceLocked(ctx);
            if (last != null && keyMatches(last, key)) return true;
            return CastFavoritePolicy.contains(loadFavoritesLocked(ctx), key);
        }
    }

    /** 显式收藏/取消收藏；返回规范化后的 key、最终收藏态与中文提示。 */
    static FavoriteResult setFavorite(Context ctx, String rawKey, boolean favorite) {
        FavoriteResult r = new FavoriteResult();
        if (ctx == null) {
            r.httpStatus = 500;
            r.error = "应用上下文不可用";
            return r;
        }
        String raw = rawKey == null ? "" : rawKey.trim();
        if (raw.isEmpty()) {
            r.httpStatus = 400;
            r.error = "缺少要收藏的设备标识（UDN）";
            return r;
        }
        if (raw.length() > CastFavoritePolicy.MAX_KEY_LEN) {
            r.httpStatus = 400;
            r.error = "设备标识不合法";
            return r;
        }
        String key = CastFavoritePolicy.normalizeKey(raw);
        if (key.isEmpty()) {
            r.httpStatus = 400;
            r.error = "设备标识不合法";
            return r;
        }
        synchronized (LOCK) {
            // 已存在的设备（手动/上次设备）统一用规范 key，兼容传入 location/控制地址。
            for (DlnaSender.Device d : loadLocked(ctx)) {
                if (keyMatches(d, key)) { key = keyOf(d); break; }
            }
            DlnaSender.Device last = loadLastDeviceLocked(ctx);
            if (key.equals(raw) && last != null && keyMatches(last, raw)) key = keyOf(last);
            key = CastFavoritePolicy.normalizeKey(key);
            List<String> cur = loadFavoritesLocked(ctx);
            boolean before = CastFavoritePolicy.contains(cur, key);
            List<String> next = CastFavoritePolicy.setFavorite(cur, key, favorite);
            boolean after = CastFavoritePolicy.contains(next, key);
            boolean changed = before != after;
            if (changed) saveFavoritesLocked(ctx, next);
            r.ok = true;
            r.favorite = after;
            r.changed = changed;
            r.key = key;
            r.message = favorite
                    ? (after ? (changed ? "已收藏并置顶" : "该设备已在收藏列表") : "收藏数量已达上限（" + CastFavoritePolicy.MAX_FAVORITES + " 台）")
                    : (changed ? "已取消收藏" : "该设备未收藏");
            if (favorite && !after) {
                r.ok = false;
                r.httpStatus = 409;
                r.error = "收藏数量已达上限（" + CastFavoritePolicy.MAX_FAVORITES + " 台），请先取消部分收藏";
            }
            Log.i(TAG, "favorite key=" + safeUrl(key) + " favorite=" + after + " changed=" + changed);
            return r;
        }
    }

    static String lastKey(Context ctx) {
        if (ctx == null) return "";
        synchronized (LOCK) {
            return loadLastKeyLocked(ctx);
        }
    }

    static DlnaSender.Device lastDevice(Context ctx) {
        if (ctx == null) return null;
        synchronized (LOCK) {
            return loadLastDeviceLocked(ctx);
        }
    }

    /** 3.5.126：记录设备最近使用时间与完整快照（用于重启后置顶 + 离线标记）。 */
    static void markUsed(Context ctx, DlnaSender.Device d) {
        if (ctx == null || d == null) return;
        String key = keyOf(d);
        if (key.isEmpty()) return;
        synchronized (LOCK) {
            long now = System.currentTimeMillis();
            JSONObject used = loadLastUsedLocked(ctx);
            try {
                used.put(key, now);
                // 限制历史条数，移除最早记录
                while (used.length() > MAX_LAST_USED) {
                    String oldestKey = "";
                    long oldest = Long.MAX_VALUE;
                    Iterator<String> it = used.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        long v = used.optLong(k, 0L);
                        if (v < oldest) {
                            oldest = v;
                            oldestKey = k;
                        }
                    }
                    if (oldestKey.isEmpty()) break;
                    used.remove(oldestKey);
                }
            } catch (Throwable ignored) {
            }
            SharedPreferences.Editor ed = metaSp(ctx).edit();
            ed.putString(META_LAST_USED, used.toString());
            ed.putString(META_LAST_KEY, key);
            ed.putLong(META_LAST_AT, now);
            try {
                ed.putString(META_LAST_DEVICE, toJson(d).toString());
            } catch (Throwable ignored) {
            }
            ed.apply();
            Log.i(TAG, "mark used key=" + safeUrl(key) + " name=" + d.displayName());
        }
    }

    /** 仅保存别名对应的最近设备快照（不改变 last_used 时间），用于同步 SiteView 旧偏好。 */
    static void rememberLastDevice(Context ctx, DlnaSender.Device d) {
        if (ctx == null || d == null) return;
        String key = keyOf(d);
        if (key.isEmpty()) return;
        synchronized (LOCK) {
            SharedPreferences.Editor ed = metaSp(ctx).edit();
            ed.putString(META_LAST_KEY, key);
            if (metaSp(ctx).getLong(META_LAST_AT, 0L) <= 0L) ed.putLong(META_LAST_AT, System.currentTimeMillis());
            try {
                ed.putString(META_LAST_DEVICE, toJson(d).toString());
            } catch (Throwable ignored) {
            }
            ed.apply();
        }
    }

    static String deviceAddressText(DlnaSender.Device d) {
        if (d == null) return "";
        String loc = s(d.location).trim();
        if (!loc.isEmpty()) {
            try {
                URL u = new URL(loc);
                String host = u.getHost();
                int p = u.getPort();
                if (host != null && !host.isEmpty() && p > 0) return host + ":" + p;
                if (host != null && !host.isEmpty()) return host;
            } catch (Throwable ignored) {
            }
        }
        String ip = s(d.ip).trim();
        int p = portOf(!loc.isEmpty() ? loc : d.avControlUrl);
        if (!ip.isEmpty()) return p > 0 ? (ip + ":" + p) : ip;
        return loc;
    }

    // ---------------- 内部探测/存储 ----------------

    private static ProbeOutcome probeInput(String rawInput) {
        ProbeOutcome po = new ProbeOutcome();
        ParsedInput pi = parseInput(rawInput);
        if (pi.error != null) {
            po.httpStatus = 400;
            po.error = pi.error;
            return po;
        }
        DlnaSender.Device found = null;
        String foundLoc = "";
        boolean sawTimeout = false;
        boolean sawConnectError = false;
        boolean sawOther = false;
        for (String loc : pi.candidates) {
            try {
                List<DlnaSender.Device> ds = DlnaSender.fetchDescription(loc, PROBE_CONNECT_MS, PROBE_READ_MS);
                if (ds != null) {
                    for (DlnaSender.Device d : ds) {
                        if (d != null && d.avControlUrl != null && !d.avControlUrl.isEmpty()) {
                            found = d;
                            foundLoc = loc;
                            break;
                        }
                    }
                }
                if (found != null) break;
                sawOther = true;
            } catch (Throwable e) {
                Throwable root = e;
                while (root.getCause() != null && root.getCause() != root) root = root.getCause();
                if (root instanceof SocketTimeoutException) {
                    sawTimeout = true;
                } else if (root instanceof ConnectException) {
                    sawConnectError = true;
                } else {
                    sawOther = true;
                }
                Log.d(TAG, "probe " + safeUrl(loc) + " failed: " + e.getClass().getSimpleName());
            }
        }
        if (found == null) {
            po.httpStatus = 404;
            if (sawTimeout) po.error = "连接超时，请检查 IP/端口是否正确且设备与手机在同一局域网";
            else if (sawConnectError) po.error = "无法连接设备，请检查 IP/端口是否正确且设备与手机在同一局域网";
            else if (sawOther) po.error = "未在该地址发现 DLNA 投屏设备（请确认设备支持 MediaRenderer 且描述地址正确）";
            else po.error = "未在该地址发现 DLNA 投屏设备";
            return po;
        }
        po.found = found;
        po.foundLoc = foundLoc;
        return po;
    }

    private static DlnaSender.Device findByKeyLocked(Context ctx, String key) {
        for (DlnaSender.Device d : loadLocked(ctx)) {
            if (d != null && keyMatches(d, key)) return d;
        }
        return null;
    }

    private static SharedPreferences metaSp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(META_PREF, Context.MODE_PRIVATE);
    }

    private static JSONObject loadAliasesLocked(Context ctx) {
        try {
            String raw = metaSp(ctx).getString(META_ALIASES, "");
            if (raw != null && !raw.isEmpty()) return new JSONObject(raw);
        } catch (Throwable ignored) {
        }
        return new JSONObject();
    }

    private static void saveAliasesLocked(Context ctx, JSONObject aliases) {
        try {
            metaSp(ctx).edit().putString(META_ALIASES, aliases == null ? "{}" : aliases.toString()).apply();
        } catch (Throwable e) {
            Log.w(TAG, "saveAliases failed: " + e.getClass().getSimpleName());
        }
    }

    private static JSONObject loadLastUsedLocked(Context ctx) {
        try {
            String raw = metaSp(ctx).getString(META_LAST_USED, "");
            if (raw != null && !raw.isEmpty()) return new JSONObject(raw);
        } catch (Throwable ignored) {
        }
        return new JSONObject();
    }

    private static String loadLastKeyLocked(Context ctx) {
        String key = metaSp(ctx).getString(META_LAST_KEY, "");
        if (key != null && !key.trim().isEmpty()) return key.trim();
        // 兼容 3.5.125 之前 SiteView 独立 cast_prefs 中的 lastUdn
        try {
            String old = ctx.getApplicationContext().getSharedPreferences("cast_prefs", Context.MODE_PRIVATE)
                    .getString("lastUdn", "");
            if (old != null && !old.trim().isEmpty()) return old.trim();
        } catch (Throwable ignored) {
        }
        return "";
    }

    private static DlnaSender.Device loadLastDeviceLocked(Context ctx) {
        try {
            String raw = metaSp(ctx).getString(META_LAST_DEVICE, "");
            if (raw == null || raw.isEmpty()) return null;
            DlnaSender.Device d = fromJson(new JSONObject(raw));
            if (d != null && d.avControlUrl != null && !d.avControlUrl.isEmpty()) return d;
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void migrateAliasLocked(Context ctx, DlnaSender.Device oldD, DlnaSender.Device newD) {
        try {
            CastFailureStore.migrateDevice(ctx, oldD, newD);
        } catch (Throwable e) {
            Log.w(TAG, "migrateFailureHint failed: " + e.getClass().getSimpleName());
        }
        try {
            String oldKey = keyOf(oldD);
            String newKey = keyOf(newD);
            if (!oldKey.isEmpty() && !newKey.isEmpty() && !oldKey.equalsIgnoreCase(newKey)) {
                List<String> favs = loadFavoritesLocked(ctx);
                List<String> next = CastFavoritePolicy.migrate(favs, oldKey, newKey);
                if (next.size() != favs.size() || !CastFavoritePolicy.sanitize(favs).equals(next)) {
                    saveFavoritesLocked(ctx, next);
                }
            }
            if (oldKey.isEmpty() || newKey.isEmpty() || oldKey.equalsIgnoreCase(newKey)) return;
            JSONObject aliases = loadAliasesLocked(ctx);
            if (!aliases.has(oldKey)) return;
            String alias = aliases.optString(oldKey, "");
            aliases.remove(oldKey);
            if (alias != null && !alias.isEmpty() && !aliases.has(newKey)) aliases.put(newKey, alias);
            saveAliasesLocked(ctx, aliases);
        } catch (Throwable e) {
            Log.w(TAG, "migrateAlias failed: " + e.getClass().getSimpleName());
        }
    }

    private static List<String> loadFavoritesLocked(Context ctx) {
        try {
            String raw = metaSp(ctx).getString(META_FAVORITES, "");
            return CastFavoritePolicy.decode(raw);
        } catch (Throwable e) {
            Log.w(TAG, "loadFavorites failed: " + e.getClass().getSimpleName());
            return new ArrayList<>();
        }
    }

    private static void saveFavoritesLocked(Context ctx, List<String> favs) {
        try {
            metaSp(ctx).edit().putString(META_FAVORITES, CastFavoritePolicy.encode(favs)).apply();
        } catch (Throwable e) {
            Log.w(TAG, "saveFavorites failed: " + e.getClass().getSimpleName());
        }
    }

    private static void migrateLastLocked(Context ctx, DlnaSender.Device oldD, DlnaSender.Device newD) {
        try {
            String oldKey = keyOf(oldD);
            String newKey = keyOf(newD);
            if (oldKey.isEmpty() || newKey.isEmpty()) return;
            SharedPreferences sp = metaSp(ctx);
            DlnaSender.Device last = loadLastDeviceLocked(ctx);
            String lastKey = sp.getString(META_LAST_KEY, "");
            boolean matches = (lastKey != null && !lastKey.isEmpty() && keyMatches(oldD, lastKey))
                    || (last != null && sameDevice(last, oldD));
            if (!matches) {
                // 兼容旧版 SiteView 仅存 cast_prefs.lastUdn 的场景：更新设备时把“上次使用”迁移到新地址
                try {
                    String legacy = ctx.getApplicationContext()
                            .getSharedPreferences("cast_prefs", Context.MODE_PRIVATE)
                            .getString("lastUdn", "");
                    if (legacy != null && !legacy.isEmpty() && keyMatches(oldD, legacy)) matches = true;
                } catch (Throwable ignored) {
                }
            }
            JSONObject used = loadLastUsedLocked(ctx);
            boolean usedChanged = false;
            if (!oldKey.equalsIgnoreCase(newKey) && used.has(oldKey)) {
                long t = used.optLong(oldKey, 0L);
                used.remove(oldKey);
                if (used.optLong(newKey, 0L) < t) used.put(newKey, t);
                usedChanged = true;
            }
            if (matches) {
                SharedPreferences.Editor ed = sp.edit();
                ed.putString(META_LAST_KEY, newKey);
                try {
                    ed.putString(META_LAST_DEVICE, toJson(newD).toString());
                } catch (Throwable ignored) {
                }
                if (usedChanged) ed.putString(META_LAST_USED, used.toString());
                ed.apply();
            } else if (usedChanged) {
                sp.edit().putString(META_LAST_USED, used.toString()).apply();
            }
        } catch (Throwable e) {
            Log.w(TAG, "migrateLast failed: " + e.getClass().getSimpleName());
        }
    }

    private static void clearLastIfMatchesLocked(Context ctx, DlnaSender.Device removed) {
        try {
            SharedPreferences sp = metaSp(ctx);
            String lastKey = sp.getString(META_LAST_KEY, "");
            DlnaSender.Device last = loadLastDeviceLocked(ctx);
            boolean matches = (lastKey != null && !lastKey.isEmpty() && keyMatches(removed, lastKey))
                    || (last != null && sameDevice(last, removed));
            if (!matches) {
                try {
                    String legacy = ctx.getApplicationContext()
                            .getSharedPreferences("cast_prefs", Context.MODE_PRIVATE)
                            .getString("lastUdn", "");
                    if (legacy != null && !legacy.isEmpty() && keyMatches(removed, legacy)) {
                        ctx.getApplicationContext().getSharedPreferences("cast_prefs", Context.MODE_PRIVATE)
                                .edit().remove("lastUdn").remove("lastIp").remove("lastName").remove("lastAt").apply();
                    }
                } catch (Throwable ignored) {
                }
                return;
            }
            SharedPreferences.Editor ed = sp.edit();
            ed.remove(META_LAST_KEY);
            ed.remove(META_LAST_AT);
            ed.remove(META_LAST_DEVICE);
            JSONObject used = loadLastUsedLocked(ctx);
            boolean changed = false;
            for (String k : deviceKeys(removed)) {
                if (used.has(k)) {
                    used.remove(k);
                    changed = true;
                }
            }
            if (changed) ed.putString(META_LAST_USED, used.toString());
            ed.apply();
        } catch (Throwable ignored) {
        }
    }

    private static boolean sameDevice(DlnaSender.Device a, DlnaSender.Device b) {
        if (a == null || b == null) return false;
        String au = a.udn == null ? "" : a.udn.trim();
        String bu = b.udn == null ? "" : b.udn.trim();
        if (!au.isEmpty() && !bu.isEmpty() && au.equalsIgnoreCase(bu)) return true;
        if (a.location != null && !a.location.isEmpty() && a.location.equals(b.location)) return true;
        return a.avControlUrl != null && !a.avControlUrl.isEmpty() && a.avControlUrl.equals(b.avControlUrl);
    }

    private static List<DlnaSender.Device> loadLocked(Context ctx) {
        List<DlnaSender.Device> out = new ArrayList<>();
        try {
            SharedPreferences sp = ctx.getApplicationContext()
                    .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            String raw = sp.getString(KEY, "");
            if (raw == null || raw.isEmpty()) return out;
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                DlnaSender.Device d = fromJson(arr.optJSONObject(i));
                if (d != null && d.avControlUrl != null && !d.avControlUrl.isEmpty()) {
                    d.manual = true;
                    out.add(d);
                }
            }
        } catch (Throwable e) {
            Log.w(TAG, "loadLocked failed: " + e.getClass().getSimpleName());
        }
        return out;
    }

    private static void saveLocked(Context ctx, List<DlnaSender.Device> list) {
        try {
            JSONArray arr = new JSONArray();
            for (DlnaSender.Device d : list) {
                if (d != null) arr.put(toJson(d));
            }
            ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE)
                    .edit().putString(KEY, arr.toString()).apply();
        } catch (Throwable e) {
            Log.w(TAG, "save failed: " + e.getClass().getSimpleName());
        }
    }

    static JSONObject toJson(DlnaSender.Device d) throws Exception {
        JSONObject o = new JSONObject();
        o.put("friendlyName", s(d.friendlyName));
        o.put("ip", s(d.ip));
        o.put("location", s(d.location));
        o.put("udn", s(d.udn));
        o.put("manufacturer", s(d.manufacturer));
        o.put("modelName", s(d.modelName));
        o.put("deviceType", s(d.deviceType));
        o.put("manual", d.manual);
        o.put("avControlUrl", s(d.avControlUrl));
        o.put("avServiceType", s(d.avServiceType));
        o.put("avScpdUrl", s(d.avScpdUrl));
        o.put("avEventUrl", s(d.avEventUrl));
        o.put("rcControlUrl", s(d.rcControlUrl));
        o.put("rcServiceType", s(d.rcServiceType));
        o.put("rcScpdUrl", s(d.rcScpdUrl));
        o.put("rcEventUrl", s(d.rcEventUrl));
        JSONArray av = new JSONArray();
        if (d.avActions != null) for (String x : d.avActions) av.put(s(x));
        o.put("avActions", av);
        JSONArray rc = new JSONArray();
        if (d.rcActions != null) for (String x : d.rcActions) rc.put(s(x));
        o.put("rcActions", rc);
        return o;
    }

    private static DlnaSender.Device fromJson(JSONObject o) {
        if (o == null) return null;
        try {
            DlnaSender.Device d = new DlnaSender.Device();
            d.friendlyName = o.optString("friendlyName", "");
            d.ip = o.optString("ip", "");
            d.location = o.optString("location", "");
            d.udn = o.optString("udn", "");
            d.manufacturer = o.optString("manufacturer", "");
            d.modelName = o.optString("modelName", "");
            d.deviceType = o.optString("deviceType", "");
            d.avControlUrl = o.optString("avControlUrl", "");
            d.avServiceType = o.optString("avServiceType", "");
            d.avScpdUrl = o.optString("avScpdUrl", "");
            d.avEventUrl = o.optString("avEventUrl", "");
            d.rcControlUrl = o.optString("rcControlUrl", "");
            d.rcServiceType = o.optString("rcServiceType", "");
            d.rcScpdUrl = o.optString("rcScpdUrl", "");
            d.rcEventUrl = o.optString("rcEventUrl", "");
            JSONArray av = o.optJSONArray("avActions");
            if (av != null) for (int i = 0; i < av.length(); i++) d.avActions.add(av.optString(i, ""));
            JSONArray rc = o.optJSONArray("rcActions");
            if (rc != null) for (int i = 0; i < rc.length(); i++) d.rcActions.add(rc.optString(i, ""));
            d.manual = o.optBoolean("manual", true);
            return d;
        } catch (Throwable e) {
            return null;
        }
    }

    private static final class ParsedInput {
        String error;
        final List<String> candidates = new ArrayList<>();
    }

    private static ParsedInput parseInput(String raw) {
        ParsedInput pi = new ParsedInput();
        String input = raw == null ? "" : raw.trim();
        if (input.isEmpty()) {
            pi.error = "请输入设备 IP 或 IP:端口（如 192.168.1.20 或 192.168.1.20:49155）";
            return pi;
        }
        for (int i = 0; i < input.length(); i++) {
            if (Character.isWhitespace(input.charAt(i))) {
                pi.error = "地址不能包含空格，请输入 IP 或 IP:端口";
                return pi;
            }
        }
        boolean hadScheme = input.contains("://");
        String s = hadScheme ? input : "http://" + input;
        URI uri;
        try {
            uri = new URI(s);
        } catch (Throwable e) {
            pi.error = "地址格式不正确，请输入 IP 或 IP:端口（如 192.168.1.20:49155）";
            return pi;
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            pi.error = "仅支持 http/https 地址";
            return pi;
        }
        if (uri.getUserInfo() != null) {
            pi.error = "地址不能包含用户名或密码";
            return pi;
        }
        String host = uri.getHost();
        if (host == null || host.isEmpty() || !validHost(host)) {
            pi.error = "IP 或主机名格式不正确，请输入如 192.168.1.20 或 192.168.1.20:49155";
            return pi;
        }
        int port = uri.getPort();
        if (port > 65535) {
            pi.error = "端口必须在 1~65535 之间";
            return pi;
        }
        String path = uri.getPath();
        String query = uri.getQuery();
        String basePath = (path == null || path.isEmpty() || "/".equals(path)) ? "/desc.xml" : path;
        String suffix = (query == null || query.isEmpty()) ? "" : ("?" + query);
        boolean hasPort = port > 0;
        if (hasPort) {
            pi.candidates.add(scheme + "://" + host + ":" + port + basePath + suffix);
        } else if (hadScheme || (path != null && !path.isEmpty() && !"/".equals(path))) {
            pi.candidates.add(scheme + "://" + host + basePath + suffix);
        } else {
            for (int p : DEFAULT_PORTS) {
                pi.candidates.add(scheme + "://" + host + ":" + p + basePath + suffix);
            }
        }
        if (pi.candidates.isEmpty()) {
            pi.error = "请输入设备 IP 或 IP:端口";
        }
        return pi;
    }

    private static boolean validHost(String h) {
        if (h == null || h.isEmpty() || h.length() > 253) return false;
        if (isIpv4(h)) return true;
        if (h.indexOf(':') >= 0) return true;
        return h.matches("[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?(\\.[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*");
    }

    private static boolean isIpv4(String h) {
        String[] parts = h.split("\\.", -1);
        if (parts.length != 4) return false;
        for (String p : parts) {
            if (p.isEmpty() || p.length() > 3) return false;
            for (int i = 0; i < p.length(); i++) if (!Character.isDigit(p.charAt(i))) return false;
            int v;
            try {
                v = Integer.parseInt(p);
            } catch (Throwable e) {
                return false;
            }
            if (v < 0 || v > 255) return false;
        }
        return true;
    }

    private static int portOf(String url) {
        try {
            URL u = new URL(url);
            int p = u.getPort();
            return p > 0 ? p : ("https".equalsIgnoreCase(u.getProtocol()) ? 443 : 80);
        } catch (Throwable e) {
            return 49152;
        }
    }

    private static String safeUrl(String s) {
        if (s == null) return "";
        return s.length() > 160 ? s.substring(0, 160) : s;
    }

    private static String s(String x) {
        return x == null ? "" : x;
    }
}