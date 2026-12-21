package com.agentos.vmprobe;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 3.4.82：把常见代理分享链接解析成 mihomo 「proxies:」片段。
 * 支持：vmess:// vless:// trojan:// ss:// ssr:// hysteria2:// hy2://
 * 输入可以是一行一个链接、多行混排，或这些链接的 base64 合集（机场通用格式）。
 */
final class SubParser {
    static final class Proxy {
        final String name;
        final String yaml;
        Proxy(String n, String y) { name = n; yaml = y; }
    }

    private static final String[] SCHEMES = {
            "vmess://", "vless://", "trojan://", "ss://", "ssr://", "hysteria2://", "hy2://"};

    private SubParser() {
    }

    private static boolean startsScheme(String low) {
        for (String s : SCHEMES) {
            if (low.startsWith(s)) return true;
        }
        return false;
    }

    /** 判断用户给的这段文字是不是分享链接（而不是 http 订阅地址） */
    static boolean looksLikeShare(String raw) {
        if (raw == null) return false;
        String t = raw.trim();
        if (t.isEmpty()) return false;
        String low = t.toLowerCase(Locale.ROOT);
        if (startsScheme(low)) return true;
        if (low.startsWith("http://") || low.startsWith("https://")) return false;
        if (low.contains("://")) {
            for (String ln : t.split("\\r?\\n")) {
                if (startsScheme(ln.trim().toLowerCase(Locale.ROOT))) return true;
            }
        }
        String dec = b64(t);
        if (dec != null) {
            String dlow = dec.toLowerCase(Locale.ROOT);
            for (String s : SCHEMES) {
                if (dlow.contains(s)) return true;
            }
        }
        return false;
    }

    /** 解析所有能认出来的节点；认不出的行跳过 */
    static List<Proxy> parse(String raw) {
        List<Proxy> out = new ArrayList<>();
        if (raw == null) return out;
        String t = raw.trim();
        if (t.isEmpty()) return out;
        String low = t.toLowerCase(Locale.ROOT);
        if (!startsScheme(low) && !low.contains("://")) {
            String dec = b64(t);
            if (dec != null && dec.contains("://")) t = dec.trim();
        }
        LinkedHashSet<String> used = new LinkedHashSet<>();
        for (String ln : t.split("\\r?\\n")) {
            String l = ln.trim();
            if (l.isEmpty()) continue;
            String ll = l.toLowerCase(Locale.ROOT);
            String nm = "";
            String body = "";
            try {
                if (ll.startsWith("vmess://")) { body = l.substring(8); nm = "vmess"; }
                else if (ll.startsWith("vless://")) { body = l.substring(8); nm = "vless"; }
                else if (ll.startsWith("trojan://")) { body = l.substring(9); nm = "trojan"; }
                else if (ll.startsWith("ssr://")) { body = l.substring(6); nm = "ssr"; }
                else if (ll.startsWith("ss://")) { body = l.substring(5); nm = "ss"; }
                else if (ll.startsWith("hysteria2://")) { body = l.substring(11); nm = "hy2"; }
                else if (ll.startsWith("hy2://")) { body = l.substring(6); nm = "hy2"; }
                else continue;
            } catch (Throwable e) {
                continue;
            }
            String name = "";
            String yaml = null;
            try {
                if ("vmess".equals(nm)) {
                    Object[] r = pVmess(body);
                    name = (String) r[0];
                    yaml = (String) r[1];
                } else if ("vless".equals(nm)) {
                    Object[] r = pVless(body);
                    name = (String) r[0];
                    yaml = (String) r[1];
                } else if ("trojan".equals(nm)) {
                    Object[] r = pTrojan(body);
                    name = (String) r[0];
                    yaml = (String) r[1];
                } else if ("ss".equals(nm)) {
                    Object[] r = pSs(body);
                    name = (String) r[0];
                    yaml = (String) r[1];
                } else if ("ssr".equals(nm)) {
                    Object[] r = pSsr(body);
                    name = (String) r[0];
                    yaml = (String) r[1];
                } else if ("hy2".equals(nm)) {
                    Object[] r = pHy2(body);
                    name = (String) r[0];
                    yaml = (String) r[1];
                }
            } catch (Throwable ignore) {
                yaml = null;
            }
            if (yaml == null) continue;
            String uniq = uniq(name, used);
            out.add(new Proxy(uniq, yaml.replace("%NAME%", q(uniq))));
        }
        return out;
    }

