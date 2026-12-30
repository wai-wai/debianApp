package com.agentos.vmprobe;

/**
 * 3.5.144：低电保护的恢复判定（纯 JVM，可单测）。
 *
 * <p>3.5.143 真机暴露：2020 充电到 96% 仍停在低电保护里，需要人工点「一键恢复服务」；且旧判定
 * {@code charging || level >= threshold} 在刚插上电、电量还很低时就算 ready，容易反复抖动。
 * 现在统一为：<b>必须接通电源，且电量达到「阈值 + 滞回 5%」（封顶 100%）</b> 才允许自动/手动恢复。
 * 滞回避免在阈值附近刚停又立刻恢复。
 */
final class LowBatteryPolicy {
    static final int HYSTERESIS = 5;

    private LowBatteryPolicy() {
    }

    /** 恢复线：阈值 + 5%，封顶 100%。 */
    static int restoreLevel(int threshold) {
        int t = Math.max(1, Math.min(100, threshold));
        return Math.min(100, t + HYSTERESIS);
    }

    /** 是否满足恢复条件（充电中且电量达到恢复线）。 */
    static boolean restoreReady(boolean charging, int level, boolean present, int threshold) {
        if (!present || !charging || level < 0) return false;
        return level >= restoreLevel(threshold);
    }

    /** 是否应自动恢复（低电保护生效中且满足恢复条件）。 */
    static boolean autoRestore(boolean active, boolean charging, int level, boolean present, int threshold) {
        return active && restoreReady(charging, level, present, threshold);
    }

    /** 界面/日志用中文说明当前等待条件。 */
    static String waitingHint(int threshold) {
        return "接通电源且电量达到 " + restoreLevel(threshold) + "%（阈值 " + threshold + "% + 滞回 " + HYSTERESIS + "%）后自动恢复服务";
    }
}
