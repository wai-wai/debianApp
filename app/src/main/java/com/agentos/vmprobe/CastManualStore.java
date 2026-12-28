package com.agentos.vmprobe;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 3.5.125：手动添加/按 IP 直连的投屏设备存储。
 *
 * <p>输入 IP 或 IP:端口，主动探测 device.xml（默认按常见 DLNA 端口依次尝试），
 * 解析 UDN/名称/AVTransport/RenderingControl 后持久化到 SharedPreferences。
 * 与 SSDP 自动发现结果按 UDN / location 去重后统一展示、投屏与控制；可删除。
 */
final class CastManualStore {

    private static final String TAG = "CastManualStore";
    private static final String PREF = "cast_manual_devices";
    private static final String KEY = "items";
    private static final int MAX_DEVICES = 24;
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
        String error = "";
        DlnaSender.Device device;
    }

    static List<DlnaSender.Device> list(Context ctx) {
        List<DlnaSender.Device> out = new ArrayList<>();
        if (ctx == null) return out;
        synchronized (LOCK) {
            try {
                SharedPreferences sp = ctx.getApplicationContext()
                        .getSharedPreferences(PREF, Context.MODE_PRIVATE);
                String raw = sp.getString(KEY, "");
                if (raw == null || raw.isEmpty()) return out;
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    DlnaSender.Device d = fromJson(o);
                    if (d != null && d.avControlUrl != null && !d.avControlUrl.isEmpty()) {
                        d.manual = true;
                        out.add(d);
                    }
                }
            } catch (Throwable e) {
                Log.w(TAG, "load failed: " + e.getClass().getSimpleName());
            }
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
        ParsedInput pi = parseInput(rawInput);
        if (pi.error != null) {
            r.httpStatus = 400;
            r.error = pi.error;
            return r;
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
            r.httpStatus = 404;
            if (sawTimeout) r.error = "连接超时，请检查 IP/端口是否正确且设备与手机在同一局域网";
            else if (sawConnectError) r.error = "无法连接设备，请检查 IP/端口是否正确且设备与手机在同一局域网";
            else if (sawOther) r.error = "未在该地址发现 DLNA 投屏设备（请确认设备支持 MediaRenderer 且描述地址正确）";
            else r.error = "未在该地址发现 DLNA 投屏设备";
            return r;
        }
        found.manual = true;
        found.location = foundLoc;
        if (found.udn == null || found.udn.trim().isEmpty()) {
            found.udn = "manual:" + found.ip + ":" + portOf(foundLoc);
        }
        synchronized (LOCK) {
            List<DlnaSender.Device> cur = loadLocked(ctx);
            for (int i = 0; i < cur.size(); i++) {
                DlnaSender.Device old = cur.get(i);
                if (sameDevice(old, found)) {
                    cur.set(i, found);
                    saveLocked(ctx, cur);
                    r.ok = true;
                    r.duplicate = true;
                    r.device = found;
                    Log.i(TAG, "manual device updated udn=" + found.udn + " loc=" + safeUrl(foundLoc));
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
                + " loc=" + safeUrl(foundLoc));
        return r;
    }

    static boolean remove(Context ctx, String key) {
        if (ctx == null || key == null || key.trim().isEmpty()) return false;
        String k = key.trim();
        synchronized (LOCK) {
            List<DlnaSender.Device> cur = loadLocked(ctx);
            boolean removed = false;
            for (int i = cur.size() - 1; i >= 0; i--) {
                DlnaSender.Device d = cur.get(i);
                if (d == null) continue;
                if (k.equalsIgnoreCase(d.udn) || k.equals(d.location) || k.equals(d.avControlUrl)) {
                    cur.remove(i);
                    removed = true;
                }
            }
            if (removed) saveLocked(ctx, cur);
            Log.i(TAG, "manual device remove key=" + safeUrl(k) + " removed=" + removed + " left=" + cur.size());
            return removed;
        }
    }

    /** 将手动设备与 SSDP 发现结果按 UDN/location/控制地址去重合并，SSDP 结果优先。 */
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

    private static JSONObject toJson(DlnaSender.Device d) throws Exception {
        JSONObject o = new JSONObject();
        o.put("friendlyName", s(d.friendlyName));
        o.put("ip", s(d.ip));
        o.put("location", s(d.location));
        o.put("udn", s(d.udn));
        o.put("manufacturer", s(d.manufacturer));
        o.put("modelName", s(d.modelName));
        o.put("deviceType", s(d.deviceType));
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
            d.manual = true;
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
            // 用户显式给了完整 URL/路径：按默认 80/443 端口只尝试该描述地址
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
        if (h.indexOf(':') >= 0) return true; // IPv6 字面量（URI 解析后不带方括号）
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