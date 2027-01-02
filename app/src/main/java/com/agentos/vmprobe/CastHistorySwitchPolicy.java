package com.agentos.vmprobe;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 3.5.165：投屏历史「换设备续播」纯 JVM 策略。
 *
 * <p>统一负责：历史记录能否续播的判定（共享文件存在 / 影视站媒体地址可用 / 图片拒绝）、
 * 历史位置夹取与续播语义（越界夹紧、接近结尾按 CastResumePolicy 从头播）、
 * 队列与 AutoNext 线索保留、候选在线接收端过滤/排除原设备/原设备离线提示、
 * 成功后的历史目标设备/UDN 更新，以及失败保留原历史与中文文案。
 * 不依赖 Android Framework，供 LanCastBridge / CastService / UI 与主机 harness 共用。
 */
public final class CastHistorySwitchPolicy {

    private CastHistorySwitchPolicy() {
    }

    public static final int MAX_QUEUE = 100;
    /** 安全默认发送音量：历史记录未保存音量时一律以静音/音量 0 起播。 */
    public static final int SAFE_VOLUME = 0;
    public static final String LANPORTAL_PAGE_URL = "lanportal://cast";

    /** 历史记录归一化输入（不携带任何 token/敏感头）。 */
    public static final class HistoryItem {
        public String id = "";
        public String source = "";
        public String title = "";
        public String path = "";
        public String pageUrl = "";
        public String mediaUrl = "";
        public String mediaKind = "";
        public String mediaUa = "";
        public String deviceName = "";
        public String deviceIp = "";
        public String udn = "";
        public String kind = "";
        public long positionMs;
        public long mediaDurationMs;
        public ArrayList<String> queue = new ArrayList<>();
        public int playlistIndex = -1;
        public String playMode = "seq";
        public boolean exists;
        public boolean autoNextEnabled = true;
        public boolean pageHasNext;
        public String result = "";
        public String reason = "";
        public long endAt;

        public HistoryItem copy() {
            HistoryItem h = new HistoryItem();
            h.id = id;
            h.source = source;
            h.title = title;
            h.path = path;
            h.pageUrl = pageUrl;
            h.mediaUrl = mediaUrl;
            h.mediaKind = mediaKind;
            h.mediaUa = mediaUa;
            h.deviceName = deviceName;
            h.deviceIp = deviceIp;
            h.udn = udn;
            h.kind = kind;
            h.positionMs = positionMs;
            h.mediaDurationMs = mediaDurationMs;
            h.queue = queue == null ? new ArrayList<>() : new ArrayList<>(queue);
            h.playlistIndex = playlistIndex;
            h.playMode = playMode;
            h.exists = exists;
            h.autoNextEnabled = autoNextEnabled;
            h.pageHasNext = pageHasNext;
            h.result = result;
            h.reason = reason;
            h.endAt = endAt;
            return h;
        }
    }

    /** 续播计划：直接投屏（共享文件）或代理投屏（影视站）统一字段。 */
    public static final class ResumePlan {
        public boolean eligible;
        public String ineligibleReason = "";
        public String histId = "";
        public String source = "";
        public String title = "";
        public String path = "";
        public String pageUrl = "";
        public String mediaUrl = "";
        public String mediaKind = "";
        public String mediaUa = "";
        public String deviceName = "";
        public String deviceIp = "";
        public String udn = "";
        public String kind = "";
        public long posMs;
        public long durMs;
        public long resumeMs;
        public boolean resumeAdjusted;
        public String resumeNote = "";
        public ArrayList<String> queue = new ArrayList<>();
        public int playlistIndex = -1;
        public String playMode = "seq";
        public String nextRel = "";
        public String nextTitle = "";
        public boolean autoNextEnabled = true;
        public boolean pageHasNext;
        public boolean direct;
        /** 历史续播始终以播放态起播；暂停态仅适用于 3.5.163 中断上下文。 */
        public boolean paused;
        /** 3.5.165：历史没有音量记录时使用安全默认：静音/音量 0。 */
        public int volume = SAFE_VOLUME;
        public boolean volumeKnown = true;
        public boolean muted = true;

