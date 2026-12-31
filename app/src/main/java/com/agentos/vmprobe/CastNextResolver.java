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

    /** 3.5.154：下一集页面/后续链路的完整线索（纯数据，可跨集传递）。 */
    public static final class NextClue {
        /** 下一集播放页绝对 URL（可能为空）。 */
        public String pageUrl = "";
        /** 抓取该页面时应带的 Referer（通常为当前集页面 URL）。 */
        public String referer = "";
        /** 抓取该页面时应带的 UA。 */
        public String ua = "";
        /** 抓取该页面时应带的 Cookie。 */
        public String cookie = "";
        /** 下一集标题（系列名或集标题，可能为空）。 */
        public String title = "";
        /** 下一集集数文案，如「第3集」（可能为空）。 */
        public String episode = "";

        public boolean hasPage() {
            return pageUrl != null && !pageUrl.trim().isEmpty();
        }
    }

    /** 解析结果。 */
    public static final class Result {
        /** 可直接投屏的媒体直链（可能为空）。 */
        public String mediaUrl = "";
        /** 页面里携带的下一集线索页面 URL（可能为空）。 */
        public String nextPageUrl = "";
        /** 未拿到直链时的分类：parser-only / no-direct / no-next / invalid。 */
        public String reason = "";
        /** 3.5.154：当前解析页面产出的片名/标题（已清理站点后缀）。 */
        public String title = "";
        /** 3.5.154：当前解析页面产出的集数文案（如「第3集」）。 */
        public String episode = "";
        /** 3.5.154：再下一集完整线索（含 Referer/UA/Cookie/标题/集数）。 */
        public NextClue nextClue = new NextClue();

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
        return parse(html, baseUrl, currentUrl, "", "", "");
    }

    /**
     * 3.5.154：解析页面并产出当前集直链/标题/集数 + 再下一集完整线索（Referer/UA/Cookie/标题/集数）。
     * 抓取下一集页面时传入的 ua/referer/cookie 会原样进入 {@link Result#nextClue} 供后续链路复用。
     */
    public static Result parse(String html, String baseUrl, String currentUrl,
                               String ua, String referer, String cookie) {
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
        String rawName = firstQuoted(playerBlock, "name", "vod_name");
        if (rawName.isEmpty()) rawName = firstQuoted(macBlock, "name", "vod_name");
        String rawTitle = firstQuoted(playerBlock, "title");
        if (rawTitle.isEmpty()) rawTitle = firstQuoted(macBlock, "title");
        String pageTitle = firstHtmlTitle(html);
        out.title = cleanTitle(!rawName.isEmpty() ? rawName : (!pageTitle.isEmpty() ? pageTitle : rawTitle));
        out.episode = deriveEpisode(playerBlock, macBlock, baseUrl, !rawTitle.isEmpty() ? rawTitle : pageTitle);
        if (out.episode.isEmpty() && !rawTitle.isEmpty() && looksLikeEpisode(rawTitle)) {
            out.episode = rawTitle.trim();
        }
        out.nextClue.pageUrl = out.nextPageUrl == null ? "" : out.nextPageUrl;
        out.nextClue.referer = baseUrl == null ? "" : stripHash(baseUrl.trim());
        out.nextClue.ua = ua == null ? "" : ua;
        out.nextClue.cookie = cookie == null ? "" : cookie;
        out.nextClue.title = out.title;
        out.nextClue.episode = deriveNextEpisode(out.nextPageUrl, out.episode);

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

    /** 3.5.154：从页面提取并清理标题（player_aaaa.name 优先，其次 <title>）。 */
    private static String firstHtmlTitle(String html) {
        if (html == null) return "";
        Matcher m = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(html);
        if (!m.find()) return "";
        String t = m.group(1).replaceAll("<[^>]+>", " ");
        t = t.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ");
        return t.trim();
    }

    private static String cleanTitle(String raw) {
        if (raw == null) return "";
        String t = raw.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        int cut = -1;
        String[] seps = new String[]{" - ", " _ ", " | ", "｜", "—"};
        for (String sep : seps) {
            int i = t.indexOf(sep);
            if (i > 0 && (cut < 0 || i < cut)) cut = i;
        }
        if (cut > 0) t = t.substring(0, cut).trim();
        if (t.length() > 120) t = t.substring(0, 120).trim();
        return t;
    }

    private static boolean looksLikeEpisode(String s) {
        if (s == null) return false;
        return Pattern.compile("(第\\s*[0-9一二三四五六七八九十百]+\\s*[集话期]|\\bE?P?\\s*\\d+\\s*$)").matcher(s.trim()).find();
    }

    private static String deriveEpisode(String playerBlock, String macBlock, String baseUrl, String title) {
        String nid = firstQuoted(playerBlock, "nid", "episode");
        if (nid.isEmpty()) nid = firstQuoted(macBlock, "nid", "episode");
        if (nid.matches("\\d+")) return "第" + nid + "集";
        Matcher m = Pattern.compile("/nid/(\\d+)").matcher(baseUrl == null ? "" : baseUrl);
        if (m.find()) return "第" + m.group(1) + "集";
        if (title != null && looksLikeEpisode(title)) return title.trim();
        return "";
    }

    private static String deriveNextEpisode(String nextPageUrl, String currentEpisode) {
        if (nextPageUrl != null && !nextPageUrl.isEmpty()) {
            Matcher m = Pattern.compile("/nid/(\\d+)").matcher(nextPageUrl);
            if (m.find()) return "第" + m.group(1) + "集";
        }
        if (currentEpisode != null) {
            Matcher m = Pattern.compile("第\\s*(\\d+)\\s*集").matcher(currentEpisode);
            if (m.find()) {
                try {
                    return "第" + (Integer.parseInt(m.group(1)) + 1) + "集";
                } catch (Throwable ignored) {}
            }
        }
        return "";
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
            if (m.find()) return unescapeJson(m.group(1));
        }
        return "";
    }

    /**
     * 3.5.159：maccms v10 的 player_aaaa 是 JSON（PHP json_encode），URL 和中文标题会写成
     * 带反斜杠转义的斜杠、Unicode 转义中文。不解码会拼出带反斜杠的坏源地址，
     * 真机离开播放页后台续投时表现为 origin HTTP 404 与标题显示乱码。
     */
    static String unescapeJson(String s) {
        if (s == null || s.indexOf('\\') < 0) return s == null ? "" : s;
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) { b.append(c); continue; }
            char n = s.charAt(i + 1);
            if (n == '/') { b.append('/'); i++; }
            else if (n == '"') { b.append('"'); i++; }
            else if (n == '\\') { b.append('\\'); i++; }
            else if (n == 'u' && i + 5 < s.length()) {
                String hex = s.substring(i + 2, i + 6);
                try {
                    b.append((char) Integer.parseInt(hex, 16));
                    i += 5;
                } catch (Throwable t) { b.append(c); }
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }
}
