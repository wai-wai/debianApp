package com.agentos.vmprobe;

import java.net.URL;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 3.5.115：MPD（DASH 清单）URI 重写器（纯 Java，无 Android 依赖，便于单测）。
 *
 * <p>只负责找出 MPD 中会被播放器解析的 URI 并交给 {@link Handler} 生成代理地址：
 * BaseURL 文本、SegmentTemplate@media/initialization、SegmentURL@media/index、
 * Representation@sourceURL、任意元素的 href（含 xlink:href）。
 * 相对地址基于逐层 BaseURL（无 BaseURL 时为 MPD 最终响应 URL）解析；
 * 不在这里做网络访问或访问控制，Handler 返回 null 表示保持原样。
 */
final class DashMpdRewriter {

    interface Handler {
        String staticRef(String absoluteUrl);

        String templateRef(String absoluteTemplate);

        String baseRef(String absoluteBase);

        boolean allowed(String absoluteUrl);
    }

    static final class Result {
        final String text;
        final int refs;

        Result(String text, int refs) {
            this.text = text;
            this.refs = refs;
        }
    }

    private static final Pattern TOKEN = Pattern.compile(
            "<!--[\\s\\S]*?-->|<!\\[CDATA\\[[\\s\\S]*?\\]\\]>|<\\?[\\s\\S]*?\\?>|<![^>]*>|<[^>]+>");
    private static final Pattern ATTR = Pattern.compile("([A-Za-z_][A-Za-z0-9_:.-]*)\\s*=\\s*\"([^\"]*)\"");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$[A-Za-z]+(?:%0?\\d*d)?\\$");

    private static final class Frame {
        final String name;
        String base;

        Frame(String name, String base) {
            this.name = name;
            this.base = base;
        }
    }

    private static final class Counter {
        int refs;
    }

    static Result rewrite(String xml, String finalUrl, Handler h) {
        if (xml == null || xml.isEmpty() || h == null) return new Result(xml == null ? "" : xml, 0);
        String docBase = finalUrl == null ? "" : finalUrl;
        StringBuilder sb = new StringBuilder(xml.length() + 2048);
        Deque<Frame> stack = new ArrayDeque<>();
        stack.push(new Frame("#root", docBase));
        Counter counter = new Counter();
        Matcher m = TOKEN.matcher(xml);
        int cursor = 0;
        int search = 0;
        while (true) {
            m.region(search, xml.length());
            if (!m.find()) {
                sb.append(xml, cursor, xml.length());
                break;
            }
            int start = m.start();
            int end = m.end();
            sb.append(xml, cursor, start);
            String tok = m.group();
            if (tok.startsWith("<!--") || tok.startsWith("<![CDATA[") || tok.startsWith("<?")
                    || tok.startsWith("<!")) {
                sb.append(tok);
                cursor = end;
                search = end;
                continue;
            }
            if (tok.startsWith("</")) {
                String name = tagName(tok);
                if (stack.size() > 1 && stack.peek().name.equals(name)) {
                    stack.pop();
                } else if (!stack.isEmpty()) {
                    // MPD 正常闭合；这里只是容错，不跨层弹出
                    for (Frame f : stack) {
                        if (f.name.equals(name) && stack.size() > 1) {
                            while (stack.size() > 1 && stack.peek() != f) stack.pop();
                            if (stack.size() > 1) stack.pop();
                            break;
                        }
                    }
                }
                sb.append(tok);
                cursor = end;
                search = end;
                continue;
            }
            boolean selfClose = tok.endsWith("/>");
            String name = tagName(tok);
            if ("BaseURL".equals(name) && !selfClose) {
                int close = xml.indexOf("</BaseURL>", end);
                if (close >= 0) {
                    String inner = xml.substring(end, close);
                    String raw = xmlUnescape(inner).trim();
                    String resolved = resolveStatic(currentBase(stack), raw);
                    String replacement = inner;
                    if (resolved != null) {
                        stack.peek().base = resolved;
                        if (h.allowed(resolved)) {
                            String prox = h.baseRef(resolved);
                            if (prox != null && !prox.isEmpty()) {
                                replacement = replaceInnerKeepingWs(inner, xmlEscapeText(prox));
                                counter.refs++;
                            }
                        }
                    }
                    sb.append(tok).append(replacement).append("</BaseURL>");
                    cursor = close + "</BaseURL>".length();
                    search = cursor;
                    continue;
                }
            }
            String newTag = rewriteAttrs(tok, name, currentBase(stack), h, counter);
            sb.append(newTag);
            cursor = end;
            search = end;
            if (!selfClose) {
                stack.push(new Frame(name, currentBase(stack)));
            }
        }
        return new Result(sb.toString(), counter.refs);
    }