        public String targetState() {
            return paused ? "PAUSED_PLAYBACK" : "PLAYING";
        }

        public String label() {
            return safe(title).isEmpty() ? safe(path) : safe(title);
        }
    }

    /** 候选筛选结果：包含原设备在线/离线判断与中文说明。 */
    public static final class CandidateResult {
        public List<CastDeviceSwitchPolicy.Candidate> candidates = new ArrayList<>();
        public boolean originalOnline;
        public boolean originalOffline;
        public String originalLabel = "";
        public String originalNote = "";
        public String message = "";

        public boolean hasCandidates() {
            return candidates != null && !candidates.isEmpty();
        }
    }

    public static boolean isHttpUrl(String url) {
        String u = safe(url).trim().toLowerCase(Locale.ROOT);
        return u.startsWith("http://") || u.startsWith("https://");
    }

    public static String normalizeKind(String kind, String path) {
        String k = safe(kind).trim().toLowerCase(Locale.ROOT);
        if ("audio".equals(k) || "video".equals(k) || "image".equals(k)) return k;
        String p = safe(path).trim().toLowerCase(Locale.ROOT);
        int q = p.indexOf('?');
        if (q >= 0) p = p.substring(0, q);
        int dot = p.lastIndexOf('.');
        String ext = dot >= 0 ? p.substring(dot + 1) : "";
        if ("mp3".equals(ext) || "m4a".equals(ext) || "flac".equals(ext) || "wav".equals(ext)
                || "aac".equals(ext) || "ogg".equals(ext) || "opus".equals(ext) || "wma".equals(ext)) {
            return "audio";
        }
        if ("jpg".equals(ext) || "jpeg".equals(ext) || "png".equals(ext) || "webp".equals(ext)
                || "gif".equals(ext) || "bmp".equals(ext)) {
            return "image";
        }
        return "video";
    }

    public static String normalizePlayMode(String mode) {
        String m = safe(mode).trim().toLowerCase(Locale.ROOT);
        if ("seq".equals(m) || "list".equals(m) || "one".equals(m) || "shuffle".equals(m)) return m;
        return "seq";
    }

    /** 按 URL 推断代理媒体类型（与 CastMediaProxy.kindForUrl 同口径，纯 JVM 版本）。 */
    public static String inferMediaKind(String mediaKind, String mediaUrl) {
        String k = safe(mediaKind).trim().toLowerCase(Locale.ROOT);
        if ("hls".equals(k) || "mp4".equals(k) || "dash".equals(k) || "flv".equals(k) || "mkv".equals(k)) {
            return k;
        }
        String u = safe(mediaUrl).toLowerCase(Locale.ROOT);
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        int h = u.indexOf('#');
        if (h >= 0) u = u.substring(0, h);
        if (u.endsWith(".m3u8") || u.endsWith(".m3u") || u.contains("/index.m3u8")) return "hls";
        if (u.endsWith(".mpd")) return "dash";
        if (u.endsWith(".mp4") || u.endsWith(".m4v")) return "mp4";
        if (u.endsWith(".flv")) return "flv";
        if (u.endsWith(".mkv")) return "mkv";
        return "";
    }

    /** 越界夹紧：非负、不超过 24h、按时长预留 1s 缓冲；之后再交给 isResumeable 判断是否值得续播。 */
    public static long clampResumeMs(String kind, long positionMs, long durationMs) {
        if ("image".equals(normalizeKind(kind, ""))) return 0L;
        long p = Math.max(0L, positionMs);
        if (p > CastResumePolicy.MAX_START_MS) p = CastResumePolicy.MAX_START_MS;
        if (durationMs > 0L) p = CastResumePolicy.clampToDuration(p, durationMs);
        return p;
    }

