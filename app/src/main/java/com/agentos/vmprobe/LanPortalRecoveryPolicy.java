package com.agentos.vmprobe;

/**
 * 3.5.153：主 App 进程重建时 LanPortal 直连会话的恢复决策（纯 JVM）。
 *
 * 复用 3.5.146 LanPortalPolicy/KeepAlive 语义：
 * - 仅当持久化启用状态 enabled=true 且低电保护未激活时才自动拉起 LanPortal；
 * - 低电保护 / 未启用：不拉起 LanPortal，降级走 CastMediaProxy 本地文件代理并给出中文说明；
 * - 已就绪且媒体令牌/文件可恢复：直接恢复直连 URL（端口变化由重下状态机按新 URL 重下）；
 * - 令牌恢复失败或 LanPortal 在超时内未就绪：改走代理新 URL，不再对失效旧 URL 空转。
 */
public final class LanPortalRecoveryPolicy {

    public static final long PORTAL_READY_TIMEOUT_MS = 2500L;

    public static final String ACTION_DIRECT = "direct";
    public static final String ACTION_WAIT_PORTAL = "wait_portal";
    public static final String ACTION_FALLBACK_PROXY = "fallback_proxy";
    public static final String ACTION_FAIL = "fail";

    private LanPortalRecoveryPolicy() {}

    public static final class Plan {
        public final String action;
        public final String reason;

        Plan(String action, String reason) {
            this.action = action;
            this.reason = reason == null ? "" : reason;
        }

        public boolean isDirect() { return ACTION_DIRECT.equals(action); }
        public boolean isWait() { return ACTION_WAIT_PORTAL.equals(action); }
        public boolean isFallback() { return ACTION_FALLBACK_PROXY.equals(action); }
        public boolean isFail() { return ACTION_FAIL.equals(action); }
    }

    public static Plan decide(boolean direct, boolean enabled, boolean lowBattery,
                              boolean portalReady, boolean tokenRestored, boolean fileExists,
                              long waitElapsedMs) {
        if (!direct) {
            return new Plan(ACTION_FAIL, "非直连会话");
        }
        if (!fileExists) {
            return new Plan(ACTION_FAIL, "共享文件不存在，无法恢复直连投屏");
        }
        if (!enabled) {
            return new Plan(ACTION_FALLBACK_PROXY, "内网服务台未启用，已切换媒体代理恢复");
        }
        if (lowBattery) {
            return new Plan(ACTION_FALLBACK_PROXY, "低电保护中未启动内网服务台，已切换媒体代理恢复");
        }
        if (portalReady) {
            if (tokenRestored) {
                return new Plan(ACTION_DIRECT, "直连恢复");
            }
            return new Plan(ACTION_FALLBACK_PROXY, "内网服务台媒体令牌恢复失败，已切换媒体代理恢复");
        }
        if (waitElapsedMs >= PORTAL_READY_TIMEOUT_MS) {
            return new Plan(ACTION_FALLBACK_PROXY, "内网服务台未在超时内就绪，已切换媒体代理恢复");
        }
        return new Plan(ACTION_WAIT_PORTAL, "正在等待内网服务台就绪");
    }
}
