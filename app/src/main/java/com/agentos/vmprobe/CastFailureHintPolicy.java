package com.agentos.vmprobe;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 3.5.167：投屏失败原因识别、小白友好中文引导与设备「上次连接失败」标记纯 JVM 策略。
 *
 * <p>把连接/重连/预载/切换中的原始异常或中文错误归一为：超时/不可达（可能被 vivo/荣耀/ColorOS 等
 * 系统后台冻结）、拒绝连接/端口不通、设备离线、协议不支持、其他；只输出中文标题与排查步骤，不回显
 * 堆栈或原始异常细节。同时提供按设备 key 持久化的失败记录（7 天过期、次数、损坏/旧格式安全降级、
 * 成功清除、手动设备改地址 key 迁移）编解码与查询，不依赖 Android Framework，供主机 harness 测试。
 */
public final class CastFailureHintPolicy {

    private CastFailureHintPolicy() {
    }

    public static final String TYPE_TIMEOUT = "TIMEOUT_FROZEN";
    public static final String TYPE_UNREACHABLE = "UNREACHABLE";
    public static final String TYPE_REFUSED = "REFUSED";
    public static final String TYPE_OFFLINE = "OFFLINE";
    public static final String TYPE_PROTOCOL = "PROTOCOL_UNSUPPORTED";
    /** 3.5.175: 接收端 1.0.38+ 屏蔽名单拒绝，HTTP 403 sender_blocked。 */
    public static final String TYPE_BLOCKED = "SENDER_BLOCKED";
    public static final String BLOCKED_MESSAGE = "接收端已屏蔽本机，请在接收端首页『屏蔽名单/管理』解除后再试";
    public static final String TYPE_OTHER = "OTHER";

    /** 设备上次失败标记展示有效期（7 天）。 */
    public static final long TTL_MS = 7L * 24L * 60L * 60L * 1000L;
    /** 上限：单条 key 长度、清理后最多保留记录数、次数封顶。 */
    public static final int MAX_KEY_LEN = 600;
    public static final int MAX_ENTRIES = 64;
    public static final int MAX_COUNT = 999;
    public static final int MAX_REASON_INPUT = 2048;
    public static final String STORE_VERSION = "v1";

    /** 清理后的中文提示：不含原始堆栈/异常类名。 */
    public static final class Hint {
        public String type = TYPE_OTHER;
        public String title = "";
        public String shortLabel = "";
        public String advice = "";
        public final List<String> steps = new ArrayList<>();
        public boolean frozenLikely;