    /** 续播位置与中文说明：合法进度保留；越界/接近结尾/过短/图片按既有策略从头播并返回原因。 */
    public static long resolveResumeMs(String kind, long positionMs, long durationMs, List<String> noteOut) {
        String k = normalizeKind(kind, "");
        long raw = Math.max(0L, positionMs);
        if ("image".equals(k)) {
            addNote(noteOut, "图片记录不支持投屏续播");
            return 0L;
        }
        long clamped = clampResumeMs(k, raw, durationMs);
        if (raw > 0L && CastResumePolicy.isResumeable(k, clamped, durationMs)) {
            return clamped;
        }
        if (raw <= 0L) return 0L;
        if (raw > CastResumePolicy.MAX_START_MS) {
            addNote(noteOut, "历史进度超出上限，已从头播放");
        } else if (durationMs > 0L && raw >= durationMs) {
            addNote(noteOut, "历史进度超出媒体时长，已从头播放");
        } else if (durationMs > 0L && raw > (long) (durationMs * CastResumePolicy.MAX_RATIO)) {
            addNote(noteOut, "历史进度接近结尾，已从头播放");
        } else if (raw < CastResumePolicy.MIN_RESUME_MS) {
            addNote(noteOut, "历史进度较短，已从头播放");
        } else if (durationMs > 0L && durationMs < CastResumePolicy.MIN_DURATION_MS) {
            addNote(noteOut, "媒体时长较短，已从头播放");
        } else {
            addNote(noteOut, "当前进度不适合断点续播，已从头播放");
        }
        return 0L;
    }

    private static void addNote(List<String> out, String s) {
        if (out == null) return;
        if (s != null && !s.isEmpty()) out.add(s);
    }

    /** 历史记录是否可进入「换设备续播」（不依赖候选设备）。 */
    public static boolean isSwitchable(HistoryItem h, boolean shareExists) {
        return plan(h, shareExists, true).eligible;
    }

