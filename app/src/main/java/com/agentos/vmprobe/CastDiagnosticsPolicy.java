package com.agentos.vmprobe;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 3.5.174：投屏诊断报告纯 JVM 生成策略。
 *
 * <p>只接收已经整理好的投屏状态/历史/设备/失败记录等数据模型，输出稳定格式的中文报告；
 * 不依赖 Android Framework，便于主机 harness 覆盖各状态组合、脱敏与截断。严格脱敏：
 * 不输出 token/密码、完整播放 URL 或查询参数、绝对/敏感文件路径、SSID/位置/IMEI；
 * 所有自由文本字段先清洗控制字符与换行，再做敏感值替换；列表与总长度都有上限。
 */
public final class CastDiagnosticsPolicy {

    private CastDiagnosticsPolicy() {
    }

    public static final int MAX_REPORT_CHARS = 12000;
    public static final int MAX_HISTORY = 10;
    public static final int MAX_DEVICES = 32;
    public static final int MAX_FAILURES = 16;
    public static final int MAX_FIELD = 240;

    private static final Pattern URL_RE = Pattern.compile("(?i)\\b[a-z][a-z0-9+.-]*://[^\\s，。；、）)]+");
    private static final Pattern QUERY_RE = Pattern.compile("\\?[^\\s#]*=[^\\s#]*");
    private static final Pattern AUTH_HEADER_RE = Pattern.compile(
            "(?i)\\b(authorization)\\s*[:：]\\s*(?:(?:Bearer|Basic)\\s+)?([^\\s,;，。]+)");
    private static final Pattern AUTH_RE = Pattern.compile("(?i)\\b(Bearer|Basic)\\s+[A-Za-z0-9._~+/=\\-]+");
    private static final Pattern KV_COLON_RE = Pattern.compile(
            "(?i)\\b(access_token|refresh_token|token|password|passwd|pwd|pass|secret|authorization|auth|cookie|sid|sessionid|session|apikey|api_key|signature|sig|key)\\s*[:：]\\s*([^\\s,;，。]+)");
    private static final Pattern KV_EQ_RE = Pattern.compile(
            "(?i)\\b(access_token|refresh_token|token|password|passwd|pwd|pass|secret|authorization|auth|cookie|sid|sessionid|session|apikey|api_key|signature|sig|key)\\s*=\\s*([^&\\s;，,。]+)");
    private static final Pattern CN_KV_RE = Pattern.compile("(密码|口令|令牌|密钥)\\s*([:：=])\\s*([^\\s,;，。]+)");

    public static final class Status {
        public boolean active;
        public boolean paused;
        public String state = "";
        public String stateLabel = "";
        public String deviceName = "";
        public String deviceIp = "";
        public String title = "";
        public long posMs;
        public long durMs;
        public int volume = -1;
        public boolean volumeKnown;
        public boolean muted;
        public int queueCount;
        public boolean nextPrefetched;
        public String nextTitle = "";
        public String nextRel = "";
        public boolean autoNextActive;
        public boolean sleepActive;
        public boolean sleepEndOfItem;
        public String sleepMode = "";
        public String sleepStatusText = "";
        public long sleepRemainMs;
        public long sleepDeadlineMs;
        public int sleepMinutes;
        public String lastError = "";
    }

    public static final class LastEnd {
        public boolean present;
        public String reason = "";
        public String title = "";
        public String path = "";
        public long atMs;
    }

    public static final class Interrupted {
        public boolean present;
        public String title = "";
        public String deviceName = "";
        public String deviceIp = "";
        public String reason = "";
        public long posMs;
        public long durMs;
        public long atMs;
        public boolean paused;
    }

    public static final class HistoryItem {
        public long atMs;
        public String kind = "";
        public String result = "";
        public String device = "";
        public String title = "";
        public String path = "";
        public long posMs;
        public long durMs;
    }

    public static final class DeviceItem {
        public String name = "";
        public String alias = "";
        public String ip = "";
        public String failureTag = "";
        public boolean online;
        public int latencyMs = -1;
        public boolean favorite;
        public boolean manual;
        public boolean lastUsed;
        public long lastUsedAt;
    }