    private static String currentBase(Deque<Frame> stack) {
        return stack.isEmpty() ? "" : stack.peek().base;
    }

    private static String tagName(String tok) {
        int i = 1;
        if (i < tok.length() && (tok.charAt(i) == '/' || tok.charAt(i) == '!' || tok.charAt(i) == '?')) i++;
        while (i < tok.length() && Character.isWhitespace(tok.charAt(i))) i++;
        int s = i;
        while (i < tok.length()) {
            char c = tok.charAt(i);
            if (Character.isWhitespace(c) || c == '>' || c == '/') break;
            i++;
        }
        return tok.substring(s, i);
    }

    private static String rewriteAttrs(String tok, String tagName, String base, Handler h, Counter counter) {
        if (tok == null || !tok.startsWith("<") || tok.startsWith("</")) return tok;
        boolean isTemplate = "SegmentTemplate".equals(tagName);
        boolean isSegUrl = "SegmentURL".equals(tagName);
        boolean isRep = "Representation".equals(tagName);
        if (!isTemplate && !isSegUrl && !isRep && !tok.contains("href=") && !tok.contains("href =")
                && !tok.contains("sourceURL=") && !tok.contains("sourceURL =")) {
            return tok;
        }
        Matcher m = ATTR.matcher(tok);
        StringBuffer sb = new StringBuffer();
        boolean changed = false;
        while (m.find()) {
            String attr = m.group(1);
            String val = m.group(2);
            boolean want = "href".equals(attr) || "xlink:href".equals(attr)
                    || (isTemplate && ("media".equals(attr) || "initialization".equals(attr)))
                    || (isSegUrl && ("media".equals(attr) || "index".equals(attr)))
                    || "sourceURL".equals(attr);
            String repVal = null;
            if (want) {
                String raw = val == null ? "" : xmlUnescape(val).trim();
                if (!raw.isEmpty() && !raw.startsWith("#") && !isNonNetworkRef(raw)) {
                    boolean templ = PLACEHOLDER.matcher(raw).find();
                    String abs = templ ? resolveTemplate(base, raw) : resolveStatic(base, raw);
                    if (abs != null && h.allowed(abs)) {
                        String prox = templ ? h.templateRef(abs) : h.staticRef(abs);
                        if (prox != null && !prox.isEmpty()) {
                            repVal = prox;
                        }
                    }
                }
            }
            String replacement = m.group(0);
            if (repVal != null) {
                replacement = attr + "=\"" + xmlEscapeAttr(repVal) + "\"";
                changed = true;
                counter.refs++;
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return changed ? sb.toString() : tok;
    }

    private static String xmlUnescape(String s) {
        if (s == null || s.indexOf('&') < 0) return s == null ? "" : s;
        return s.replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&apos;", "'")
                .replace("&amp;", "&");
    }

    private static String xmlEscapeText(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String xmlEscapeAttr(String s) {
        return xmlEscapeText(s).replace("\"", "&quot;");
    }

    private static String replaceInnerKeepingWs(String inner, String value) {
        int lead = 0;
        int len = inner.length();
        while (lead < len && Character.isWhitespace(inner.charAt(lead))) lead++;
        int trail = len;
        while (trail > lead && Character.isWhitespace(inner.charAt(trail - 1))) trail--;
        return inner.substring(0, lead) + value + inner.substring(trail);
    }

    private static boolean isNonNetworkRef(String ref) {
        String low = ref.toLowerCase(Locale.US);
        return low.startsWith("data:") || low.startsWith("skd:") || low.startsWith("blob:")
                || low.startsWith("file:") || low.startsWith("javascript:")
                || low.startsWith("urn:") || low.startsWith("mailto:");
    }

    private static String stripFragment(String abs) {
        int hash = abs.indexOf('#');
        return hash >= 0 ? abs.substring(0, hash) : abs;
    }

    /** 解析静态引用（相对 MPD 或 BaseURL），只接受 http(s)。 */
    static String resolveStatic(String base, String ref) {
        if (ref == null) return null;
        ref = ref.trim();
        if (ref.isEmpty() || ref.startsWith("#") || isNonNetworkRef(ref)) return null;
        try {
            URL u = new URL(new URL(base), ref);
            String proto = u.getProtocol().toLowerCase(Locale.US);
            if (!"http".equals(proto) && !"https".equals(proto)) return null;
            return stripFragment(u.toExternalForm());
        } catch (Throwable e) {
            return null;
        }
    }

    /**
     * 解析含 $RepresentationID$/$Number$ 等占位符的模板 URL。
     * 不能用 URL 解析（%05d 等格式串不是合法百分号编码），故手工解析并保留占位符原样。
     */
    static String resolveTemplate(String base, String ref) {
        if (ref == null) return null;
        ref = ref.trim();
        if (ref.isEmpty() || ref.startsWith("#") || isNonNetworkRef(ref)) return null;
        try {
            String baseNoFrag = stripFragment(base == null ? "" : base);
            int bq = baseNoFrag.indexOf('?');
            String baseNoQuery = bq >= 0 ? baseNoFrag.substring(0, bq) : baseNoFrag;
            String abs;
            String low = ref.toLowerCase(Locale.US);
            if (low.startsWith("http://") || low.startsWith("https://")) {
                abs = ref;
            } else if (ref.startsWith("//")) {
                URL bu = new URL(baseNoQuery);
                abs = bu.getProtocol() + ":" + ref;
            } else if (ref.startsWith("/")) {
                abs = originOf(baseNoQuery) + ref;
            } else {
                int slash = baseNoQuery.lastIndexOf('/');
                String dir = slash >= 0 ? baseNoQuery.substring(0, slash + 1) : baseNoQuery + "/";
                abs = dir + ref;
            }
            abs = stripFragment(abs);
            String proto = abs.substring(0, Math.max(0, abs.indexOf(':'))).toLowerCase(Locale.US);
            if (!"http".equals(proto) && !"https".equals(proto)) return null;
            new URL(abs.replace("$", "%24")); // 结构合法性粗检（$ 替换后再解析）
            return abs;
        } catch (Throwable e) {
            return null;
        }
    }

    static String originOf(String url) {
        try {
            URL u = new URL(url);
            int p = u.getPort();
            return u.getProtocol() + "://" + u.getHost() + (p > 0 ? ":" + p : "");
        } catch (Throwable e) {
            return "";
        }
    }

    /** 把一个模板 URL 拆成文本片段与占位符索引，供请求匹配/回填上游 URL。 */
    static final class TemplateParts {
        final List<String> literals = new ArrayList<>();
        final List<Integer> placeholderGroups = new ArrayList<>();
        volatile int placeholderCount = 0;

        void addLiteral(String s) {
            literals.add(s);
        }

        void addPlaceholder(int group) {
            literals.add(null);
            placeholderGroups.add(group);
        }
    }

    /**
     * 编译模板（例如 {@code http://host/dash/chunk-$RepresentationID$-$Number%05d$.m4s}）
     * 为匹配「请求后缀（path?query）」的正则；同时保留原始模板用于回填上游 URL。
     */
    static final class UrlTemplate {
        final String absoluteTemplate;
        final String requestSuffixTemplate;
        final Pattern pattern;
        final List<String> literals = new ArrayList<>();
        final List<Boolean> isPlaceholder = new ArrayList<>();

        private UrlTemplate(String absoluteTemplate, String suffixTemplate, Pattern pattern) {
            this.absoluteTemplate = absoluteTemplate;
            this.requestSuffixTemplate = suffixTemplate;
            this.pattern = pattern;
        }

        String render(String suffixWithQuery) {
            if (suffixWithQuery == null) return null;
            Matcher m = pattern.matcher(suffixWithQuery);
            if (!m.matches()) return null;
            StringBuilder sb = new StringBuilder(absoluteTemplate.length() + 32);
            int group = 1;
            for (int i = 0; i < literals.size(); i++) {
                if (isPlaceholder.get(i)) {
                    String v = m.group(group++);
                    if (v == null) return null;
                    sb.append(v);
                } else {
                    sb.append(literals.get(i));
                }
            }
            return sb.toString();
        }

        static UrlTemplate compile(String absTemplate) {
            if (absTemplate == null) return null;
            try {
                String noFrag = stripFragment(absTemplate);
                URL u = new URL(noFrag.replace("$", "%24"));
                String path = noFrag;
                int colon = noFrag.indexOf("://");
                int pathStart = colon >= 0 ? noFrag.indexOf('/', colon + 3) : -1;
                if (pathStart < 0) path = "/";
                else path = noFrag.substring(pathStart);
                int q = path.indexOf('?');
                String query = q >= 0 ? path.substring(q + 1) : "";
                String pathOnly = q >= 0 ? path.substring(0, q) : path;
                String suffixTpl = (pathOnly.startsWith("/") ? pathOnly.substring(1) : pathOnly)
                        + (q >= 0 ? "?" + query : "");
                List<String> lits = new ArrayList<>();
                List<Boolean> ph = new ArrayList<>();
                parseTokens(noFrag, lits, ph);
                // 占位符必须与后缀中的一致（不允许 host 里带占位符，避免绕过同源校验）
                int fullPh = 0;
                for (Boolean b : ph) if (Boolean.TRUE.equals(b)) fullPh++;
                List<String> slits = new ArrayList<>();
                List<Boolean> sph = new ArrayList<>();
                parseTokens(suffixTpl, slits, sph);
                int sufPh = 0;
                for (Boolean b : sph) if (Boolean.TRUE.equals(b)) sufPh++;
                if (fullPh != sufPh || sufPh == 0) return null;
                StringBuilder re = new StringBuilder("^");
                int group = 1;
                for (int i = 0; i < slits.size(); i++) {
                    if (Boolean.TRUE.equals(sph.get(i))) {
                        // 仅数字占位符与 RepresentationID；按在模板中顺序对应组号
                        String tok = placeholderTokenAt(suffixTpl, group);
                        if (tok == null) return null;
                        if (tok.startsWith("RepresentationID")) {
                            re.append("([^/?#&]+)");
                        } else {
                            re.append("(\\d+)");
                        }
                        group++;
                    } else {
                        re.append(Pattern.quote(slits.get(i)));
                    }
                }
                re.append("$");
                UrlTemplate t = new UrlTemplate(noFrag, suffixTpl, Pattern.compile(re.toString()));
                t.literals.addAll(lits);
                t.isPlaceholder.addAll(ph);
                return t;
            } catch (Throwable e) {
                return null;
            }
        }
    }

    private static String placeholderTokenAt(String s, int occurrence) {
        Matcher m = Pattern.compile("\\$([A-Za-z]+)(?:%0?\\d*d)?\\$").matcher(s);
        int i = 0;
        while (m.find()) {
            i++;
            if (i == occurrence) return m.group(1);
        }
        return null;
    }

    private static void parseTokens(String s, List<String> literals, List<Boolean> placeholders) {
        StringBuilder lit = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '$') {
                if (i + 1 < s.length() && s.charAt(i + 1) == '$') {
                    lit.append('$');
                    i += 2;
                    continue;
                }
                int close = s.indexOf('$', i + 1);
                if (close > i + 1) {
                    String inner = s.substring(i + 1, close);
                    if (inner.matches("[A-Za-z]+(?:%0?\\d*d)?")) {
                        literals.add(lit.toString());
                        literals.add(null);
                        placeholders.add(Boolean.FALSE);
                        placeholders.add(Boolean.TRUE);
                        lit.setLength(0);
                        i = close + 1;
                        continue;
                    }
                }
            }
            lit.append(c);
            i++;
        }
        literals.add(lit.toString());
        placeholders.add(Boolean.FALSE);
    }
}