    /**
     * 历史记录 → 续播计划。共享文件要求 path 非空且存在；影视站要求 pageUrl + mediaUrl 均可用；
     * 图片记录不可续播；队列截断最多 100 项，保留 playMode/下标并计算 nextRel 供预载；
     * 音量/静音采用安全默认（volume=0、volumeKnown=true、muted=true）。
     */
    public static ResumePlan plan(HistoryItem in, boolean shareExists, boolean globalAutoNext) {
        ResumePlan p = new ResumePlan();
        if (in == null) {
            p.ineligibleReason = "投屏历史记录不存在或已删除";
            return p;
        }
        HistoryItem h = in.copy();
        p.histId = safe(h.id);
        p.source = safe(h.source);
        p.title = safe(h.title);
        p.path = safe(h.path);
        p.pageUrl = safe(h.pageUrl);
        p.mediaUrl = safe(h.mediaUrl);
        p.mediaUa = safe(h.mediaUa);
        p.deviceName = safe(h.deviceName);
        p.deviceIp = safe(h.deviceIp);
        p.udn = safe(h.udn);
        p.kind = normalizeKind(h.kind, h.path);
        p.kind = normalizeKind(p.kind, p.mediaUrl);
        p.posMs = Math.max(0L, h.positionMs);
        p.durMs = Math.max(0L, h.mediaDurationMs);
        p.paused = false;
        p.volume = SAFE_VOLUME;
        p.volumeKnown = true;
        p.muted = true;

        if ("image".equals(p.kind)) {
            p.ineligibleReason = "图片记录不支持投屏续播";
            return p;
        }
        boolean lanportal = "lanportal".equals(p.source);
        if (lanportal) {
            if (p.path.trim().isEmpty()) {
                p.ineligibleReason = "历史记录缺少共享文件路径，无法换设备续播";
                return p;
            }
            if (!shareExists) {
                p.ineligibleReason = "共享文件已不存在（可能已被删除或移动），无法换设备续播";
                return p;
            }
            p.direct = true;
            p.pageUrl = LANPORTAL_PAGE_URL;
            p.mediaUrl = "";
            p.mediaKind = "";
            p.mediaUa = "";
            p.title = p.title.isEmpty() ? p.path : p.title;
        } else {
            if (!isHttpUrl(p.pageUrl)) {
                p.ineligibleReason = "历史记录缺少可用页面地址，无法换设备续播";
                return p;
            }
            if (!isHttpUrl(p.mediaUrl)) {
                p.ineligibleReason = "该历史记录缺少媒体地址，无法换设备续播，请打开页面后重新投屏";
                return p;
            }
            p.direct = false;
            p.mediaKind = inferMediaKind(h.mediaKind, p.mediaUrl);
            p.title = p.title.isEmpty() ? p.path : p.title;
        }

        List<String> notes = new ArrayList<>();
        p.resumeMs = resolveResumeMs(p.kind, p.posMs, p.durMs, notes);
        p.resumeNote = notes.isEmpty() ? "" : notes.get(0);
        p.resumeAdjusted = p.posMs > 0L && p.resumeMs != p.posMs;
        if (p.resumeNote.isEmpty() && p.resumeAdjusted) p.resumeNote = "历史进度已按媒体时长调整";

        p.playMode = normalizePlayMode(h.playMode);
        p.queue = new ArrayList<>();
        if (h.queue != null) {
            for (String one : h.queue) {
                String q = safe(one).trim().replace('\\', '/');
                while (q.startsWith("/")) q = q.substring(1);
                if (!q.isEmpty() && q.length() <= 400 && p.queue.size() < MAX_QUEUE) p.queue.add(q);
            }
        }
        if (!p.queue.isEmpty()) {
            String cur = p.path.replace('\\', '/').trim();
            while (cur.startsWith("/")) cur = cur.substring(1);
            int found = p.queue.indexOf(cur);
            if (found >= 0) p.playlistIndex = found;
            else if (h.playlistIndex >= 0 && h.playlistIndex < p.queue.size()) p.playlistIndex = h.playlistIndex;
            else p.playlistIndex = -1;
        } else {
            p.playlistIndex = -1;
            p.queue = new ArrayList<>();
        }
        p.nextRel = "";
        if (p.playlistIndex >= 0 && p.playlistIndex < p.queue.size()) {
            int ni = CastQueuePolicy.nextIndexFor(p.queue, p.playlistIndex, p.playMode, "");
            if (ni >= 0 && ni < p.queue.size()) {
                String nr = p.queue.get(ni);
                if (!nr.equals(p.queue.get(p.playlistIndex))) p.nextRel = nr;
            }
        }
        p.nextTitle = p.nextRel.isEmpty() ? "" : CastQueuePolicy.baseName(p.nextRel);
        p.autoNextEnabled = globalAutoNext && h.autoNextEnabled;
        p.pageHasNext = h.pageHasNext || !p.nextRel.isEmpty();
        p.eligible = true;
        return p;
    }

    /** 原设备标签：名称优先，其次 UDN/IP。 */
    public static String originalLabel(String deviceName, String udn, String ip) {
        String n = safe(deviceName).trim();
        if (!n.isEmpty()) return n;
        String u = safe(udn).trim();
        if (!u.isEmpty()) return u;
        return safe(ip).trim();
    }