    public static final class FailureItem {
        public String device = "";
        public String type = "";
        public long atMs;
        public int count = 1;
    }

    public static final class PrefsInfo {
        /** ok / unsupported / unavailable */
        public String state = "unavailable";
        public String text = "";
    }

    public static final class Input {
        public long nowMs;
        public String appVersion = "";
        public String appVersionCode = "";
        public String deviceModel = "";
        public String androidVersion = "";
        public int androidApi;
        public String lanIp = "";
        public Status status = new Status();
        public LastEnd lastEnd = new LastEnd();
        public Interrupted interrupted = new Interrupted();
        public List<HistoryItem> history = new ArrayList<>();
        public List<DeviceItem> devices = new ArrayList<>();
        public List<FailureItem> failures = new ArrayList<>();
        public PrefsInfo prefs = new PrefsInfo();
        public List<String> recentSenders = new ArrayList<>();
        public String recentSendersNote = "";
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    /** 清洗控制字符/换行并做敏感信息替换，保持单行文本可安全写入报告。 */
    public static String sanitizeText(String raw) {
        String s = safe(raw);
        StringBuilder b = new StringBuilder(Math.min(s.length(), 4096));
        boolean lastSpace = false;
        for (int i = 0; i < s.length() && b.length() < 8000; i++) {
            char c = s.charAt(i);
            boolean ctl = c == '\r' || c == '\n' || c == '\t' || c == '\u2028' || c == '\u2029'
                    || c < 0x20 || (c >= 0x7f && c <= 0x9f)
                    || (c >= 0x200e && c <= 0x200f) || (c >= 0x202a && c <= 0x202e)
                    || (c >= 0x2066 && c <= 0x2069);
            if (ctl) {
                if (!lastSpace && b.length() > 0) {
                    b.append(' ');
                    lastSpace = true;
                }
                continue;
            }
            if (c == ' ' || c == '\u3000') {
                if (lastSpace || b.length() == 0) continue;
                b.append(' ');
                lastSpace = true;
                continue;
            }
            b.append(c);
            lastSpace = false;
        }
        String out = b.toString().trim();
        out = URL_RE.matcher(out).replaceAll("[URL已脱敏]");
        out = QUERY_RE.matcher(out).replaceAll("?[查询串已脱敏]");
        out = AUTH_HEADER_RE.matcher(out).replaceAll("$1: ***");
        out = AUTH_RE.matcher(out).replaceAll("$1 ***");
        out = KV_COLON_RE.matcher(out).replaceAll("$1: ***");
        out = KV_EQ_RE.matcher(out).replaceAll("$1=***");
        out = CN_KV_RE.matcher(out).replaceAll("$1$2***");
        return out;
    }

    /** 截断字符串并追加省略号；不会切在代理对中间。 */
    public static String truncate(String s, int max) {
        String v = safe(s);
        if (max <= 0) return "";
        if (v.length() <= max) return v;
        if (max == 1) return "…";
        int end = max - 1;
        if (end > 0 && Character.isHighSurrogate(v.charAt(end - 1))) end--;
        return v.substring(0, end) + "…";
    }

    private static String txt(String raw, int max) {
        return truncate(sanitizeText(raw), max);
    }