        public String stepsText() {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < steps.size(); i++) {
                if (i > 0) b.append('\n');
                b.append(i + 1).append("）").append(steps.get(i));
            }
            return b.toString();
        }
    }

    /** 单设备失败记录：类型 + 最近时间 + 次数。 */
    public static final class FailureRecord {
        public String type = TYPE_OTHER;
        public long atMs;
        public int count = 1;

        public FailureRecord() {
        }

        public FailureRecord(String type, long atMs, int count) {
            this.type = normalizeType(type);
            this.atMs = Math.max(0L, atMs);
            this.count = Math.max(1, Math.min(MAX_COUNT, count));
        }
    }

    public static String normalizeType(String raw) {
        String t = safe(raw).trim().toUpperCase(Locale.ROOT);
        if (TYPE_TIMEOUT.equals(t) || TYPE_UNREACHABLE.equals(t) || TYPE_REFUSED.equals(t)
                || TYPE_OFFLINE.equals(t) || TYPE_PROTOCOL.equals(t) || TYPE_BLOCKED.equals(t)
                || TYPE_OTHER.equals(t)) {
            return t;
        }
        if ("TIMEOUT".equals(t) || "FROZEN".equals(t)) return TYPE_TIMEOUT;
        if ("UNSUPPORTED".equals(t) || "PROTOCOL".equals(t)) return TYPE_PROTOCOL;
        if ("BLOCKED".equals(t) || "HTTP_403_BLOCKED".equals(t) || "SENDER_BLOCKED".equals(t)) return TYPE_BLOCKED;
        return TYPE_OTHER;
    }

    private static String sanitizeReason(String raw) {
        String s = safe(raw);
        if (s.length() > MAX_REASON_INPUT) s = s.substring(0, MAX_REASON_INPUT);
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\n' || c == '\r' || c == '\t') b.append(' ');
            else if (c >= 0x20) b.append(c);
        }
        return b.toString().trim();
    }

    /** 把任意异常/错误文本归类为五类失败；空/未知安全落到 OTHER。 */
    public static String classifyReason(String raw) {
        String s = sanitizeReason(raw).toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return TYPE_OTHER;
        // 0) 3.5.175：接收端屏蔽名单 403 sender_blocked 必须最优先识别，不能被 HTTP 协议分类吞掉。
        if (containsAny(s, "sender_blocked", "sender blocked", "本机已被接收端屏蔽",
                "接收端已屏蔽本机", "已屏蔽本机", "屏蔽名单")) {
            return TYPE_BLOCKED;
        }
        // 1) 协议不支持/格式或动作被拒：避免把 HTTP 404/UPnP 错误误判为超时。
        if (containsAny(s, "不支持", "不兼容", "not supported", "unsupported", "illegal mime",
                "action not implemented", "upnp", "http 404", "http 405", "http 500", "http 501",
                "status=404", "status=405", "status=500", "status=501", "未在该地址发现",
                "未发现 dlna", "缺少 mediarenderer", "该地址不是投屏")) {
            return TYPE_PROTOCOL;
        }
        // 2) 设备离线/不在发现列表。
        if (containsAny(s, "离线", "offline", "不在当前搜索列表", "未找到目标接收端",
                "未在当前搜索", "device not found", "not online")) {
            return TYPE_OFFLINE;
        }
        // 3) 超时/中断（最可能被 OEM 后台冻结）。
        if (containsAny(s, "超时", "timeout", "timed out", "未响应", "连接中断", "投屏中断",
                "已中断", "重连失败", "reconnect", "冻结", "frozen", "dead object")) {
            return TYPE_TIMEOUT;
        }
        // 4) 拒绝连接/端口不通。
        if (containsAny(s, "拒绝", "refused", "econnrefused", "端口不通", "connectexception",
                "failed to connect to", "connection refused")) {
            return TYPE_REFUSED;
        }
        // 5) 网络不可达/解析失败/套接字异常。
        if (containsAny(s, "不可达", "unreachable", "noroutetohost", "no route to host",
                "unknownhost", "enetenreach", "ehostunreach", "network is unreachable",
                "socketexception", "connection reset", "broken pipe", "portunreachable",
                "无法连接", "failed to connect", "connect failed")) {
            return TYPE_UNREACHABLE;
        }
        return TYPE_OTHER;
    }

    private static boolean containsAny(String s, String... needles) {
        for (String n : needles) {
            if (n != null && !n.isEmpty() && s.contains(n)) return true;
        }
        return false;
    }

    public static Hint hintForType(String rawType) {
        String type = normalizeType(rawType);
        Hint h = new Hint();
        h.type = type;
        if (TYPE_BLOCKED.equals(type)) {
            h.title = BLOCKED_MESSAGE;
            h.shortLabel = "本机已被接收端屏蔽";
            h.frozenLikely = false;
            h.steps.add("点亮接收端屏幕并打开「AgentOS 投屏」首页，在「最近投屏设备」区域点「屏蔽名单/管理」");
            h.steps.add("在已屏蔽列表中选择本机 IP 解除屏蔽，或点「清空屏蔽名单」");
            h.steps.add("解除后无需重启接收端，重新投屏或继续播放/切换设备续播即可恢复");
            h.steps.add("屏蔽期间接收端正在播放不会被中断；旧接收端 1.0.37 及以下无此限制提示");
        } else if (TYPE_TIMEOUT.equals(type)) {
            h.title = "连接超时，接收端可能被系统后台冻结";
            h.shortLabel = "上次连接超时";
            h.frozenLikely = true;
            h.steps.add("点亮接收端屏幕，并打开「AgentOS 投屏」回到首页");
            h.steps.add("确认手机与接收端连接在同一个 Wi-Fi");
            h.steps.add("在接收端系统设置中允许「AgentOS 投屏」后台运行、关闭省电/冻结限制（vivo/荣耀/OPPO 等机型重点检查）");
            h.steps.add("仍失败可点「切换设备续播」改用其他在线设备");
        } else if (TYPE_UNREACHABLE.equals(type)) {
            h.title = "网络不可达，接收端可能被系统冻结或 Wi-Fi 不通";
            h.shortLabel = "上次网络不可达";
            h.frozenLikely = true;
            h.steps.add("确认手机与接收端连接同一个 Wi-Fi，必要时重新连接 Wi-Fi");
            h.steps.add("点亮接收端屏幕并打开「AgentOS 投屏」，确认接收端仍在线");
            h.steps.add("在接收端系统设置中允许「AgentOS 投屏」后台运行、关闭省电/冻结限制（vivo/荣耀/OPPO 等机型重点检查）");
            h.steps.add("仍失败可点「切换设备续播」改用其他在线设备");
        } else if (TYPE_REFUSED.equals(type)) {
            h.title = "连接被拒绝，接收端端口未打开";
            h.shortLabel = "上次连接被拒绝";
            h.steps.add("点亮接收端屏幕并打开「AgentOS 投屏」，确认首页显示正在等待连接");
            h.steps.add("确认接收端仍连接同一个 Wi-Fi，IP 地址没有变化");
            h.steps.add("若接收端被系统清理或刚重启，请在设备列表重新检测连通性");
            h.steps.add("仍失败可点「切换设备续播」改用其他在线设备");
        } else if (TYPE_OFFLINE.equals(type)) {
            h.title = "接收端已离线或不在当前局域网";
            h.shortLabel = "上次设备离线";
            h.steps.add("确认接收端已开机并打开「AgentOS 投屏」");
            h.steps.add("确认接收端与手机连接同一个 Wi-Fi，信号正常");
            h.steps.add("回到设备列表重新搜索或点「检测连通性」后再试");
            h.steps.add("仍失败可点「切换设备续播」改用其他在线设备");
        } else if (TYPE_PROTOCOL.equals(type)) {
            h.title = "接收端不支持该投屏操作或媒体格式";
            h.shortLabel = "上次设备不兼容";
            h.steps.add("确认接收端为「AgentOS 投屏」较新版本，旧设备可升级后再试");
            h.steps.add("确认投屏内容为常见视频/音频/图片格式");
            h.steps.add("若设备不支持 Seek/预载等能力，可使用基础播放或改用其他设备");
            h.steps.add("仍失败可点「切换设备续播」改用其他在线设备");
        } else {
            h.title = "投屏连接失败";
            h.shortLabel = "上次连接失败";
            h.steps.add("点亮接收端屏幕并打开「AgentOS 投屏」");
            h.steps.add("确认手机与接收端连接同一个 Wi-Fi");
            h.steps.add("在接收端系统设置中允许「AgentOS 投屏」后台运行、关闭省电/冻结限制");
            h.steps.add("仍失败可点「切换设备续播」改用其他在线设备");
        }
        h.advice = buildAdvice(h);
        return h;
    }

    private static String buildAdvice(Hint h) {
        StringBuilder b = new StringBuilder();
        b.append(h.title).append("。建议：");
        for (int i = 0; i < h.steps.size(); i++) {
            if (i > 0) b.append("；");
            b.append(i + 1).append("）").append(h.steps.get(i));
        }
        b.append("。");
        return b.toString();
    }

    public static Hint hintFor(String rawReason) {
        return hintForType(classifyReason(rawReason));
    }

    public static String title(String rawReason) {
        return hintFor(rawReason).title;
    }

    public static String advice(String rawReason) {
        return hintFor(rawReason).advice;
    }

    public static String shortLabel(String rawType) {
        return hintForType(rawType).shortLabel;
    }

    public static boolean looksLikeFailure(String message) {
        String s = safe(message).trim();
        if (s.isEmpty()) return false;
        return containsAny(s.toLowerCase(Locale.ROOT), "失败", "错误", "异常", "超时", "中断",
                "不支持", "拒绝", "离线", "未找到", "未响应", "无法", "屏蔽",
                "failed", "error", "timeout", "refused", "offline", "blocked");
    }

    /** 该失败是否应归因到接收端设备（用于设备「上次失败」标记）；本地代理/低电/存储问题不污染设备标记。 */
    public static boolean isDeviceFailureReason(String rawReason) {
        String s = sanitizeReason(rawReason).toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return false;
        if (containsAny(s, "低电保护", "低电量", "代理", "局域网", "内网服务台", "原共享文件",
                "原历史记录", "历史记录已", "应用上下文", "存储", "token", "启动投屏前台服务",
                "未找到手机", "续播任务启动失败", "共享文件已不存在", "路径不允许", "格式")) {
            return false;
        }
        if (classifyReason(s) != TYPE_OTHER) return true;
        return containsAny(s, "接收端", "投屏设备", "连接失败", "投递失败", "连接中断", "socket",
                "connect", "host", "http", "upnp", "soap");
    }

    /** 供原生 toast/对话框使用的中文失败提示；普通通知没有失败语义时原样返回。 */
    public static String toastMessage(String rawMessage) {
        String s = safe(rawMessage).trim();
        if (!looksLikeFailure(s)) return s;
        // 已经是完整建议或成功文案混入“无法”等词时不重复拼接。
        if (s.contains("建议：") || s.contains("切换设备续播") && s.contains("仍失败")) return s;
        return s + "\n" + advice(s);
    }

    public static String relativeTime(long atMs, long nowMs) {
        if (atMs <= 0L) return "";
        long diff = nowMs - atMs;
        if (diff < 0L) diff = 0L;
        if (diff < 60_000L) return "刚刚";
        long min = diff / 60_000L;
        if (min < 60L) return min + " 分钟前";
        long hour = min / 60L;
        if (hour < 24L) return hour + " 小时前";
        long day = hour / 24L;
        return day + " 天前";
    }

    public static boolean isStale(FailureRecord r, long nowMs) {
        if (r == null || r.atMs <= 0L) return true;
        if (nowMs <= 0L) return true;
        // 轻微时钟偏差按刚刚处理；超过 24h 的未来时间视为异常损坏数据。
        if (r.atMs > nowMs + 24L * 60L * 60L * 1000L) return true;
        long age = Math.max(0L, nowMs - r.atMs);
        return age >= TTL_MS;
    }

    private static String suffixForType(String type) {
        String t = normalizeType(type);
        if (TYPE_TIMEOUT.equals(t)) return "可能被系统后台冻结";
        if (TYPE_UNREACHABLE.equals(t)) return "可能被系统后台冻结或网络不可达";
        if (TYPE_REFUSED.equals(t)) return "端口未监听/接收端未打开";
        if (TYPE_OFFLINE.equals(t)) return "请检查电源与 Wi-Fi";
        if (TYPE_PROTOCOL.equals(t)) return "设备可能不支持该投屏";
        if (TYPE_BLOCKED.equals(t)) return "请在接收端解除屏蔽";
        return "请稍后重试";
    }

    /** 设备列表/候选弹窗的一行标记，如「上次连接超时 · 2 分钟前 · 可能被系统后台冻结」；过期/未知返回空。 */
    public static String failureTag(FailureRecord r, long nowMs) {
        if (r == null || isStale(r, nowMs)) return "";
        String type = normalizeType(r.type);
        String rel = relativeTime(r.atMs, nowMs);
        String suffix = suffixForType(type);
        String tag = shortLabel(type) + (rel.isEmpty() ? "" : " · " + rel) + (suffix.isEmpty() ? "" : " · " + suffix);
        if (r.count > 1) tag += " · 共 " + Math.min(MAX_COUNT, r.count) + " 次";
        return tag;
    }

    public static List<String> normalizeKeys(List<String> rawKeys) {
        List<String> out = new ArrayList<>();
        if (rawKeys == null) return out;
        for (String k : rawKeys) {
            String s = safe(k).trim();
            if (s.isEmpty()) continue;
            if (s.length() > MAX_KEY_LEN) s = s.substring(0, MAX_KEY_LEN);
            if (!out.contains(s)) out.add(s);
        }
        return out;
    }

    /** 查找设备对应记录：UDN/location/控制地址任一 key 命中，取最新且未过期的一条。 */
    public static FailureRecord findForDevice(Map<String, FailureRecord> map, List<String> keys, long nowMs) {
        if (map == null || map.isEmpty()) return null;
        List<String> ks = normalizeKeys(keys);
        FailureRecord best = null;
        for (String k : ks) {
            FailureRecord r = map.get(k);
            if (r == null || isStale(r, nowMs)) continue;
            if (best == null || r.atMs > best.atMs) best = r;
        }
        return best == null ? null : copy(best);
    }

    public static String displayTagForDevice(Map<String, FailureRecord> map, List<String> keys, long nowMs) {
        return failureTag(findForDevice(map, keys, nowMs), nowMs);
    }

    /** 记录一次失败：以 keys 第一个为规范 key，清除别名 key，同类型 7 天内累加次数，否则重置为 1。 */
    public static void recordFailure(Map<String, FailureRecord> map, List<String> rawKeys, String rawReason, long nowMs) {
        if (map == null) return;
        List<String> keys = normalizeKeys(rawKeys);
        if (keys.isEmpty()) return;
        String canon = keys.get(0);
        FailureRecord old = findForDevice(map, keys, nowMs);
        String type = classifyReason(rawReason);
        int count = 1;
        if (old != null && normalizeType(old.type).equals(type) && old.count > 0) {
            count = Math.min(MAX_COUNT, old.count + 1);
        }
        for (String k : keys) map.remove(k);
        map.put(canon, new FailureRecord(type, Math.max(0L, nowMs), count));
        prune(map, nowMs);
    }

    /** 投屏成功后清除该设备的所有 key（含旧地址别名），避免旧失败标记残留。 */
    public static void clearForDevice(Map<String, FailureRecord> map, List<String> rawKeys) {
        if (map == null) return;
        for (String k : normalizeKeys(rawKeys)) map.remove(k);
    }

    /** 手动设备改 IP/端口后迁移失败记录：旧 key/别名 → 新规范 key，期间保留次数与最近时间。 */
    public static void migrateKeys(Map<String, FailureRecord> map, List<String> oldKeys, List<String> newKeys, long nowMs) {
        if (map == null) return;
        List<String> nk = normalizeKeys(newKeys);
        if (nk.isEmpty()) return;
        FailureRecord old = findForDevice(map, oldKeys, nowMs);
        clearForDevice(map, oldKeys);
        if (old != null && !isStale(old, nowMs)) {
            map.put(nk.get(0), old);
        }
        prune(map, nowMs);
    }

    public static void prune(Map<String, FailureRecord> map, long nowMs) {
        if (map == null || map.isEmpty()) return;
        List<Map.Entry<String, FailureRecord>> it = new ArrayList<>(map.entrySet());
        for (Map.Entry<String, FailureRecord> e : it) {
            if (e.getKey() == null || e.getKey().trim().isEmpty() || isStale(e.getValue(), nowMs)) {
                map.remove(e.getKey());
            }
        }
        if (map.size() <= MAX_ENTRIES) return;
        List<Map.Entry<String, FailureRecord>> list = new ArrayList<>(map.entrySet());
        Collections.sort(list, new Comparator<Map.Entry<String, FailureRecord>>() {
            @Override public int compare(Map.Entry<String, FailureRecord> a, Map.Entry<String, FailureRecord> b) {
                long aa = a.getValue() == null ? 0L : a.getValue().atMs;
                long bb = b.getValue() == null ? 0L : b.getValue().atMs;
                return aa == bb ? 0 : (aa > bb ? -1 : 1);
            }
        });
        for (int i = MAX_ENTRIES; i < list.size(); i++) map.remove(list.get(i).getKey());
    }

    public static Map<String, FailureRecord> decodeStore(String raw, long nowMs) {
        Map<String, FailureRecord> out = new LinkedHashMap<>();
        String s = safe(raw);
        if (s.trim().isEmpty()) return out;
        try {
            String[] lines = s.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
            int start = 0;
            boolean v1 = false;
            if (lines.length > 0 && STORE_VERSION.equals(lines[0].trim())) {
                v1 = true;
                start = 1;
            } else if (lines.length > 0 && lines[0].trim().matches("v\\d+")) {
                // 未知版本号：安全降级返回空，不尝试猜测解析，避免脏数据扩散。
                return out;
            }
            for (int i = start; i < lines.length && out.size() < MAX_ENTRIES * 2; i++) {
                String line = lines[i].trim();
                if (line.isEmpty()) continue;
                String key;
                String type;
                String atRaw;
                String countRaw = "1";
                if (v1) {
                    String[] p = line.split("\\|", -1);
                    if (p.length < 3) continue;
                    key = decodeKey(p[0]);
                    type = p[1];
                    atRaw = p[2];
                    if (p.length >= 4) countRaw = p[3];
                } else {
                    // 兼容早期无版本号旧格式：key|TYPE|at[|count]，key 为明文（如果本身含 | 则跳过安全降级）。
                    String[] p = line.split("\\|", -1);
                    if (p.length < 3) continue;
                    key = p[0].trim();
                    type = p[1];
                    atRaw = p[2];
                    if (p.length >= 4) countRaw = p[3];
                }
                key = safe(key).trim();
                if (key.isEmpty()) continue;
                if (key.length() > MAX_KEY_LEN) key = key.substring(0, MAX_KEY_LEN);
                long at;
                try {
                    at = Long.parseLong(safe(atRaw).trim());
                } catch (Throwable t) {
                    continue;
                }
                if (at <= 0L) continue;
                int count = 1;
                try {
                    count = Integer.parseInt(safe(countRaw).trim());
                } catch (Throwable ignored) {
                    count = 1;
                }
                if (count < 1) count = 1;
                if (count > MAX_COUNT) count = MAX_COUNT;
                FailureRecord r = new FailureRecord(type, at, count);
                if (isStale(r, nowMs)) continue;
                out.put(key, r);
            }
        } catch (Throwable ignored) {
            out.clear();
        }
        prune(out, nowMs);
        return out;
    }

    public static String encodeStore(Map<String, FailureRecord> map) {
        StringBuilder b = new StringBuilder();
        b.append(STORE_VERSION).append('\n');
        if (map == null || map.isEmpty()) return b.toString();
        List<Map.Entry<String, FailureRecord>> list = new ArrayList<>(map.entrySet());
        Collections.sort(list, new Comparator<Map.Entry<String, FailureRecord>>() {
            @Override public int compare(Map.Entry<String, FailureRecord> a, Map.Entry<String, FailureRecord> b) {
                String ka = safe(a.getKey());
                String kb = safe(b.getKey());
                return ka.compareTo(kb);
            }
        });
        for (Map.Entry<String, FailureRecord> e : list) {
            String k = safe(e.getKey()).trim();
            FailureRecord r = e.getValue();
            if (k.isEmpty() || r == null || r.atMs <= 0L) continue;
            b.append(encodeKey(k)).append('|').append(normalizeType(r.type)).append('|')
                    .append(r.atMs).append('|').append(Math.max(1, Math.min(MAX_COUNT, r.count))).append('\n');
        }
        return b.toString();
    }

    /** 把任意已存/旧格式字符串归一为当前 v1 文本；损坏/缺字段/过期条目会被清洗，供 Store 回写清理。 */
    public static String normalizeStore(String raw, long nowMs) {
        return encodeStore(decodeStore(raw, nowMs));
    }

    private static FailureRecord copy(FailureRecord r) {
        return new FailureRecord(r.type, r.atMs, r.count);
    }

    private static String encodeKey(String key) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(safe(key).getBytes(StandardCharsets.UTF_8));
    }

    private static String decodeKey(String enc) {
        try {
            byte[] b = Base64.getUrlDecoder().decode(safe(enc).trim());
            return new String(b, StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
