package com.agentos.vmprobe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 3.5.170: pure-JVM contract for controlling the receiver's picture aspect and
 * subtitle style from LanPortal through the LAN-only vendor endpoint
 * `http://&lt;receiver&gt;:49152/__agentos/player-prefs`.
 */
public final class CastReceiverPrefsPolicy {
    private CastReceiverPrefsPolicy() {}

    public static final String PATH = "/__agentos/player-prefs";
    public static final int PORT = 49152;
    public static final int API_VERSION = 1;
    public static final String OLD_RECEIVER_HINT = "接收端 1.0.36+ 支持，请在电视端调整";
    public static final String NO_VIDEO_SESSION = "当前没有进行中的视频投屏，无法调节接收端画面与字幕";
    public static final String CONNECT_FAILED = "无法连接接收端设置服务，请确认电视端在线或升级到 1.0.36+";
    public static final String BAD_RESPONSE = "接收端返回的数据异常，请稍后重试";
    /** 3.5.176: old receivers (1.0.36-1.0.38) support aspect/subtitles but not playbackSpeed. */
    public static final String OLD_SPEED_HINT = "接收端 1.0.39+ 支持播放速度，请在电视端调整";
    public static final String SPEED_DEFAULT = "1.0x";

    public static final String FIELD_ASPECT = "videoAspect";
    public static final String FIELD_SIZE = "subtitleSize";
    public static final String FIELD_BG = "subtitleBackground";
    public static final String FIELD_SPEED = "playbackSpeed";

    public static final String[] ASPECTS = {"FIT", "FILL", "ZOOM", "FIXED_16_9", "FIXED_4_3"};
    public static final String[] SIZES = {"SMALL", "STANDARD", "LARGE", "EXTRA_LARGE"};
    public static final String[] SPEEDS = {"0.5x", "0.75x", "1.0x", "1.25x", "1.5x", "2.0x"};

    public static final class State {
        public boolean ok;
        public boolean supported;
        public boolean needsUpgrade;
        public String version = "";
        public int apiVersion = 0;
        public String videoAspect = "FIT";
        public String videoAspectLabel = "适应";
        public String subtitleSize = "STANDARD";
        public String subtitleSizeLabel = "标准";
        public boolean subtitleBackground = true;
        public String subtitleBackgroundLabel = "开";
        public boolean speedSupported;
        public boolean speedNeedsUpgrade;
        public String playbackSpeed = SPEED_DEFAULT;
        public String playbackSpeedLabel = SPEED_DEFAULT;
        public String error = "";
        public String message = "";

        public State copy() {
            State s = new State();
            s.ok = ok;
            s.supported = supported;
            s.needsUpgrade = needsUpgrade;
            s.version = version;
            s.apiVersion = apiVersion;
            s.videoAspect = videoAspect;
            s.videoAspectLabel = videoAspectLabel;
            s.subtitleSize = subtitleSize;
            s.subtitleSizeLabel = subtitleSizeLabel;
            s.subtitleBackground = subtitleBackground;
            s.subtitleBackgroundLabel = subtitleBackgroundLabel;
            s.speedSupported = speedSupported;
            s.speedNeedsUpgrade = speedNeedsUpgrade;
            s.playbackSpeed = playbackSpeed;
            s.playbackSpeedLabel = playbackSpeedLabel;
            s.error = error;
            s.message = message;
            return s;
        }
    }

    public static final class SelectionState {
        public String videoAspect = "FIT";
        public String subtitleSize = "STANDARD";
        public boolean subtitleBackground = true;
        public String playbackSpeed = SPEED_DEFAULT;
        public String pendingField = "";
        public String pendingValue = "";
        public boolean busy;
        public String message = "";
        public String error = "";

