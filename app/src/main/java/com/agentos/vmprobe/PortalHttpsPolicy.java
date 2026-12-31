package com.agentos.vmprobe;

/**
 * 3.5.158：HTTPS 门户「真正开起来」的判定收口（纯 JVM，可被主机 harness 直接测）。
 *
 * 旧逻辑只看配置是否写入（portalOn / caddyTlsOn / certReady 文件存在），在没装 Caddy 的机器上
 * securityHttpsNeeded() 直接返回 false，导致 https-toggle.sh 还没生成证书、8443 根本没监听时就
 * 提前 2.2 秒返回成功，toast 误报「HTTPS 与 SSL 已开启」。这里统一要求：
 *   证书文件就绪 && 对应入口配置已写入 && 该入口实际监听/HTTPS 探测成功。
 */
public final class PortalHttpsPolicy {
    private PortalHttpsPolicy() {}

    public static boolean configured(boolean portalConf, boolean caddyTls) {
        return portalConf || caddyTls;
    }

    /** 真实可用：证书就绪，并且至少一个入口（nginx 门户 8443 或 Caddy 8448）配置在且 HTTPS 探测通过 */
    public static boolean ready(boolean certReady, boolean portalConf, boolean portalListening,
                                boolean caddyTls, boolean caddyListening) {
        if (!certReady) return false;
        boolean portal = portalConf && portalListening;
        boolean caddy = caddyTls && caddyListening;
        return portal || caddy;
    }

    /** 失败中文原因；真实可用时返回空串 */
    public static String failReason(boolean certReady, boolean portalConf, boolean portalListening,
                                    boolean caddyTls, boolean caddyListening) {
        if (ready(certReady, portalConf, portalListening, caddyTls, caddyListening)) return "";
        if (!certReady) return "证书未生成（检查任务日志里的证书脚本输出）";
        if (!configured(portalConf, caddyTls)) return "HTTPS 配置未写入（门户 8443 / Caddy 8448 都未生成）";
        boolean portalBad = portalConf && !portalListening;
        boolean caddyBad = caddyTls && !caddyListening;
        if (portalBad && caddyBad) return "8443 与 8448 都未监听（nginx/Caddy 可能没重载或端口被占用）";
        if (portalBad) return "8443 未监听（nginx 可能没重载或端口被占用）";
        if (caddyBad) return "8448 未监听（Caddy 可能没启动或端口被占用）";
        return "HTTPS 入口探测失败";
    }
}