    // ---------------- 各协议 ----------------

    private static Object[] pVmess(String body) throws Exception {
        String json = body;
        int h = json.indexOf('#');
        if (h >= 0) json = json.substring(0, h);
        String dec = b64(json);
        if (dec != null && dec.trim().startsWith("{")) json = dec;
        org.json.JSONObject j = new org.json.JSONObject(json.trim());
        String add = j.optString("add", "").trim();
        String id = j.optString("id", "").trim();
        int port = toPort(String.valueOf(j.opt("port")));
        if (add.isEmpty() || id.isEmpty() || port <= 0) return null;
        String name = j.optString("ps", "").trim();
        if (name.isEmpty()) name = add + ":" + port;
        String net = j.optString("net", "tcp").trim().toLowerCase(Locale.ROOT);
        if (net.isEmpty()) net = "tcp";
        String host = j.optString("host", "").trim();
        String path = j.optString("path", "").trim();
        String sni = j.optString("sni", "").trim();
        String tls = j.optString("tls", "").trim().toLowerCase(Locale.ROOT);
        String scy = j.optString("scy", "").trim();
        if (scy.isEmpty()) scy = "auto";
        int aid = 0;
        try {
            aid = Integer.parseInt(String.valueOf(j.opt("aid")).trim());
        } catch (Throwable ignored) {
        }
        StringBuilder sb = head("%NAME%", "vmess", add, port);
        sb.append("    uuid: ").append(q(id)).append('\n');
        sb.append("    alterId: ").append(Math.max(0, aid)).append('\n');
        sb.append("    cipher: ").append(q(scy)).append('\n');
        sb.append("    udp: true\n");
        boolean tlsOn = tls.contains("tls") || "true".equals(tls) || "1".equals(tls);
        if (tlsOn) {
            sb.append("    tls: true\n");
            if (!sni.isEmpty()) sb.append("    servername: ").append(q(sni)).append('\n');
            else if (!host.isEmpty()) sb.append("    servername: ").append(q(host)).append('\n');
        }
        if ("ws".equals(net) || "websocket".equals(net)) {
            sb.append("    network: ws\n");
            sb.append("    ws-opts:\n");
            sb.append("      path: ").append(q(path.isEmpty() ? "/" : path)).append('\n');
            if (!host.isEmpty()) sb.append("      headers:\n        Host: ").append(q(host)).append('\n');
        } else if ("grpc".equals(net)) {
            sb.append("    network: grpc\n");
            sb.append("    grpc-opts:\n      grpc-service-name: ").append(q(path)).append('\n');
        } else {
            sb.append("    network: tcp\n");
        }
        return new Object[]{name, sb.toString()};
    }

