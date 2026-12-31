package com.agentos.vmprobe;

import java.util.Locale;

/** 3.5.146：LanPortal 启动恢复策略（纯 JVM，便于主仓 harness 单测）。 */
final class LanPortalPolicy {
    private LanPortalPolicy() {
    }

    /** 持久化键缺省为关闭（不强制默认开启）。 */
    static boolean defaultEnabled() {
        return false;
    }

    /** 允许拉起条件：用户启用、非低电保护、非空端口。 */
    static boolean shouldRun(boolean enabled, boolean lowBatteryActive, int preferPort) {
        return enabled && !lowBatteryActive && preferPort > 0;
    }

    static String statusText(boolean enabled, boolean running, int httpPort, int httpsPort, String lastError) {
        if (!enabled) return "未开启（默认关闭 · 点这里开启）";
        if (running && httpPort > 0) {
            StringBuilder b = new StringBuilder("运行中 · HTTP :").append(httpPort);
            if (httpsPort > 0) b.append(" · HTTPS :").append(httpsPort);
            else b.append(" · HTTPS 未启用");
            b.append(" · 端口监听正常");
            return b.toString();
        }
        String err = lastError == null ? "" : lastError.trim();
        return "已启用但未监听" + (err.isEmpty() ? "" : "（" + err + "）") + " · 点这里重试";
    }

    static String keepAliveText(int httpPort, int httpsPort) {
        String s = "内网服务台运行中 · HTTP :" + (httpPort > 0 ? httpPort : 8086);
        if (httpsPort > 0) s += " · HTTPS :" + httpsPort;
        return s;
    }

    static String portLine(int httpPort, int httpsPort, String ip) {
        String host = ip == null || ip.trim().isEmpty() ? "手机IP" : ip.trim();
        StringBuilder b = new StringBuilder("HTTP http://").append(host).append(":").append(httpPort > 0 ? httpPort : 8086).append("/");
        if (httpsPort > 0) b.append(" · HTTPS https://").append(host).append(":").append(httpsPort).append("/");
        return String.format(Locale.ROOT, "%s", b);
    }
}