    /**
     * 只保留文件名或浅层相对路径：绝对路径/盘符/.. 路径退回文件名；去掉查询串与片段；
     * 统一用 / 分隔并限制层级，避免输出用户私有完整路径或 URL。
     */
    public static String sanitizePath(String raw) {
        String s = sanitizeText(raw);
        if (s.isEmpty()) return "";
        int cut = s.length();
        int q = s.indexOf('?');
        if (q >= 0 && q < cut) cut = q;
        int h = s.indexOf('#');
        if (h >= 0 && h < cut) cut = h;
        s = s.substring(0, cut).replace('\\', '/').trim();
        while (s.startsWith("./")) s = s.substring(2);
        boolean unsafe = s.startsWith("/") || s.startsWith("~") || s.contains("..")
                || s.contains(":") || s.startsWith("content/") || s.startsWith("file/");
        if (unsafe) {
            int idx = s.lastIndexOf('/');
            String base = idx >= 0 ? s.substring(idx + 1) : s;
            base = base.trim();
            return truncate(base, 80);
        }
        String[] parts = s.split("/+");
        List<String> keep = new ArrayList<>();
        for (String p : parts) {
            String t = p.trim();
            if (t.isEmpty() || ".".equals(t)) continue;
            keep.add(t);
        }
        if (keep.isEmpty()) return "";
        int from = Math.max(0, keep.size() - 3);
        StringBuilder b = new StringBuilder();
        for (int i = from; i < keep.size(); i++) {
            if (b.length() > 0) b.append('/');
            b.append(keep.get(i));
        }
        return truncate(b.toString(), 120);
    }

    public static String formatTime(long ms) {
        if (ms <= 0) return "未知";
        try {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(ms));
        } catch (Throwable t) {
            return "未知";
        }
    }