    private static Object[] pVless(String body) throws Exception {
        String frag = "";
        int h = body.indexOf('#');
        if (h >= 0) { frag = pct(body.substring(h + 1)).trim(); body = body.substring(0, h); }
        String query = "";
        int qi = body.indexOf('?');
        if (qi >= 0) { query = body.substring(qi + 1); body = body.substring(0, qi); }
        int at = body.indexOf('@');
        if (at <= 0) return null;
        String uuid = pct(body.substring(0, at)).trim();
        String[] hp = splitHostPort(body.substring(at + 1));
        if (hp == null || uuid.isEmpty()) return null;
        String host = hp[0];
        int port = toPort(hp[1]);
        if (port <= 0) return null;
        Map<String, String> p = parseQuery(query);
        String name = frag.isEmpty() ? host + ":" + port : frag;
        String security = val(p, "security", "none").toLowerCase(Locale.ROOT);
        String type = val(p, "type", "tcp").toLowerCase(Locale.ROOT);
        String sni = p.containsKey("sni") ? p.get("sni") : val(p, "host", "");
        String flow = val(p, "flow", "");
        String fp = val(p, "fp", "");
        String pbk = val(p, "pbk", "");
        String sid = val(p, "sid", "");
        StringBuilder sb = head("%NAME%", "vless", host, port);
        sb.append("    uuid: ").append(q(uuid)).append('\n');
        sb.append("    udp: true\n");
        if (!flow.isEmpty()) sb.append("    flow: ").append(q(flow)).append('\n');
        if ("tls".equals(security) || "reality".equals(security)) {
            sb.append("    tls: true\n");
            if (!sni.isEmpty()) sb.append("    servername: ").append(q(sni)).append('\n');
            if ("reality".equals(security)) {
                sb.append("    client-fingerprint: ").append(q(fp.isEmpty() ? "chrome" : fp)).append('\n');
                if (!pbk.isEmpty()) {
                    sb.append("    reality-opts:\n");
                    sb.append("      public-key: ").append(q(pbk)).append('\n');
                    if (!sid.isEmpty()) sb.append("      short-id: ").append(q(sid)).append('\n');
                }
            } else if (!fp.isEmpty()) {
                sb.append("    client-fingerprint: ").append(q(fp)).append('\n');
            }
        }
        if ("ws".equals(type)) {
            sb.append("    network: ws\n    ws-opts:\n");
            sb.append("      path: ").append(q(val(p, "path", "/"))).append('\n');
            String wh = val(p, "host", "");
            if (!wh.isEmpty()) sb.append("      headers:\n        Host: ").append(q(wh)).append('\n');
        } else if ("grpc".equals(type)) {
            sb.append("    network: grpc\n    grpc-opts:\n      grpc-service-name: ")
                    .append(q(val(p, "serviceName", ""))).append('\n');
        } else {
            sb.append("    network: tcp\n");
        }
        return new Object[]{name, sb.toString()};
    }

    private static Object[] pTrojan(String body) throws Exception {
        String frag = "";
        int h = body.indexOf('#');
        if (h >= 0) { frag = pct(body.substring(h + 1)).trim(); body = body.substring(0, h); }
        String query = "";
        int qi = body.indexOf('?');
        if (qi >= 0) { query = body.substring(qi + 1); body = body.substring(0, qi); }
        int at = body.indexOf('@');
        if (at <= 0) return null;
        String pwd = pct(body.substring(0, at)).trim();
        String[] hp = splitHostPort(body.substring(at + 1));
        if (hp == null || pwd.isEmpty()) return null;
        String host = hp[0];
        int port = toPort(hp[1]);
        if (port <= 0) return null;
        Map<String, String> p = parseQuery(query);
        String name = frag.isEmpty() ? host + ":" + port : frag;
        String sni = p.containsKey("sni") ? p.get("sni") : val(p, "peer", "");
        String type = val(p, "type", "tcp").toLowerCase(Locale.ROOT);
        StringBuilder sb = head("%NAME%", "trojan", host, port);
        sb.append("    password: ").append(q(pwd)).append('\n');
        if (!sni.isEmpty()) sb.append("    sni: ").append(q(sni)).append('\n');
        sb.append("    udp: true\n");
        if ("ws".equals(type)) {
            sb.append("    network: ws\n    ws-opts:\n");
            sb.append("      path: ").append(q(val(p, "path", "/"))).append('\n');
            String wh = val(p, "host", "");
            if (!wh.isEmpty()) sb.append("      headers:\n        Host: ").append(q(wh)).append('\n');
        }
        return new Object[]{name, sb.toString()};
    }