    /**
     * 历史续播候选：仅在线、排除原设备、手动设备同池、别名优先名称、稳定排序。
     * 原设备在线但被排除时给出「已排除原设备」说明；原设备不在在线列表（离线/未发现）时明确提示「当前离线，不可选」；
     * 无其他候选时返回中文原因（含原设备离线说明）。
     */
    public static CandidateResult candidates(List<CastDeviceSwitchPolicy.Candidate> all,
                                              String origUdn, String origIp, String origName) {
        CandidateResult r = new CandidateResult();
        String ou = safe(origUdn).trim();
        String oi = safe(origIp).trim();
        String on = safe(origName).trim();
        r.originalLabel = originalLabel(on, ou, oi);
        boolean hasOrig = !ou.isEmpty() || !oi.isEmpty() || !on.isEmpty();
        boolean seenOnline = false;
        boolean seenOffline = false;
        List<CastDeviceSwitchPolicy.Candidate> pre = new ArrayList<>();
        if (all != null) {
            for (CastDeviceSwitchPolicy.Candidate c : all) {
                if (c == null) continue;
                boolean same = CastDeviceSwitchPolicy.isSameDevice(c.udn, c.ip, ou, oi);
                if (!same && ou.isEmpty() && oi.isEmpty() && !on.isEmpty()
                        && on.equalsIgnoreCase(safe(c.name).trim())) {
                    same = true;
                }
                if (same) {
                    if (c.online) seenOnline = true;
                    else seenOffline = true;
                    continue;
                }
                pre.add(c);
            }
        }
        r.candidates = CastDeviceSwitchPolicy.rankCandidates(pre, ou, oi);
        r.originalOnline = seenOnline;
        r.originalOffline = hasOrig && !seenOnline;
        if (!hasOrig) {
            r.originalNote = "请选择其他在线接收端";
        } else if (r.originalOffline) {
            r.originalNote = "原设备 " + r.originalLabel + " 当前离线，不可选";
        } else {
            r.originalNote = "已排除原设备 " + r.originalLabel + "，请选择其他在线接收端";
        }
        if (!r.hasCandidates()) {
            String base = CastDeviceSwitchPolicy.noCandidatesMessage();
            if (r.originalOffline && hasOrig) {
                r.message = base + "（原设备 " + r.originalLabel + " 当前离线，不可选）";
            } else if (r.originalOnline && hasOrig) {
                r.message = base + "（原设备 " + r.originalLabel + " 在线但已排除）";
            } else {
                r.message = base;
            }
        } else {
            r.message = "";
        }
        return r;
    }

    /** 成功更新历史目标设备/UDN/进度；失败（success=false）严格返回原历史副本，不修改任何字段。 */
    public static HistoryItem historyAfterSwitch(boolean success, HistoryItem original,
                                                 String deviceName, String deviceIp, String deviceUdn,
                                                 long resumeMs, long nowMs) {
        if (original == null) return null;
        HistoryItem out = original.copy();
        if (!success) return out;
        out.deviceName = safe(deviceName);
        out.deviceIp = safe(deviceIp);
        out.udn = safe(deviceUdn);
        out.positionMs = Math.max(0L, resumeMs);
        out.result = "playing";
        out.reason = "";
        out.endAt = Math.max(0L, nowMs);
        out.exists = original.exists;
        return out;
    }

    public static boolean historyChanged(HistoryItem before, HistoryItem after) {
        if (before == null || after == null) return before != after;
        return !safe(before.deviceName).equals(safe(after.deviceName))
                || !safe(before.deviceIp).equals(safe(after.deviceIp))
                || !safe(before.udn).equals(safe(after.udn))
                || before.positionMs != after.positionMs
                || !safe(before.result).equals(safe(after.result));
    }

    public static String successMessage(String deviceName, boolean seekDegraded) {
        if (!seekDegraded) return CastDeviceSwitchPolicy.successMessage(deviceName, false, false);
        return "已切换到 " + safe(deviceName).trim() + " 继续播放（起始进度未能同步，已从头播放）";
    }

    public static String failureMessage(String deviceName, String reason) {
        String n = safe(deviceName).trim();
        String r = safe(reason).trim();
        if (r.isEmpty()) r = "接收端未响应";
        String base = "切换到 " + (n.isEmpty() ? "新接收端" : n) + " 续播失败：" + r + "；原历史记录已保留，可重试";
        if (CastFailureHintPolicy.TYPE_BLOCKED.equals(CastFailureHintPolicy.classifyReason(r))) {
            return base + "。" + CastFailureHintPolicy.BLOCKED_MESSAGE;
        }
        return base;
    }

    public static String noCandidatesMessage(CandidateResult r) {
        if (r != null && !safe(r.message).isEmpty()) return r.message;
        return CastDeviceSwitchPolicy.noCandidatesMessage();
    }

    public static String seekDegradeNote() {
        return "起始进度未能同步，已从头播放";
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