    public static String formatDuration(long ms) {
        if (ms <= 0) return "00:00";
        long sec = Math.min(ms / 1000L, 359999L);
        long h = sec / 3600L;
        long m = (sec % 3600L) / 60L;
        long s = sec % 60L;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.US, "%02d:%02d", m, s);
    }

    /** 合法下载文件名：agentos-cast-diagnostic-YYYYMMDD-HHmmss.txt。 */
    public static String reportFileName(long nowMs) {
        long ts = nowMs > 0 ? nowMs : System.currentTimeMillis();
        String stamp;
        try {
            stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date(ts));
        } catch (Throwable t) {
            stamp = "00000000-000000";
        }
        return "agentos-cast-diagnostic-" + stamp + ".txt";
    }

    public static String failureTypeLabel(String rawType) {
        String t = CastFailureHintPolicy.normalizeType(rawType);
        if (CastFailureHintPolicy.TYPE_TIMEOUT.equals(t)) return "连接超时/疑似 OEM 后台冻结";
        if (CastFailureHintPolicy.TYPE_UNREACHABLE.equals(t)) return "网络不可达/接收端可能被冻结";
        if (CastFailureHintPolicy.TYPE_REFUSED.equals(t)) return "连接被拒绝/端口未打开";
        if (CastFailureHintPolicy.TYPE_OFFLINE.equals(t)) return "设备离线/不在局域网";
        if (CastFailureHintPolicy.TYPE_PROTOCOL.equals(t)) return "协议或媒体格式不支持";
        if (CastFailureHintPolicy.TYPE_BLOCKED.equals(t)) return "已被接收端屏蔽本机";
        return "其他/未知失败";
    }

    public static String historyResultLabel(String raw) {
        String r = safe(raw).trim().toLowerCase(Locale.ROOT);
        if ("playing".equals(r) || "in_progress".equals(r) || "active".equals(r)) return "投屏中";
        if ("completed".equals(r) || "complete".equals(r) || "page_gone".equals(r)) return "已完成";
        if ("failed".equals(r) || "start_failed".equals(r) || "fail".equals(r)) return "失败";
        if ("interrupted".equals(r) || "interrupt".equals(r)) return "已中断";
        if ("low_battery".equals(r) || "lowbattery".equals(r)) return "低电量停止";
        return "已停止";
    }

    public static String kindLabel(String raw) {
        String k = safe(raw).trim().toLowerCase(Locale.ROOT);
        if (k.isEmpty()) return "未知类型";
        if ("video".equals(k) || "videos".equals(k) || "movie".equals(k)) return "视频";
        if ("audio".equals(k) || "music".equals(k)) return "音频";
        if ("image".equals(k) || "picture".equals(k) || "photo".equals(k)) return "图片";
        if ("share".equals(k) || "file".equals(k) || "direct".equals(k)) return "文件投屏";
        return txt(k, 16);
    }

    private static String stateLabel(Status st) {
        String label = txt(st == null ? "" : st.stateLabel, 40);
        if (!label.isEmpty()) return label;
        String s = safe(st == null ? "" : st.state).trim().toUpperCase(Locale.ROOT);
        if ("PLAYING".equals(s)) return "正在播放";
        if ("PAUSED_PLAYBACK".equals(s) || "PAUSED".equals(s)) return "已暂停";
        if ("STOPPED".equals(s)) return "已停止";
        if ("TRANSITIONING".equals(s) || "BUFFERING".equals(s)) return "缓冲/切换中";
        if (s.isEmpty()) return "未知";
        return txt(s, 40);
    }

    private static String boolText(boolean v) {
        return v ? "是" : "否";
    }

    private static int sizeOf(List<?> list) {
        return list == null ? 0 : list.size();
    }

    private static void line(StringBuilder sb, String label, String value) {
        sb.append(label).append('：').append(safe(value)).append('\n');
    }

    /** 生成完整脱敏中文诊断报告（纯函数，不访问网络/磁盘/Android API）。 */
    public static String build(Input input) {
        final long now = input == null || input.nowMs <= 0 ? System.currentTimeMillis() : input.nowMs;
        final Input in = input == null ? new Input() : input;
        final Status st = in.status == null ? new Status() : in.status;
        final LastEnd le = in.lastEnd == null ? new LastEnd() : in.lastEnd;
        final Interrupted ic = in.interrupted == null ? new Interrupted() : in.interrupted;
        final PrefsInfo pr = in.prefs == null ? new PrefsInfo() : in.prefs;

        StringBuilder sb = new StringBuilder(4096);
        sb.append("===== AgentOS 投屏诊断报告 =====\n");
        line(sb, "生成时间", formatTime(now));
        line(sb, "App 版本", txt(in.appVersion, 32) + " (" + txt(in.appVersionCode, 16) + ")");
        line(sb, "设备型号", txt(in.deviceModel, 80).isEmpty() ? "未知" : txt(in.deviceModel, 80));
        line(sb, "Android", txt(in.androidVersion, 32) + " (API " + in.androidApi + ")");
        line(sb, "局域网 IP", txt(in.lanIp, 64).isEmpty() ? "未知" : txt(in.lanIp, 64));
        sb.append("脱敏说明：仅包含投屏状态与配置；不包含 token、密码、完整 URL/查询串、SSID、定位或设备识别码。\n");

        sb.append("\n----- 当前投屏状态 -----\n");
        line(sb, "运行状态", "active=" + st.active + " · paused=" + st.paused
                + " · state=" + txt(st.state, 40));
        line(sb, "状态说明", st.active ? stateLabel(st) : "未在投屏");
        String dev = txt(st.deviceName, 80);
        String dip = txt(st.deviceIp, 48);
        String devLine = !dev.isEmpty() ? (dip.isEmpty() ? dev : dev + "（" + dip + "）")
                : (dip.isEmpty() ? "无" : dip);
        line(sb, "接收端", st.active ? devLine : "无");
        line(sb, "标题", st.active ? (txt(st.title, 120).isEmpty() ? "(无标题)" : txt(st.title, 120)) : "无");
        line(sb, "播放位置", st.active
                ? formatDuration(st.posMs) + " / " + (st.durMs > 0 ? formatDuration(st.durMs) : "未知时长")
                : "无");
        line(sb, "音量", st.active && st.volumeKnown ? (Math.max(0, Math.min(100, st.volume)) + " / 100") : "未知");
        line(sb, "静音", boolText(st.muted));
        line(sb, "队列数", Math.max(0, st.queueCount) + " 项");
        String nextLine = st.nextPrefetched ? "是" : "否";
        if (st.nextPrefetched) {
            String nt = txt(st.nextTitle, 80);
            String nr = sanitizePath(st.nextRel);
            String extra = nt.isEmpty() && nr.isEmpty() ? "" : "（" + (nt.isEmpty() ? "未命名" : nt)
                    + (nr.isEmpty() ? "" : " · " + nr) + "）";
            nextLine += extra;
        }
        line(sb, "下一项预载", nextLine);
        line(sb, "自动连播（AutoNext）", st.autoNextActive ? "开启" : "关闭");
        String sleepLine = "未设置";
        if (st.active && st.sleepActive) {
            boolean eoi = st.sleepEndOfItem || CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(safe(st.sleepMode).trim());
            if (eoi) {
                sleepLine = "本集播完停止（EOI）";
                String sst = txt(st.sleepStatusText, 80);
                if (!sst.isEmpty()) sleepLine += " · " + sst;
            } else {
                long rem = st.sleepRemainMs > 0 ? st.sleepRemainMs
                        : (st.sleepDeadlineMs > 0 ? Math.max(0L, st.sleepDeadlineMs - now) : 0L);
                sleepLine = "时长定时 · 剩余 " + formatDuration(rem);
                if (st.sleepDeadlineMs > 0) sleepLine += "（截止 " + formatTime(st.sleepDeadlineMs) + "）";
                if (st.sleepMinutes > 0) sleepLine += " · 设定 " + st.sleepMinutes + " 分钟";
                String sst = txt(st.sleepStatusText, 80);
                if (!sst.isEmpty() && !sleepLine.contains(sst)) sleepLine += " · " + sst;
            }
        } else if (st.active && st.sleepEndOfItem) {
            sleepLine = "本集播完停止（EOI）";
        }
        line(sb, "睡眠定时", sleepLine);
        if (!safe(st.lastError).trim().isEmpty()) {
            line(sb, "最近错误摘要", txt(st.lastError, 120));
        }

        sb.append("\n----- 最近结束原因与失败分类 -----\n");
        if (!le.present) {
            sb.append("记录：无\n");
        } else {
            sb.append("记录：有\n");
            line(sb, "时间", formatTime(le.atMs));
            String reason = txt(le.reason, 100);
            line(sb, "原因", reason.isEmpty() ? "未知" : reason);
            String type = CastFailureHintPolicy.classifyReason(le.reason);
            CastFailureHintPolicy.Hint hint = CastFailureHintPolicy.hintForType(type);
            String cls = failureTypeLabel(type);
            if (hint != null && hint.frozenLikely) cls += "（OEM 后台冻结可能性高）";
            line(sb, "失败分类", cls);
            line(sb, "标题", txt(le.title, 100).isEmpty() ? "无" : txt(le.title, 100));
            line(sb, "路径", sanitizePath(le.path).isEmpty() ? "无" : sanitizePath(le.path));
        }

        sb.append("\n----- 中断续播上下文 -----\n");
        if (!ic.present) {
            sb.append("存在：否\n");
        } else {
            sb.append("存在：是\n");
            line(sb, "时间", formatTime(ic.atMs));
            String iname = txt(ic.deviceName, 80);
            String iip = txt(ic.deviceIp, 48);
            String idev = !iname.isEmpty() ? (iip.isEmpty() ? iname : iname + "（" + iip + "）")
                    : (iip.isEmpty() ? "未知设备" : iip);
            line(sb, "原设备", idev);
            line(sb, "标题", txt(ic.title, 100).isEmpty() ? "(无标题)" : txt(ic.title, 100));
            long idur = ic.durMs > 0 ? ic.durMs : 0L;
            line(sb, "位置", formatDuration(ic.posMs) + " / " + (idur > 0 ? formatDuration(idur) : "未知时长"));
            line(sb, "暂停状态", ic.paused ? "已暂停" : "记录为播放中");
            String ireason = txt(ic.reason, 100);
            if (!ireason.isEmpty()) {
                line(sb, "原因分类", failureTypeLabel(CastFailureHintPolicy.classifyReason(ic.reason)));
            }
            sb.append("说明：仅记录续播位置与原设备，不包含 token/播放 URL。\n");
        }

        sb.append("\n----- 最近投屏历史摘要（最多 10 条）-----\n");
        List<HistoryItem> hist = in.history == null ? Collections.<HistoryItem>emptyList() : in.history;
        int histTotal = 0;
        int histShown = 0;
        for (HistoryItem h : hist) {
            if (h == null) continue;
            histTotal++;
            if (histShown >= MAX_HISTORY) continue;
            histShown++;
            StringBuilder row = new StringBuilder();
            row.append(histShown).append(". ").append(formatTime(h.atMs))
                    .append(" · 类型：").append(kindLabel(h.kind))
                    .append(" · 结果：").append(historyResultLabel(h.result))
                    .append(" · 设备：").append(txt(h.device, 80).isEmpty() ? "未知设备" : txt(h.device, 80));
            String title = txt(h.title, 80);
            if (!title.isEmpty()) row.append(" · 标题：").append(title);
            long hd = h.durMs > 0 ? h.durMs : 0L;
            row.append(" · 位置：").append(formatDuration(h.posMs))
                    .append(hd > 0 ? (" / " + formatDuration(hd)) : "");
            String p = sanitizePath(h.path);
            if (!p.isEmpty()) row.append(" · 路径：").append(p);
            sb.append(row).append('\n');
        }
        if (histTotal == 0) sb.append("(暂无投屏历史记录)\n");
        if (histTotal > MAX_HISTORY) {
            sb.append("（仅显示最近 ").append(MAX_HISTORY).append(" 条，共 ").append(histTotal).append(" 条）\n");
        }

        sb.append("\n----- 投屏设备列表（最近一次搜索/缓存）-----\n");
        List<DeviceItem> devs = in.devices == null ? Collections.<DeviceItem>emptyList() : in.devices;
        int devShown = 0;
        int devTotal = 0;
        for (DeviceItem d : devs) {
            if (d == null) continue;
            devTotal++;
            if (devShown >= MAX_DEVICES) continue;
            devShown++;
            String name = txt(d.name, 60);
            String alias = txt(d.alias, 40);
            String label = alias.isEmpty() ? (name.isEmpty() ? "未知设备" : name)
                    : (name.isEmpty() || alias.equals(name) ? alias : alias + "（原名 " + name + "）");
            StringBuilder row = new StringBuilder();
            row.append(devShown).append(". ").append(label)
                    .append(" · ").append(d.online ? "在线" : "离线")
                    .append(" · 延迟：").append(d.latencyMs >= 0 ? (d.latencyMs + " ms") : "未知")
                    .append(" · 收藏：").append(boolText(d.favorite))
                    .append(" · 手动：").append(boolText(d.manual))
                    .append(" · 上次使用：").append(boolText(d.lastUsed));
            if (d.lastUsed && d.lastUsedAt > 0) row.append("（").append(formatTime(d.lastUsedAt)).append("）");
            String ft = txt(d.failureTag, 100);
            row.append(" · 失败标记：").append(ft.isEmpty() ? "无" : ft);
            String ip = txt(d.ip, 48);
            if (!ip.isEmpty()) row.append(" · IP：").append(ip);
            sb.append(row).append('\n');
        }
        if (devTotal == 0) sb.append("(暂无设备缓存；请先打开投屏设备列表搜索)\n");
        if (devTotal > MAX_DEVICES) {
            sb.append("（共 ").append(devTotal).append(" 台，仅显示前 ").append(MAX_DEVICES).append(" 台）\n");
        }

        sb.append("\n----- 最近失败设备记录（7 天内）-----\n");
        List<FailureItem> fails = new ArrayList<>();
        if (in.failures != null) {
            for (FailureItem f : in.failures) if (f != null) fails.add(f);
        }
        Collections.sort(fails, new Comparator<FailureItem>() {
            @Override public int compare(FailureItem a, FailureItem b) {
                return Long.compare(b.atMs, a.atMs);
            }
        });
        if (fails.isEmpty()) {
            sb.append("(无失败设备记录)\n");
        } else {
            int shown = 0;
            for (FailureItem f : fails) {
                if (shown >= MAX_FAILURES) break;
                shown++;
                String dname = txt(f.device, 80);
                sb.append(shown).append(". 设备：").append(dname.isEmpty() ? "未知设备" : dname)
                        .append(" · 分类：").append(failureTypeLabel(f.type))
                        .append(" · 次数：").append(Math.max(1, Math.min(999, f.count))).append(" 次")
                        .append(" · 最近：").append(formatTime(f.atMs)).append('\n');
            }
            if (fails.size() > MAX_FAILURES) {
                sb.append("（共 ").append(fails.size()).append(" 条，仅显示最近 ").append(MAX_FAILURES).append(" 条）\n");
            }
        }

        sb.append("\n----- 接收端画面与字幕设置（player-prefs，1.0.36+）-----\n");
        String ps = safe(pr.state).trim().toLowerCase(Locale.ROOT);
        if ("ok".equals(ps)) {
            sb.append("状态：已读取\n");
            line(sb, "详情", txt(pr.text, 200).isEmpty() ? "（无详情）" : txt(pr.text, 200));
        } else if ("unsupported".equals(ps)) {
            sb.append("状态：旧接收端不支持（可升级接收端 1.0.36+）\n");
            line(sb, "详情", txt(pr.text, 200).isEmpty()
                    ? CastReceiverPrefsPolicy.OLD_RECEIVER_HINT : txt(pr.text, 200));
        } else {
            sb.append("状态：未读取或不可用\n");
            line(sb, "详情", txt(pr.text, 200).isEmpty()
                    ? "当前无活动视频投屏或接收端不可达" : txt(pr.text, 200));
        }

        sb.append("\n----- 最近投屏来源记录（接收端）-----\n");
        List<String> senders = in.recentSenders == null ? Collections.<String>emptyList() : in.recentSenders;
        int sShown = 0;
        if (senders.isEmpty()) {
            String note = txt(in.recentSendersNote, 240);
            sb.append(note.isEmpty() ? "(暂未读取到接收端最近来源记录)\n" : note + "\n");
        } else {
            for (String s : senders) {
                if (sShown >= 8) break;
                String v = txt(s, 160);
                if (v.isEmpty()) continue;
                sShown++;
                sb.append(sShown).append(". ").append(v).append('\n');
            }
            if (senders.size() > 8) sb.append("（仅显示前 8 条）\n");
        }

        sb.append("\n----- 提醒与已知 OEM 后台冻结说明 -----\n");
        sb.append("- 本报告仅包含脱敏后的投屏状态与配置，不包含 token、密码、完整 URL/查询串、Wi-Fi SSID、定位或设备识别码。\n");
        sb.append("- 接收端在 vivo / 荣耀 / OPPO / 小米等系统上可能被后台冻结导致超时或中断；请在接收端系统设置中允许后台运行、关闭省电限制，并保持接收端首页在前台。\n");
        sb.append("- 若出现「连接超时/网络不可达」，先点亮接收端屏幕并打开 AgentOS 投屏，再回到本 App 刷新设备列表或点「切换设备续播」。\n");
        sb.append("- 接收端 1.0.36+ 支持远程画面比例/字幕大小/字幕背景；旧接收端请到电视端调整。\n");
        sb.append("- 历史摘要只保留时间/类型/设备/结果/位置与相对路径，不输出完整播放 URL 或查询参数。\n");
        sb.append("===== END =====\n");

        String out = sb.toString();
        if (out.length() > MAX_REPORT_CHARS) {
            String suffix = "\n…（报告过长已截断，原始 " + out.length() + " 字符）\n===== END =====\n";
            int keep = MAX_REPORT_CHARS - suffix.length();
            if (keep < 0) keep = 0;
            if (keep > 0 && keep < out.length() && Character.isHighSurrogate(out.charAt(keep - 1))) keep--;
            out = out.substring(0, keep) + suffix;
            if (out.length() > MAX_REPORT_CHARS) out = out.substring(0, MAX_REPORT_CHARS);
        }
        return out;
    }
}
