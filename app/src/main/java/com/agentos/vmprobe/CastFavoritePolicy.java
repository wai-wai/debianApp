package com.agentos.vmprobe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 3.5.173：投屏设备收藏/置顶与排序增强纯 JVM 策略。
 *
 * <p>负责收藏 key 规范化/去重/上限、切换、改地址迁移、删除清理、损坏存储安全回退，
 * 以及稳定排序：在线收藏优先；在线设备随后（最近使用→延迟→名称/key）；
 * 收藏离线设备仍保留但排到所有在线设备之后；最后是其他离线设备。
 * 不依赖 Android Framework，供 CastManualStore/LanCastBridge/UI 与主机 harness 共用。</p>
 */
public final class CastFavoritePolicy {

    private CastFavoritePolicy() {
    }

    public static final int MAX_FAVORITES = 64;
    public static final int MAX_KEY_LEN = 600;

    public static String starPrefix(boolean favorite) {
        return favorite ? "★ 收藏 · " : "";
    }

    public static String toggleMessage(boolean favorite, String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) n = "该设备";
        return favorite ? "已收藏「" + n + "」并置顶" : "已取消收藏「" + n + "」";
    }

    /** 非法/空/超长/含控制字符的 key 返回空串；正常 key 去首尾空白。 */
    public static String normalizeKey(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.isEmpty() || s.length() > MAX_KEY_LEN) return "";
        for (int i = 0; i < s.length(); i++) {
            if (Character.isISOControl(s.charAt(i))) return "";
        }
        return s;
    }

    public static boolean sameKey(String a, String b) {
        String na = normalizeKey(a);
        String nb = normalizeKey(b);
        return !na.isEmpty() && !nb.isEmpty() && na.equalsIgnoreCase(nb);
    }

    public static boolean contains(List<String> keys, String key) {
        return indexOf(keys, key) >= 0;
    }

    public static int indexOf(List<String> keys, String key) {
        String nk = normalizeKey(key);
        if (keys == null || nk.isEmpty()) return -1;
        for (int i = 0; i < keys.size(); i++) {
            String k = normalizeKey(keys.get(i));
            if (!k.isEmpty() && k.equalsIgnoreCase(nk)) return i;
        }
        return -1;
    }

    /** 规范化去重（保留首次出现的 key，大小写不敏感去重），最多保留 MAX_FAVORITES 个。 */
    public static List<String> sanitize(List<String> raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) return out;
        for (String r : raw) {
            String k = normalizeKey(r);
            if (k.isEmpty()) continue;
            if (indexOf(out, k) >= 0) continue;
            if (out.size() >= MAX_FAVORITES) break;
            out.add(k);
        }
        return out;
    }

    /** 切换收藏：已存在则移除，不存在且未达上限则追加；输入/输出均为新列表。 */
    public static List<String> toggle(List<String> keys, String key) {
        List<String> out = sanitize(keys);
        String k = normalizeKey(key);
        if (k.isEmpty()) return out;
        int ix = indexOf(out, k);
        if (ix >= 0) {
            out.remove(ix);
        } else if (out.size() < MAX_FAVORITES) {
            out.add(k);
        }
        return out;
    }

    /** 显式设置收藏/取消收藏；返回新列表。 */
    public static List<String> setFavorite(List<String> keys, String key, boolean favorite) {
        List<String> out = sanitize(keys);
        String k = normalizeKey(key);
        if (k.isEmpty()) return out;
        int ix = indexOf(out, k);
        if (favorite) {
            if (ix < 0 && out.size() < MAX_FAVORITES) out.add(k);
        } else if (ix >= 0) {
            out.remove(ix);
        }
        return out;
    }

    /** 改地址/别名 key 迁移：把 oldKey 的收藏迁移到 newKey（去重，newKey 已存在也清理 oldKey）。 */
    public static List<String> migrate(List<String> keys, String oldKey, String newKey) {
        List<String> out = sanitize(keys);
        String o = normalizeKey(oldKey);
        String n = normalizeKey(newKey);
        if (o.isEmpty() || n.isEmpty() || o.equalsIgnoreCase(n)) return out;
        int oi = indexOf(out, o);
        if (oi < 0) return out;
        out.remove(oi);
        if (indexOf(out, n) < 0 && out.size() < MAX_FAVORITES) out.add(n);
        return out;
    }

    /** 删除手动设备时清理该设备所有 key 的收藏（UDN/location/控制地址）。 */
    public static List<String> removeKeys(List<String> keys, List<String> removeKeys) {
        List<String> out = sanitize(keys);
        if (removeKeys == null) return out;
        for (String rk : removeKeys) {
            int ix = indexOf(out, rk);
            if (ix >= 0) out.remove(ix);
        }
        return out;
    }

    public static List<String> removeKey(List<String> keys, String key) {
        List<String> out = sanitize(keys);
        int ix = indexOf(out, key);
        if (ix >= 0) out.remove(ix);
        return out;
    }

    /** 以简单 JSON 字符串数组持久化（key 含引号/反斜杠时转义）。 */
    public static String encode(List<String> keys) {
        List<String> clean = sanitize(keys);
        StringBuilder sb = new StringBuilder(clean.size() * 24 + 2);
        sb.append('[');
        for (int i = 0; i < clean.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('"');
            String k = clean.get(i);
            for (int j = 0; j < k.length(); j++) {
                char c = k.charAt(j);
                switch (c) {
                    case '\\': sb.append("\\\\"); break;
                    case '"': sb.append("\\\""); break;
                    case '\n': sb.append("\\n"); break;
                    case '\r': sb.append("\\r"); break;
                    case '\t': sb.append("\\t"); break;
                    default: sb.append(c);
                }
            }
            sb.append('"');
        }
        sb.append(']');
        return sb.toString();
    }

    /**
     * 安全解码：旧版 meta 缺失（null/空）→ 空列表；损坏/截断/非数组垃圾 → 空列表；
     * 兼容旧式换行分隔的 key 列表；结果统一去重/清洗/限长。
     */
    public static List<String> decode(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) return out;
        String s = raw.trim();
        if (s.isEmpty()) return out;
        if (s.startsWith("[")) {
            if (!s.endsWith("]")) return out;
            String body = s.substring(1, s.length() - 1).trim();
            if (body.isEmpty()) return out;
            int i = 0;
            while (i < body.length()) {
                while (i < body.length() && (Character.isWhitespace(body.charAt(i)) || body.charAt(i) == ',')) i++;
                if (i >= body.length()) break;
                if (body.charAt(i) != '"') return new ArrayList<>();
                i++;
                StringBuilder cur = new StringBuilder();
                boolean closed = false;
                while (i < body.length()) {
                    char c = body.charAt(i++);
                    if (c == '"') { closed = true; break; }
                    if (c == '\\') {
                        if (i >= body.length()) return new ArrayList<>();
                        char e = body.charAt(i++);
                        switch (e) {
                            case '"': cur.append('"'); break;
                            case '\\': cur.append('\\'); break;
                            case '/': cur.append('/'); break;
                            case 'n': cur.append('\n'); break;
                            case 'r': cur.append('\r'); break;
                            case 't': cur.append('\t'); break;
                            case 'b': cur.append('\b'); break;
                            case 'f': cur.append('\f'); break;
                            case 'u':
                                if (i + 4 > body.length()) return new ArrayList<>();
                                try {
                                    cur.append((char) Integer.parseInt(body.substring(i, i + 4), 16));
                                } catch (Throwable e1) {
                                    return new ArrayList<>();
                                }
                                i += 4;
                                break;
                            default:
                                return new ArrayList<>();
                        }
                    } else {
                        cur.append(c);
                    }
                }
                if (!closed) return new ArrayList<>();
                String k = normalizeKey(cur.toString());
                if (!k.isEmpty() && indexOf(out, k) < 0 && out.size() < MAX_FAVORITES) out.add(k);
            }
            return out;
        }
        if (s.startsWith("{") || s.startsWith("\"")) return out;
        String low = s.toLowerCase(Locale.ROOT);
        if (low.equals("null") || low.equals("true") || low.equals("false") || low.equals("undefined")) return out;
        // 兼容早期可能的换行分隔字符串；控制字符垃圾直接丢弃。
        for (String line : s.split("\\r?\\n")) {
            String k = normalizeKey(line);
            if (k.isEmpty()) continue;
            if (indexOf(out, k) < 0 && out.size() < MAX_FAVORITES) out.add(k);
        }
        return out;
    }

    public static final class RankItem {
        public String key = "";
        public String name = "";
        public boolean online;
        public boolean favorite;
        public boolean lastUsed;
        public long lastUsedAt;
        public int latencyMs = -1;

        public RankItem() {
        }

        public RankItem(String key, String name, boolean online, boolean favorite,
                        boolean lastUsed, long lastUsedAt, int latencyMs) {
            this.key = key == null ? "" : key;
            this.name = name == null ? "" : name;
            this.online = online;
            this.favorite = favorite;
            this.lastUsed = lastUsed;
            this.lastUsedAt = lastUsedAt;
            this.latencyMs = latencyMs;
        }
    }

    /**
     * 稳定分桶：0=在线收藏；1=其他在线；2=离线收藏；3=其他离线。
     * 收藏离线仍保留展示但不会把在线可达设备挤到后面。
     */
    public static int bucket(boolean online, boolean favorite) {
        if (online && favorite) return 0;
        if (online) return 1;
        if (favorite) return 2;
        return 3;
    }

    public static int compareRank(RankItem a, RankItem b) {
        if (a == null && b == null) return 0;
        if (a == null) return 1;
        if (b == null) return -1;
        int ba = bucket(a.online, a.favorite);
        int bb = bucket(b.online, b.favorite);
        if (ba != bb) return Integer.compare(ba, bb);
        boolean aFav = a.online && a.favorite;
        boolean bFav = b.online && b.favorite;
        if (aFav != bFav) return aFav ? -1 : 1;
        if (a.lastUsedAt != b.lastUsedAt) return a.lastUsedAt > b.lastUsedAt ? -1 : 1;
        if (a.lastUsed != b.lastUsed) return a.lastUsed ? -1 : 1;
        int la = (a.online && a.latencyMs > 0) ? a.latencyMs : Integer.MAX_VALUE;
        int lb = (b.online && b.latencyMs > 0) ? b.latencyMs : Integer.MAX_VALUE;
        if (la != lb) return Integer.compare(la, lb);
        int c = a.name.compareToIgnoreCase(b.name);
        if (c != 0) return c;
        return a.key.compareToIgnoreCase(b.key);
    }

    public static List<RankItem> sortRank(List<RankItem> items) {
        List<RankItem> out = new ArrayList<>();
        if (items != null) {
            for (RankItem it : items) if (it != null) out.add(it);
        }
        Collections.sort(out, new Comparator<RankItem>() {
            @Override public int compare(RankItem a, RankItem b) {
                return compareRank(a, b);
            }
        });
        return out;
    }

    /** 候选设备排序比较（候选均已在线/已过滤）：收藏优先→最近使用→上次使用→延迟→名称。 */
    public static int compareCandidate(boolean favA, long lastAtA, boolean lastUsedA, int latencyA, String labelA,
                                       boolean favB, long lastAtB, boolean lastUsedB, int latencyB, String labelB) {
        if (favA != favB) return favA ? -1 : 1;
        if (lastAtA != lastAtB) return lastAtA > lastAtB ? -1 : 1;
        if (lastUsedA != lastUsedB) return lastUsedA ? -1 : 1;
        boolean ak = latencyA > 0;
        boolean bk = latencyB > 0;
        if (ak != bk) return ak ? -1 : 1;
        if (ak && latencyA != latencyB) return latencyA < latencyB ? -1 : 1;
        String la = labelA == null ? "" : labelA;
        String lb = labelB == null ? "" : labelB;
        return la.compareToIgnoreCase(lb);
    }

    public static String sortDescription() {
        return "收藏在线优先 → 上次使用 → 在线/延迟 → 名称/key；收藏离线保留并标离线";
    }

}