    private static Object[] pSs(String body) throws Exception {
        String frag = "";
        int h = body.indexOf('#');
        if (h >= 0) { frag = pct(body.substring(h + 1)).trim(); body = body.substring(0, h); }
        int qi = body.indexOf('?');
        if (qi >= 0) body = body.substring(0, qi);
        String method, password, host;
        int port;
        int at = body.lastIndexOf('@');
        if (at >= 0) {
            String user = body.substring(0, at);
            String[] hp = splitHostPort(body.substring(at + 1));
            if (hp == null) return null;
            host = hp[0];
            port = toPort(hp[1]);
            String dec;
            if (user.contains(":")) dec = pct(user);
            else dec = b64(user);
            if (dec == null || dec.indexOf(':') <= 0) return null;
            method = dec.substring(0, dec.indexOf(':'));
            password = dec.substring(dec.indexOf(':') + 1);
        } else {
            String dec = b64(body);
            if (dec == null) return null;
            int a2 = dec.lastIndexOf('@');
            if (a2 <= 0) return null;
            String cred = dec.substring(0, a2);
            if (cred.indexOf(':') <= 0) return null;
            method = cred.substring(0, cred.indexOf(':'));
            password = cred.substring(cred.indexOf(':') + 1);
            String[] hp = splitHostPort(dec.substring(a2 + 1));
            if (hp == null) return null;
            host = hp[0];
            port = toPort(hp[1]);
        }
        if (port <= 0 || method.isEmpty()) return null;
        String name = frag.isEmpty() ? host + ":" + port : frag;
        StringBuilder sb = head("%NAME%", "ss", host, port);
        sb.append("    cipher: ").append(q(method)).append('\n');
        sb.append("    password: ").append(q(password)).append('\n');
        sb.append("    udp: true\n");
        return new Object[]{name, sb.toString()};
    }

    private static Object[] pSsr(String body) throws Exception {
        String dec = b64(pct(body));
        if (dec == null) return null;
        String params = "";
        int si = dec.indexOf("/?");
        if (si >= 0) { params = dec.substring(si + 2); dec = dec.substring(0, si); }
        String[] parts = dec.split(":");
        if (parts.length < 6) return null;
        String host = parts[0];
        int port = toPort(parts[1]);
        String proto = parts[2], method = parts[3], obfs = parts[4];
        String pwd = b64(parts[5]);
        if (port <= 0 || pwd == null) return null;
        Map<String, String> p = parseQuery(params);
        String remarks = b64(val(p, "remarks", ""));
        String name = remarks == null || remarks.trim().isEmpty() ? host + ":" + port : remarks.trim();
        String obfsParam = b64(val(p, "obfsparam", ""));
        String protoParam = b64(val(p, "protoparam", ""));
        StringBuilder sb = head("%NAME%", "ssr", host, port);
        sb.append("    cipher: ").append(q(method)).append('\n');
        sb.append("    password: ").append(q(pwd)).append('\n');
        sb.append("    protocol: ").append(q(proto)).append('\n');
        sb.append("    obfs: ").append(q(obfs)).append('\n');
        if (protoParam != null && !protoParam.isEmpty()) sb.append("    protocol-param: ").append(q(protoParam)).append('\n');
        if (obfsParam != null && !obfsParam.isEmpty()) sb.append("    obfs-param: ").append(q(obfsParam)).append('\n');
        sb.append("    udp: true\n");
        return new Object[]{name, sb.toString()};
    }

    private static Object[] pHy2(String body) throws Exception {
        String frag = "";
        int h = body.indexOf('#');
        if (h >= 0) { frag = pct(body.substring(h + 1)).trim(); body = body.substring(0, h); }
        String query = "";
        int qi = body.indexOf('?');
        if (qi >= 0) { query = body.substring(qi + 1); body = body.substring(0, qi); }
        int at = body.indexOf('@');
        if (at <= 0) return null;
        String pwd = pct(body.substring(0, at)).trim();
        String[] hp = splitHostPort(body.substring(at + 1));
        if (hp == null || pwd.isEmpty()) return null;
        String host = hp[0];
        int port = toPort(hp[1]);
        if (port <= 0) return null;
        Map<String, String> p = parseQuery(query);
        String name = frag.isEmpty() ? host + ":" + port : frag;
        StringBuilder sb = head("%NAME%", "hysteria2", host, port);
        sb.append("    password: ").append(q(pwd)).append('\n');
        String sni = val(p, "sni", "");
        if (!sni.isEmpty()) sb.append("    sni: ").append(q(sni)).append('\n');
        String ins = val(p, "insecure", "");
        if ("1".equals(ins) || "true".equalsIgnoreCase(ins)) sb.append("    skip-cert-verify: true\n");
        return new Object[]{name, sb.toString()};
    }

    // ---------------- 小工具 ----------------

