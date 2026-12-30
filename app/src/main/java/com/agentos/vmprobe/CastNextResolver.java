package com.agentos.vmprobe;

import java.net.URL;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 3.5.141：maccms 播放页下一集线索 / 后台续投页面解析。
 *
 * <p>纯 JVM 实现（不依赖 Android Framework），便于在主机 harness 中直接复用同一套解析/归一化/
 * 直链判定逻辑，避免镜像与生产代码漂移。负责：
 * <ul>
 *   <li>把相对/协议相对下一集链接按当前页面基址归一化为绝对 URL；</li>
 *   <li>从后台抓取的 maccms 页面 HTML 中提取 {@code player_aaaa} / {@code MacPlayer} /
 *       通用 hls/mp4 配置里的直链与下一集线索；</li>
 *   <li>判定地址是否为可直接投屏的直链（m3u8/mp4/flv/mkv/mpd/dash），排除解析页 / 同集循环。</li>
 * </ul>
 */
public final class CastNextResolver {

    private CastNextResolver() {}

    /** 解析结果。 */
    public static final class Result {
        /** 可直接投屏的媒体直链（可能为空）。 */
        public String mediaUrl = "";
        /** 页面里携带的下一集线索页面 URL（可能为空）。 */
        public String nextPageUrl = "";
        /** 未拿到直链时的分类：parser-only / no-direct / no-next / invalid。 */
        public String reason = "";

        public boolean isOk() { return mediaUrl != null && !mediaUrl.isEmpty(); }
    }

    private static final Pattern DIRECT_EXT = Pattern.compile(
            "\\.(m3u8|m3u|mp4|flv|mkv|mpd|dash)(?:[?#]|$)", Pattern.CASE_INSENSITIVE);

    /** 是否为可直接交给接收端播放的媒体直链。 */
    public static boolean isCastableDirect(String url) {
        if (url == null) return false;
        String low = url.trim().toLowerCase(Locale.US);
        if (!low.startsWith("http://") && !low.startsWith("https://")) return false;
        if (low.contains(".php") || low.contains("/player/") || low.contains("/parse/")
                || low.contains("player_aaaa")) {
            return false;
        }
        return DIRECT_EXT.matcher(low).find();
    }

    /** 把 {@code ref} 相对/绝对链接按 {@code base} 归一化为绝对 URL；非法时返回空串。 */
    public static String resolveRelative(String base, String ref) {
        if (ref == null) return "";
        String r = ref.trim();
        if (r.isEmpty()) return "";
        try {
            if (base == null || base.trim().isEmpty()) {
                if (r.startsWith("http://") || r.startsWith("https://")) return r;
                return "";
            }
            URL b = new URL(base.trim());
            URL u = new URL(b, r);
            String out = u.toString();
            return out.startsWith("http://") || out.startsWith("https://") ? out : "";
        } catch (Throwable t) {
            return "";
        }
    }

    /** 去掉 URL 的 hash 片段（query 保留，用于同集/同集循环判定）。 */
    public static String stripHash(String url) {
        if (url == null) return "";
        int h = url.indexOf('#');
        return h >= 0 ? url.substring(0, h) : url;
    }

    /** 判定两个媒体/页面地址是否指向同一集（忽略 hash、末尾斜杠与大小写差异）。 */
    public static boolean sameEpisode(String a, String b) {
        String x = stripHash(a).trim().toLowerCase(Locale.US);
        String y = stripHash(b).trim().toLowerCase(Locale.US);
        if (x.isEmpty() || y.isEmpty()) return false;
        while (x.endsWith("/")) x = x.substring(0, x.length() - 1);
        while (y.endsWith("/")) y = y.substring(0, y.length() - 1);
        return x.equals(y);
    }

    /**
     * 从页面 HTML 中解析直链与下一集线索。
     *
     * @param html      后台抓取到的页面正文
     * @param baseUrl   该页面绝对地址（用于相对链接归一化）
     * @param currentUrl 当前正在投屏的媒体直链（用于排除同集循环）
     */
    public static Result parse(String html, String baseUrl, String currentUrl) {
        Result out = new Result();
        if (html == null || html.isEmpty()) {
            out.reason = "no-direct";
            return out;
        }
        String playerBlock = extractVarBlock(html, "player_aaaa");
        String macBlock = extractVarBlock(html, "MacPlayer");

        String media = firstCastable(html, playerBlock, macBlock);
        String linkNext = firstQuoted(playerBlock, "link_next", "PlayLinkNext");
        if (linkNext.isEmpty()) linkNext = firstQuoted(macBlock, "PlayLinkNext", "link_next");
        if (!linkNext.isEmpty()) {
            out.nextPageUrl = resolveRelative(baseUrl, linkNext);
        }

        if (!media.isEmpty()) {
            String abs = resolveRelative(baseUrl, media);
            if (isCastableDirect(abs) && !sameEpisode(abs, currentUrl)) {
                out.mediaUrl = abs;
                out.reason = "";
                return out;
            }
            // 拿到的是解析页/同集循环：继续看其它线索
            if (sameEpisode(abs, currentUrl)) {
                out.reason = "no-next";
            } else {
                out.reason = "parser-only";
            }
            return out;
        }

        boolean parserMarker = html.contains("player_aaaa") || html.contains("MacPlayer")
                || html.contains("/player/") || html.contains("/parse/")
                || html.toLowerCase(Locale.US).contains("maccms");
        out.reason = parserMarker ? "parser-only" : "no-direct";
        return out;
    }

    /** 提取 `varName = { ... };` 大括号块（平衡括号，截取最外层）。 */
    private static String extractVarBlock(String html, String varName) {
        int idx = indexOfVar(html, varName);
        if (idx < 0) return "";
        int open = html.indexOf('{', idx);
        if (open < 0) return "";
        int depth = 0;
        for (int i = open; i < html.length(); i++) {
            char c = html.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) return html.substring(open, i + 1);
            }
        }
        return "";
    }

    private static int indexOfVar(String html, String varName) {
        int p = html.indexOf(varName);
        if (p < 0) return -1;
        // 允许 `player_aaaa =` / `player_aaaa:` / `"player_aaaa":`
        int i = p + varName.length();
        while (i < html.length() && (html.charAt(i) == ' ' || html.charAt(i) == '\t')) i++;
        if (i < html.length() && (html.charAt(i) == '=' || html.charAt(i) == ':')) return p;
        return -1;
    }

    /** 在若干候选块中找第一个媒体引用（相对/绝对均返回，归一化与直链判定交给上层）。 */
    private static String firstCastable(String whole, String... blocks) {
        for (String block : blocks) {
            if (block.isEmpty()) continue;
            String u = firstQuoted(block, "url", "PlayUrl", "playUrl", "src", "source");
            if (!u.isEmpty()) return u;
        }
        // 兜底：整页扫描 http(s) 直链（排除 player_aaaa 配置键名本身）
        Matcher m = Pattern.compile("(https?:\\/\\/[^\"'\\s<>]+)", Pattern.CASE_INSENSITIVE).matcher(whole);
        while (m.find()) {
            String u = m.group(1);
            if (isCastableDirect(u)) return u;
        }
        return "";
    }

    /** 在块内按键名依次取第一个带引号字符串值。 */
    private static String firstQuoted(String block, String... keys) {
        if (block.isEmpty()) return "";
        for (String key : keys) {
            Pattern p = Pattern.compile("\"?" + Pattern.quote(key) + "\"?\\s*[:=]\\s*[\"']([^\"']+)[\"']");
            Matcher m = p.matcher(block);
            if (m.find()) return m.group(1);
        }
        return "";
    }
}