        public SelectionState copy() {
            SelectionState s = new SelectionState();
            s.videoAspect = videoAspect;
            s.subtitleSize = subtitleSize;
            s.subtitleBackground = subtitleBackground;
            s.playbackSpeed = playbackSpeed;
            s.pendingField = pendingField;
            s.pendingValue = pendingValue;
            s.busy = busy;
            s.message = message;
            s.error = error;
            return s;
        }
    }

    public static State unsupported(String version) {
        State s = new State();
        s.ok = true;
        s.supported = false;
        s.needsUpgrade = true;
        s.version = version == null ? "" : version;
        s.message = OLD_RECEIVER_HINT;
        s.error = "";
        return s;
    }

    public static State failure(int ignored, String error) {
        State s = new State();
        s.ok = false;
        s.supported = false;
        s.needsUpgrade = false;
        s.error = error == null || error.trim().isEmpty() ? "接收端设置操作失败，请稍后重试" : error.trim();
        return s;
    }

    public static String buildUrl(String host) {
        String h = sanitizeHost(host);
        if (h.isEmpty()) return "";
        if (h.contains(":") && !h.startsWith("[")) h = "[" + h + "]";
        return "http://" + h + ":" + PORT + PATH;
    }

    public static String sanitizeHost(String raw) {
        if (raw == null) return "";
        String h = raw.trim();
        if (h.isEmpty() || h.length() > 128) return "";
        if (h.startsWith("http://")) h = h.substring(7);
        if (h.startsWith("https://")) h = h.substring(8);
        int slash = h.indexOf('/');
        if (slash >= 0) h = h.substring(0, slash);
        int q = h.indexOf('?');
        if (q >= 0) h = h.substring(0, q);
        int hash = h.indexOf('#');
        if (hash >= 0) h = h.substring(0, hash);
        if (h.startsWith("[")) {
            int end = h.indexOf(']');
            if (end > 1) h = h.substring(1, end);
        } else {
            int colon = h.indexOf(':');
            if (colon > 0 && h.indexOf(':') == h.lastIndexOf(':')) h = h.substring(0, colon);
        }
        for (int i = 0; i < h.length(); i++) {
            char c = h.charAt(i);
            boolean ok = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || c == '.' || c == '-' || c == ':' || c == '_';
            if (!ok) return "";
        }
        return h;
    }

    public static boolean isVideoCast(boolean active, String mime, String kind) {
        if (!active) return false;
        String m = mime == null ? "" : mime.trim().toLowerCase(Locale.ROOT);
        String k = kind == null ? "" : kind.trim().toLowerCase(Locale.ROOT);
        if (m.startsWith("image/") || "image".equals(k) || "audio".equals(k) || m.startsWith("audio/")) return false;
        return "video".equals(k) || m.startsWith("video/");
    }

    public static String normalizeField(String raw) {
        if (raw == null) return "";
        String key = raw.trim().toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
        if ("videoaspect".equals(key) || "aspect".equals(key) || "ratio".equals(key) || "pictureaspect".equals(key)) {
            return FIELD_ASPECT;
        }
        if ("subtitlesize".equals(key) || "size".equals(key) || "subtitlescale".equals(key)) return FIELD_SIZE;
        if ("subtitlebackground".equals(key) || "subtitlebg".equals(key) || "background".equals(key) || "bg".equals(key)) {
            return FIELD_BG;
        }
        if ("playbackspeed".equals(key) || "speed".equals(key) || "rate".equals(key) || "playbackspeedx".equals(key)) {
            return FIELD_SPEED;
        }
        return "";
    }

    public static String normalizeAspect(String raw) {
        if (raw == null || raw.length() > 64) return "";
        String t = raw.trim().toUpperCase(Locale.ROOT);
        switch (t) {
            case "FIT": case "FIT_CENTER": case "适应": case "适应屏幕": return "FIT";
            case "FILL": case "STRETCH": case "铺满": return "FILL";
            case "ZOOM": case "CROP": case "裁剪": case "裁切铺满": return "ZOOM";
            case "FIXED_16_9": case "16_9": case "16:9": case "16/9": case "169": case "16比9": return "FIXED_16_9";
            case "FIXED_4_3": case "4_3": case "4:3": case "4/3": case "43": case "4比3": return "FIXED_4_3";
            default: return "";
        }
    }

