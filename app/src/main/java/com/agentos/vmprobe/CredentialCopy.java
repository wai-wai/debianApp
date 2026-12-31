package com.agentos.vmprobe;

/**
 * 3.5.160：生成凭据（账号 / 密码 / 令牌 / 密钥）的复制载荷规范化。
 *
 * <p>背景：手机上把「账号 + 密码」组合文本直接粘贴进单行登录框，会被输入框截断成一半；
 * 现在账号行、密码行各自复制纯值（无标签、无换行、无多余空白/零宽字符），
 * 同时保留「复制全部」的组合文本用于记事 / 分享。</p>
 *
 * <p>纯 JVM 类，供主机 harness 与真机共用。</p>
 */
public final class CredentialCopy {
    private CredentialCopy() {}

    public static final String SPLIT_HINT =
            "登录时请分开点「复制账号」「复制密码」，再分别粘贴到账号框和密码框";
    public static final String COPY_ALL_HINT =
            "「复制全部」含账号和密码（带标签与换行），仅用于记事/分享，整段粘进单行登录框会被截断";

    /** 复制纯值：去掉首尾空白、换行、制表符、零宽字符、NBSP/全角空格与控制字符，保留可见内容。 */
    public static String cleanValue(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\r' || c == '\n' || c == '\t') continue;
            if (c == '\u200B' || c == '\u200C' || c == '\u200D' || c == '\u2060'
                    || c == '\uFEFF' || c == '\u00AD') continue;
            if (c == '\u00A0' || c == '\u3000') {
                sb.append(' ');
                continue;
            }
            if (Character.isISOControl(c)) continue;
            sb.append(c);
        }
        return sb.toString().trim();
    }

    /** 纯值校验：非空、无换行/制表符/控制/零宽字符、首尾无空白。 */
    public static boolean isPureValue(String value) {
        if (value == null || value.isEmpty()) return false;
        String cleaned = cleanValue(value);
        if (!cleaned.equals(value)) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\r' || c == '\n' || c == '\t' || Character.isISOControl(c)) return false;
        }
        return true;
    }

    /** 单值组合文本：{label}: {value} */
    public static String combined(String label1, String value1) {
        return label1 + ": " + cleanValue(value1);
    }

    /** 账号 + 密码：{账号}: xxx\n{密码}: yyy（清晰稳定，仅用于记事/分享）。 */
    public static String combined(String label1, String value1, String label2, String value2) {
        return label1 + ": " + cleanValue(value1) + "\n" + label2 + ": " + cleanValue(value2);
    }

    /** 账号 + 密码 + 附加密钥（如 Owncast 推流密钥）。 */
    public static String combined(String label1, String value1, String label2, String value2,
                                  String label3, String value3) {
        return combined(label1, value1, label2, value2) + "\n" + label3 + ": " + cleanValue(value3);
    }

    /** 复制全部后的中文提示：明确只用于记事/分享，登录请分开复制粘贴。 */
    public static String copyAllToast() {
        return "已复制全部（含账号和密码，仅用于记事/分享，登录时请分开复制粘贴）";
    }

    /** 复制单值后的中文提示。 */
    public static String copiedToast(String what) {
        return cleanValue(what) + "已复制";
    }
}
