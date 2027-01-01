package com.agentos.vmprobe;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * 3.5.166: pure-JVM policy for the optional {@code X-AgentOS-Sender} header.
 *
 * <p>The display name is cleaned (no control chars / line breaks / bidi / zero
 * width / replacement chars, whitespace collapsed, capped at 64 code points).
 * Over the wire it is percent-encoded UTF-8 using RFC 3986 unreserved bytes so
 * Chinese names are safe for {@link java.net.HttpURLConnection} without relying
 * on platform header encoding. Old receivers simply ignore the unknown header.
 */
public final class CastSenderIdentityPolicy {

    public static final String HEADER = "X-AgentOS-Sender";
    public static final int MAX_NAME_CODE_POINTS = 64;
    public static final String FALLBACK_NAME = "Android";
    private static final int MAX_RAW_CHARS = 1024;

    private CastSenderIdentityPolicy() {
    }

    /** Cleans a raw device/user name; returns null when nothing usable remains. */
    public static String sanitizeName(String raw) {
        if (raw == null) return null;
        String bounded = raw.length() > MAX_RAW_CHARS ? raw.substring(0, MAX_RAW_CHARS) : raw;
        StringBuilder sb = new StringBuilder();
        boolean lastSpace = false;
        int count = 0;
        for (int i = 0; i < bounded.length() && count < MAX_NAME_CODE_POINTS; ) {
            int cp = bounded.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == 0xFFFD || cp == 0xFEFF) continue;
            int type = Character.getType(cp);
            if (Character.isISOControl(cp) || type == Character.FORMAT
                    || type == Character.SURROGATE || type == Character.LINE_SEPARATOR
                    || type == Character.PARAGRAPH_SEPARATOR) {
                if (cp == '\r' || cp == '\n' || cp == '\t') {
                    if (sb.length() > 0 && !lastSpace) {
                        sb.append(' ');
                        lastSpace = true;
                        count++;
                    }
                }
                continue;
            }
            if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) {
                if (sb.length() > 0 && !lastSpace) {
                    sb.append(' ');
                    lastSpace = true;
                    count++;
                }
                continue;
            }
            sb.appendCodePoint(cp);
            lastSpace = false;
            count++;
        }
        int end = sb.length();
        while (end > 0 && sb.charAt(end - 1) == ' ') end--;
        String out = sb.substring(0, end).trim();
        return out.isEmpty() ? null : out;
    }

    /** Prefers the system/user device name, then Build.MODEL, then a safe fallback. */
    public static String resolve(String systemName, String model) {
        String s = sanitizeName(systemName);
        if (s != null) return s;
        s = sanitizeName(model);
        if (s != null) return s;
        return FALLBACK_NAME;
    }

    /** Percent-encodes a sanitized name as UTF-8 header-safe ASCII; null if blank. */
    public static String encodeHeaderValue(String rawName) {
        String name = sanitizeName(rawName);
        if (name == null) return null;
        byte[] bytes = name.getBytes(StandardCharsets.UTF_8);
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            int v = b & 0xFF;
            if ((v >= 'A' && v <= 'Z') || (v >= 'a' && v <= 'z') || (v >= '0' && v <= '9')
                    || v == '-' || v == '_' || v == '.' || v == '~') {
                out.append((char) v);
            } else {
                out.append('%');
                out.append(Character.toUpperCase(Character.forDigit((v >> 4) & 0xF, 16)));
                out.append(Character.toUpperCase(Character.forDigit(v & 0xF, 16)));
            }
        }
        return out.toString();
    }

    /** Decodes our percent-encoded UTF-8 header (also accepts raw Chinese); null when blank/invalid. */
    public static String decodeHeaderValue(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;
        if (s.length() > MAX_RAW_CHARS) s = s.substring(0, MAX_RAW_CHARS);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '%' && i + 2 < s.length()) {
                int hi = hex(s.charAt(i + 1));
                int lo = hex(s.charAt(i + 2));
                if (hi >= 0 && lo >= 0) {
                    out.write((hi << 4) | lo);
                    i += 3;
                    continue;
                }
            }
            if (c < 0x80) {
                out.write(c);
                i++;
            } else {
                int cp = s.codePointAt(i);
                byte[] u = new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8);
                out.write(u, 0, u.length);
                i += Character.charCount(cp);
            }
        }
        return sanitizeName(new String(out.toByteArray(), StandardCharsets.UTF_8));
    }

    private static int hex(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        if (c >= 'A' && c <= 'F') return c - 'A' + 10;
        return -1;
    }
}