    public static String normalizeSize(String raw) {
        if (raw == null || raw.length() > 64) return "";
        String t = raw.trim().toUpperCase(Locale.ROOT);
        switch (t) {
            case "SMALL": case "S": case "小": case "小号": case "较小": return "SMALL";
            case "STANDARD": case "NORMAL": case "DEFAULT": case "M": case "MEDIUM":
            case "标准": case "默认": case "中": case "中号": return "STANDARD";
            case "LARGE": case "L": case "大": case "大号": case "较大": return "LARGE";
            case "EXTRA_LARGE": case "EXTRA-LARGE": case "EXTRA LARGE": case "XLARGE": case "XL":
            case "特大": case "特大号": case "超大": case "超大号": return "EXTRA_LARGE";
            default: return "";
        }
    }

    public static String normalizeBackground(String raw) {
        if (raw == null || raw.length() > 64) return "";
        String t = raw.trim().toUpperCase(Locale.ROOT);
        switch (t) {
            case "ON": case "TRUE": case "1": case "YES": case "ENABLE": case "ENABLED":
            case "开": case "开启": case "打开": case "有": return "on";
            case "OFF": case "FALSE": case "0": case "NO": case "DISABLE": case "DISABLED":
            case "关": case "关闭": case "无": return "off";
            default: return "";
        }
    }

    public static String aspectLabel(String canonical) {
        switch (canonical == null ? "" : canonical.toUpperCase(Locale.ROOT)) {
            case "FILL": return "铺满";
            case "ZOOM": return "裁剪";
            case "FIXED_16_9": return "16:9";
            case "FIXED_4_3": return "4:3";
            default: return "适应";
        }
    }

    public static String sizeLabel(String canonical) {
        switch (canonical == null ? "" : canonical.toUpperCase(Locale.ROOT)) {
            case "SMALL": return "小";
            case "LARGE": return "大";
            case "EXTRA_LARGE": return "特大";
            default: return "标准";
        }
    }

    public static String backgroundLabel(boolean enabled) {
        return enabled ? "开" : "关";
    }