    private static StringBuilder head(String name, String type, String server, int port) {
        StringBuilder sb = new StringBuilder();
        sb.append("  - name: ").append(name).append('\n');
        sb.append("    type: ").append(type).append('\n');
        sb.append("    server: ").append(q(server)).append('\n');
        sb.append("    port: ").append(port).append('\n');
        return sb;
    }

    /** YAML 双引号串：转义反斜杠/双引号，控制字符换空格 */
    private static String q(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') sb.append('\\').append(c);
            else if (c == '\n' || c == '\r' || c == '\t') sb.append(' ');
            else if (c < 0x20) sb.append(' ');
            else sb.append(c);
        }
        sb.append('"');
        return sb.toString();
    }

    private static String uniq(String name, LinkedHashSet<String> used) {
        String base = name == null ? "" : name.trim();
        if (base.isEmpty()) base = "node";
        if (base.length() > 60) base = base.substring(0, 60);
        String cand = base;
        int k = 2;
        while (!used.add(cand)) cand = base + "-" + (k++);
        return cand;
    }

    private static int toPort(String s) {
        try {
            int p = Integer.parseInt(s == null ? "" : s.trim());
            return (p > 0 && p <= 65535) ? p : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    private static String val(Map<String, String> p, String k, String def) {
        String v = p.get(k);
        return v == null ? def : v;
    }

    private static String[] splitHostPort(String hp) {
        if (hp == null) return null;
        String s = hp.trim();
        int end = s.indexOf('/');
        if (end >= 0) s = s.substring(0, end);
        if (s.startsWith("[")) {
            int rb = s.indexOf(']');
            if (rb < 0 || rb + 1 >= s.length() || s.charAt(rb + 1) != ':') return null;
            return new String[]{s.substring(1, rb), s.substring(rb + 2)};
        }
        int c = s.lastIndexOf(':');
        if (c <= 0) return null;
        return new String[]{s.substring(0, c), s.substring(c + 1)};
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> m = new LinkedHashMap<>();
        if (query == null || query.isEmpty()) return m;
        for (String kv : query.split("&")) {
            if (kv.isEmpty()) continue;
            int e = kv.indexOf('=');
            if (e < 0) m.put(pct(kv), "");
            else m.put(pct(kv.substring(0, e)), pct(kv.substring(e + 1)));
        }
        return m;
    }

    /** 只解 %XX（不把 + 当空格，base64 / 密码里 + 很常见） */
    private static String pct(String s) {
        if (s == null || s.indexOf('%') < 0) return s == null ? "" : s;
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%' && i + 2 < s.length()) {
                int hi = Character.digit(s.charAt(i + 1), 16);
                int lo = Character.digit(s.charAt(i + 2), 16);
                if (hi >= 0 && lo >= 0) {
                    bo.write((hi << 4) + lo);
                    i += 2;
                    continue;
                }
            }
            byte[] b = String.valueOf(c).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            bo.write(b, 0, b.length);
        }
        return new String(bo.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
    }

    /** 宽松 base64 解码（URL 安全字母表、缺省补 =），解不出或不像文本就返回 null */
    private static String b64(String s) {
        if (s == null) return null;
        StringBuilder sb = new StringBuilder(s.trim().replaceAll("\\s+", ""));
        if (sb.length() == 0) return null;
        for (int i = 0; i < sb.length(); i++) {
            char c = sb.charAt(i);
            if (c == '-') sb.setCharAt(i, '+');
            else if (c == '_') sb.setCharAt(i, '/');
        }
        int pad = (4 - sb.length() % 4) % 4;
        for (int i = 0; i < pad; i++) sb.append('=');
        try {
            byte[] raw = Base64.getDecoder().decode(sb.toString());
            for (byte b : raw) {
                if (b == 0) return null;
            }
            String out = new String(raw, java.nio.charset.StandardCharsets.UTF_8);
            for (int i = 0; i < out.length(); i++) {
                char c = out.charAt(i);
                if (c < 0x09 || (c > 0x0d && c < 0x20)) return null;
            }
            return out;
        } catch (Throwable t) {
            return null;
        }
    }
}