    /** 3.5.176: canonicalizes receiver playback speed to one of SPEEDS; empty when invalid. */
    public static String normalizeSpeed(String raw) {
        if (raw == null || raw.length() > 64) return "";
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c < 0x20 || c == 0x7f) return "";
        }
        String t = raw.trim().toLowerCase(Locale.ROOT);
        if (t.endsWith("倍速")) t = t.substring(0, t.length() - 2).trim();
        else if (t.endsWith("倍")) t = t.substring(0, t.length() - 1).trim();
        if (t.endsWith("x")) t = t.substring(0, t.length() - 1).trim();
        if (t.isEmpty()) return "";
        double v;
        try {
            v = Double.parseDouble(t);
        } catch (Throwable ignored) {
            return "";
        }
        if (Double.isNaN(v) || Double.isInfinite(v)) return "";
        double[] allowed = {0.5, 0.75, 1.0, 1.25, 1.5, 2.0};
        for (int i = 0; i < allowed.length; i++) {
            if (Math.abs(v - allowed[i]) < 0.001) return SPEEDS[i];
        }
        return "";
    }

    private static String speedValueText(Object raw) {
        if (raw instanceof String) return (String) raw;
        if (raw instanceof Number) return Double.toString(((Number) raw).doubleValue());
        return "";
    }

    public static String speedLabel(String canonical) {
        String s = normalizeSpeed(canonical);
        return s.isEmpty() ? SPEED_DEFAULT : s;
    }

    /** Validates a UI submit and returns the canonical form body, or null on invalid input. */
    public static String postBody(String fieldRaw, String valueRaw) {
        String field = normalizeField(fieldRaw);
        if (field.isEmpty()) return null;
        String value;
        if (FIELD_ASPECT.equals(field)) {
            value = normalizeAspect(valueRaw);
        } else if (FIELD_SIZE.equals(field)) {
            value = normalizeSize(valueRaw);
        } else if (FIELD_SPEED.equals(field)) {
            value = normalizeSpeed(valueRaw);
        } else {
            value = normalizeBackground(valueRaw);
        }
        if (value.isEmpty()) return null;
        return field + "=" + value;
    }

    public static String messageFor(String fieldRaw, State state) {
        String field = normalizeField(fieldRaw);
        if (state == null) return "已更新接收端设置";
        if (FIELD_ASPECT.equals(field)) return "已更新接收端画面比例：" + state.videoAspectLabel;
        if (FIELD_SIZE.equals(field)) return "已更新接收端字幕大小：" + state.subtitleSizeLabel;
        if (FIELD_BG.equals(field)) return "已更新接收端字幕背景：" + state.subtitleBackgroundLabel;
        if (FIELD_SPEED.equals(field)) return "已更新接收端播放速度：" + speedLabel(state.playbackSpeed);
        return "已更新接收端设置";
    }

    /**
     * Parses a GET/POST JSON response. Missing/corrupt capability metadata
     * degrades safely to the upgrade hint instead of falsely reporting support;
     * corrupt individual values fall back to the defaults (适应 / 标准 / 开).
     */
    public static State parseStateJson(String json) {
        State out = new State();
        if (json == null || json.trim().isEmpty() || json.length() > 16384) {
            out.ok = false;
            out.supported = false;
            out.needsUpgrade = true;
            out.error = BAD_RESPONSE;
            out.message = OLD_RECEIVER_HINT;
            return out;
        }
        Map<String, Object> map;
        try {
            Object parsed = new MiniJson(json.trim()).parseDocument();
            if (!(parsed instanceof Map)) throw new IllegalArgumentException("not object");
            @SuppressWarnings("unchecked")
            Map<String, Object> m = (Map<String, Object>) parsed;
            map = m;
        } catch (Throwable t) {
            out.ok = false;
            out.supported = false;
            out.needsUpgrade = true;
            out.error = BAD_RESPONSE;
            out.message = OLD_RECEIVER_HINT;
            return out;
        }
        out.version = str(map.get("version"));
        Object av = map.get("apiVersion");
        if (av instanceof Number) out.apiVersion = ((Number) av).intValue();
        out.error = str(map.get("error"));
        out.message = str(map.get("message"));
        Object okVal = map.get("ok");
        if (!(okVal instanceof Boolean) || !((Boolean) okVal)) {
            out.ok = false;
            out.supported = false;
            if (out.error.isEmpty()) out.error = "接收端设置返回失败";
            return out;
        }
        out.ok = true;
        List<String> caps = new ArrayList<>();
        Object capObj = map.get("capabilities");
        if (capObj instanceof List) {
            for (Object o : (List<?>) capObj) {
                if (o instanceof String) caps.add((String) o);
            }
        }
        boolean allCaps = caps.contains(FIELD_ASPECT) && caps.contains(FIELD_SIZE) && caps.contains(FIELD_BG);
        if (out.apiVersion < API_VERSION || !allCaps) {
            out.supported = false;
            out.needsUpgrade = true;
            out.message = OLD_RECEIVER_HINT;
            out.error = "";
            return out;
        }
        out.supported = true;
        out.needsUpgrade = false;
        String aspect = normalizeAspect(str(map.get("videoAspect")));
        out.videoAspect = aspect.isEmpty() ? "FIT" : aspect;
        String size = normalizeSize(str(map.get("subtitleSize")));
        out.subtitleSize = size.isEmpty() ? "STANDARD" : size;
        Object bg = map.get("subtitleBackground");
        if (bg instanceof Boolean) {
            out.subtitleBackground = (Boolean) bg;
        } else {
            String nb = normalizeBackground(str(bg));
            out.subtitleBackground = !"off".equals(nb);
        }
        String al = str(map.get("videoAspectLabel"));
        out.videoAspectLabel = al.isEmpty() ? aspectLabel(out.videoAspect) : al;
        String sl = str(map.get("subtitleSizeLabel"));
        out.subtitleSizeLabel = sl.isEmpty() ? sizeLabel(out.subtitleSize) : sl;
        String bl = str(map.get("subtitleBackgroundLabel"));
        out.subtitleBackgroundLabel = bl.isEmpty() ? backgroundLabel(out.subtitleBackground) : bl;
        // 3.5.176: playbackSpeed requires BOTH the capability and a valid value; old
        // 1.0.36-1.0.38 receivers return aspect/subtitle caps only and degrade safely.
        boolean hasSpeedCap = caps.contains(FIELD_SPEED);
        String speed = normalizeSpeed(speedValueText(map.get("playbackSpeed")));
        out.speedSupported = hasSpeedCap && !speed.isEmpty();
        out.speedNeedsUpgrade = !out.speedSupported;
        out.playbackSpeed = out.speedSupported ? speed : SPEED_DEFAULT;
        out.playbackSpeedLabel = out.playbackSpeed;
        if (out.message.isEmpty()) out.message = "";
        return out;
    }

    public static SelectionState fromState(State server) {
        SelectionState s = new SelectionState();
        if (server != null && server.supported) {
            s.videoAspect = server.videoAspect;
            s.subtitleSize = server.subtitleSize;
            s.subtitleBackground = server.subtitleBackground;
            if (server.speedSupported) s.playbackSpeed = speedLabel(server.playbackSpeed);
        }
        return s;
    }

    /** User picked a new value;' keeps it pending for the debounce timer without confirming it. */
    public static SelectionState onSelect(SelectionState current, String fieldRaw, String valueRaw) {
        SelectionState s = current == null ? new SelectionState() : current.copy();
        String field = normalizeField(fieldRaw);
        String value;
        if (FIELD_ASPECT.equals(field)) value = normalizeAspect(valueRaw);
        else if (FIELD_SIZE.equals(field)) value = normalizeSize(valueRaw);
        else if (FIELD_BG.equals(field)) value = normalizeBackground(valueRaw);
        else if (FIELD_SPEED.equals(field)) value = normalizeSpeed(valueRaw);
        else value = "";
        if (field.isEmpty() || value.isEmpty()) {
            s.error = "参数不合法";
            return s;
        }
        s.pendingField = field;
        s.pendingValue = value;
        s.busy = false;
        s.error = "";
        s.message = "正在应用…";
        return s;
    }

    public static SelectionState beginSubmit(SelectionState current) {
        SelectionState s = current == null ? new SelectionState() : current.copy();
        if (s.pendingField.isEmpty()) return s;
        s.busy = true;
        s.error = "";
        s.message = "正在应用…";
        return s;
    }

    /** Successful POST: commit the server state in place of pending values. */
    public static SelectionState onSubmitSuccess(SelectionState current, State server) {
        SelectionState s = current == null ? new SelectionState() : current.copy();
        String field = s.pendingField;
        s.pendingField = "";
        s.pendingValue = "";
        s.busy = false;
        if (server != null && server.supported) {
            s.videoAspect = server.videoAspect;
            s.subtitleSize = server.subtitleSize;
            s.subtitleBackground = server.subtitleBackground;
            if (server.speedSupported) s.playbackSpeed = speedLabel(server.playbackSpeed);
        }
        s.error = "";
        s.message = messageFor(field, server);
        return s;
    }

    /** Failed POST: rollback to last confirmed values and surface a Chinese error. */
    public static SelectionState onSubmitFailure(SelectionState current, String error) {
        SelectionState s = current == null ? new SelectionState() : current.copy();
        s.pendingField = "";
        s.pendingValue = "";
        s.busy = false;
        s.message = "";
        s.error = error == null || error.trim().isEmpty() ? "设置失败，已恢复原值" : error.trim();
        return s;
    }

    /** Poll refresh must never overwrite a local pending/busy selection. */
    public static SelectionState mergePolled(SelectionState current, State server) {
        SelectionState s = current == null ? new SelectionState() : current.copy();
        if (s.busy || !s.pendingField.isEmpty()) return s;
        if (server != null && server.supported) {
            s.videoAspect = server.videoAspect;
            s.subtitleSize = server.subtitleSize;
            s.subtitleBackground = server.subtitleBackground;
            if (server.speedSupported) s.playbackSpeed = speedLabel(server.playbackSpeed);
            s.error = "";
        }
        return s;
    }

    /** 3.5.176: cycles 1.0x -> 1.25x -> 1.5x -> 2.0x -> 0.5x -> 0.75x -> 1.0x; invalid -> 1.25x. */
    public static String nextSpeed(String current) {
        String c = normalizeSpeed(current);
        if (c.isEmpty()) return SPEEDS[3];
        for (int i = 0; i < SPEEDS.length; i++) {
            if (SPEEDS[i].equals(c)) return SPEEDS[(i + 1) % SPEEDS.length];
        }
        return SPEEDS[3];
    }

    /** 3.5.172: cycles one step through the receiver aspect modes' (unknown -> FIT first). */
    public static String nextAspect(String current) {
        String c = normalizeAspect(current);
        if (c.isEmpty()) return ASPECTS[0];
        for (int i = 0; i < ASPECTS.length; i++) {
            if (ASPECTS[i].equals(c)) return ASPECTS[(i + 1) % ASPECTS.length];
        }
        return ASPECTS[0];
    }

    /** 3.5.172: cycles one step through the receiver subtitle sizes. */
    public static String nextSize(String current) {
        String c = normalizeSize(current);
        if (c.isEmpty()) return SIZES[1];
        for (int i = 0; i < SIZES.length; i++) {
            if (SIZES[i].equals(c)) return SIZES[(i + 1) % SIZES.length];
        }
        return SIZES[1];
    }

    /** 3.5.172: flips subtitle background on/off. */
    public static boolean nextBackground(boolean current) {
        return !current;
    }

    /** 3.5.172: compact status used by the native mini bar / cast card. */
    public static String nativeStatusLine(State state) {
        if (state == null) return "正在读取接收端设置…";
        if (!state.supported) return OLD_RECEIVER_HINT;
        return "画面：" + aspectLabel(state.videoAspect)
                + " · 字幕：" + sizeLabel(state.subtitleSize)
                + " · 背景：" + backgroundLabel(state.subtitleBackground)
                + (state.speedSupported ? " · 速度：" + speedLabel(state.playbackSpeed) : " · 速度：需 1.0.39+");
    }

    /** 3.5.172: dialog subtitle/hint; old or unreachable receivers always show the upgrade fallback. */
    public static String nativeHint(State state) {
        if (state == null) return "正在读取接收端设置…";
        if (state.supported) {
            String v = state.version == null ? "" : state.version.trim();
            String base = "接收端 " + (v.isEmpty() ? "1.0.36+" : v);
            if (state.speedSupported) return base + " · 可远程调节画面、字幕与播放速度";
            return base + " · 可远程调节画面与字幕；" + OLD_SPEED_HINT;
        }
        if (state.needsUpgrade) return OLD_RECEIVER_HINT;
        if (state.error != null && !state.error.trim().isEmpty()) return state.error.trim();
        return OLD_RECEIVER_HINT;
    }

    /** 3.5.172: native button labels reflect the confirmed receiver state. */
    public static String nativeAspectButton(State state) {
        return "画面比例：" + aspectLabel(state == null ? "FIT" : state.videoAspect);
    }

    public static String nativeSizeButton(State state) {
        return "字幕大小：" + sizeLabel(state == null ? "STANDARD" : state.subtitleSize);
    }

    public static String nativeBackgroundButton(State state) {
        return "字幕背景：" + backgroundLabel(state == null || state.subtitleBackground);
    }

    /** 3.5.176: speed button label (confirmed value or default when unsupported). */
    public static String nativeSpeedButton(State state) {
        return "播放速度：" + (state != null && state.speedSupported ? speedLabel(state.playbackSpeed) : SPEED_DEFAULT);
    }

    /** 3.5.176: old/unreachable-receiver hint shown below the disabled speed button; empty when supported. */
    public static String nativeSpeedHint(State state) {
        if (state == null) return "";
        return state.speedSupported ? "" : OLD_SPEED_HINT;
    }

    private static String str(Object o) {
        return o instanceof String ? (String) o : "";
    }

    /** Tiny flat JSON parser supporting string/bool/number/array/object; no external deps. */
    private static final class MiniJson {
        private final String s;
        private int i = 0;

        MiniJson(String s) { this.s = s; }

        Object parseDocument() {
            Object v = parseValue();
            skipWs();
            if (i != s.length()) throw new IllegalArgumentException("trailing");
            return v;
        }

        private Object parseValue() {
            skipWs();
            if (i >= s.length()) throw new IllegalArgumentException("eof");
            char c = s.charAt(i);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i)) { i += 4; return null; }
            if (c == '-' || (c >= '0' && c <= '9')) return parseNumber();
            throw new IllegalArgumentException("bad value");
        }

        private Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> m = new LinkedHashMap<>();
            skipWs();
            if (peek() == '}') { i++; return m; }
            while (true) {
                skipWs();
                String k = parseString();
                skipWs();
                expect(':');
                Object v = parseValue();
                m.put(k, v);
                skipWs();
                char c = peek();
                if (c == ',') { i++; continue; }
                if (c == '}') { i++; return m; }
                throw new IllegalArgumentException("bad object");
            }
        }

        private List<Object> parseArray() {
            expect('[');
            List<Object> list = new ArrayList<>();
            skipWs();
            if (peek() == ']') { i++; return list; }
            while (true) {
                list.add(parseValue());
                skipWs();
                char c = peek();
                if (c == ',') { i++; continue; }
                if (c == ']') { i++; return list; }
                throw new IllegalArgumentException("bad array");
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (i >= s.length()) throw new IllegalArgumentException("escape");
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (i + 4 > s.length()) throw new IllegalArgumentException("u");
                            try {
                                sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            } catch (NumberFormatException ex) {
                                throw new IllegalArgumentException("u");
                            }
                            i += 4;
                            break;
                        default: throw new IllegalArgumentException("escape");
                    }
                } else if (c < ' ') {
                    throw new IllegalArgumentException("control");
                } else {
                    sb.append(c);
                }
                if (sb.length() > 512) throw new IllegalArgumentException("long");
            }
            throw new IllegalArgumentException("eof string");
        }

        private Number parseNumber() {
            int start = i;
            if (peek() == '-') i++;
            while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            if (i < s.length() && s.charAt(i) == '.') {
                i++;
                while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            }
            if (i < s.length() && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) {
                i++;
                if (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) i++;
                while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            }
            String num = s.substring(start, i);
            if (num.isEmpty() || "-".equals(num)) throw new IllegalArgumentException("number");
            try {
                if (num.contains(".") || num.contains("e") || num.contains("E")) return Double.parseDouble(num);
                return Long.parseLong(num);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("number");
            }
        }

        private void skipWs() {
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') i++;
                else break;
            }
        }

        private char peek() { return i < s.length() ? s.charAt(i) : '\0'; }

        private void expect(char c) {
            if (peek() != c) throw new IllegalArgumentException("expect " + c);
            i++;
        }
    }
}