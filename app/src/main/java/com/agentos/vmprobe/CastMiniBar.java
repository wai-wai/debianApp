package com.agentos.vmprobe;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 3.5.140：全局迷你投屏控制条。
 *
 * <p>附着在 MainActivity 主界面容器顶部，只要 {@link CastService} 有活动会话就显示；
 * 会话结束立即隐藏。文案随 {@link CastService.Snapshot} 实时刷新：正在投屏 · 设备名 · 标题 ·
 * 状态/进度；提供暂停/继续、下一集（仅可切换时可用）、停止、打开控制。离开页面/切 Tab 不影响会话。
 * 3.5.149：新增紧凑进度行（当前/总时长 + −10s/+10s），原有按钮行布局不变。
 */
public class CastMiniBar extends LinearLayout {

    /** 控制回调（由 MainActivity 接到 CastService 现有方法）。 */
    public interface Callbacks {
        void onPauseToggle();
        void onNext();
        void onStop();
        void onOpen();
        /** 3.5.148：迷你条远程音量/静音快捷操作（作用于接收端 RenderingControl）。 */
        default void onVolumeDown() {}
        default void onVolumeUp() {}
        default void onMuteToggle() {}
        /** 3.5.149：迷你条快退/快进 10 秒（作用于接收端 AVTransport Seek）。 */
        default void onSeekBack() {}
        default void onSeekForward() {}
    }

    private final TextView line1;
    private final TextView line2;
    private final TextView btnPause;
    private final TextView btnNext;
    private final TextView btnStop;
    private final TextView btnOpen;
    private final TextView btnVolDown;
    private final TextView btnVolUp;
    private final TextView btnMute;
    private final TextView btnSeekBack;
    private final TextView btnSeekFwd;
    private final TextView seekLabel;
    private final LinearLayout seekRow;
    private final Callbacks callbacks;
    private final int dimColor;
    private final int accentColor;

    public CastMiniBar(Context c, int bg, int textColor, int dimColor, int accentColor, Callbacks cb) {
        super(c);
        this.callbacks = cb;
        this.dimColor = dimColor;
        this.accentColor = accentColor;
        setOrientation(VERTICAL);
        int padH = dp(12);
        int padV = dp(8);
        setPadding(padH, padV, padH, padV);
        GradientDrawable bgDraw = new GradientDrawable();
        bgDraw.setColor(bg);
        bgDraw.setCornerRadius(dp(12));
        setBackground(bgDraw);
        setElevation(dp(4));

        LinearLayout mainRow = new LinearLayout(c);
        mainRow.setOrientation(HORIZONTAL);
        mainRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout textCol = new LinearLayout(c);
        textCol.setOrientation(VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        line1 = makeLabel(textColor, sp(13), Typeface.BOLD);
        line2 = makeLabel(dimColor, sp(11), Typeface.NORMAL);
        textCol.addView(line1, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        textCol.addView(line2, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        mainRow.addView(textCol, colLp);

        btnPause = makeButton("暂停", accentColor, v -> { if (callbacks != null) callbacks.onPauseToggle(); });
        btnVolDown = makeButton("音量−", accentColor, v -> { if (callbacks != null) callbacks.onVolumeDown(); });
        btnMute = makeButton("静音", accentColor, v -> { if (callbacks != null) callbacks.onMuteToggle(); });
        btnVolUp = makeButton("音量+", accentColor, v -> { if (callbacks != null) callbacks.onVolumeUp(); });
        btnNext = makeButton("下一集", accentColor, v -> { if (callbacks != null) callbacks.onNext(); });
        btnStop = makeButton("停止", Color.parseColor("#F2555A"), v -> { if (callbacks != null) callbacks.onStop(); });
        btnOpen = makeButton("打开", accentColor, v -> { if (callbacks != null) callbacks.onOpen(); });
        mainRow.addView(btnPause);
        mainRow.addView(btnVolDown);
        mainRow.addView(btnMute);
        mainRow.addView(btnVolUp);
        mainRow.addView(btnNext);
        mainRow.addView(btnOpen);
        mainRow.addView(btnStop);
        addView(mainRow, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // 3.5.149：紧凑进度行（不挤压原有暂停/下一集/停止/音量按钮布局）。
        seekRow = new LinearLayout(c);
        seekRow.setOrientation(HORIZONTAL);
        seekRow.setGravity(Gravity.CENTER_VERTICAL);
        seekRow.setPadding(0, dp(4), 0, 0);
        btnSeekBack = makeButton("−10s", accentColor, v -> { if (callbacks != null) callbacks.onSeekBack(); });
        btnSeekBack.setTextSize(sp(11));
        btnSeekBack.setPadding(dp(8), dp(3), dp(8), dp(3));
        btnSeekFwd = makeButton("+10s", accentColor, v -> { if (callbacks != null) callbacks.onSeekForward(); });
        btnSeekFwd.setTextSize(sp(11));
        btnSeekFwd.setPadding(dp(8), dp(3), dp(8), dp(3));
        seekLabel = makeLabel(dimColor, sp(11), Typeface.NORMAL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        slp.leftMargin = dp(6);
        seekRow.addView(btnSeekBack);
        seekRow.addView(seekLabel, slp);
        seekRow.addView(btnSeekFwd);
        addView(seekRow, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        setVisibility(GONE);
    }

    private TextView makeLabel(int color, float sp, int style) {
        TextView t = new TextView(getContext());
        t.setTextColor(color);
        t.setTextSize(sp);
        t.setTypeface(Typeface.DEFAULT, style);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private TextView makeButton(String label, int color, OnClickListener l) {
        TextView b = new TextView(getContext());
        b.setText(label);
        b.setTextSize(sp(12));
        b.setTextColor(color);
        b.setGravity(Gravity.CENTER);
        int padX = dp(10);
        int padY = dp(6);
        b.setPadding(padX, padY, padX, padY);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    /** 用最新快照刷新；snapshot 为 null / 非活动时隐藏整条浮条。 */
    public void apply(CastService.Snapshot s) {
        if (s == null || !s.active) {
            setVisibility(GONE);
            return;
        }
        setVisibility(VISIBLE);
        String dev = TextUtils.isEmpty(s.deviceName) ? "" : s.deviceName;
        String title = TextUtils.isEmpty(s.title) ? "投屏中" : s.title;
        line1.setText((TextUtils.isEmpty(dev) ? "正在投屏" : "正在投屏 · " + dev) + " · " + title);

        boolean isImage = s.mime != null && s.mime.toLowerCase(java.util.Locale.ROOT).startsWith("image/");
        int volVis = isImage ? GONE : VISIBLE;
        btnVolDown.setVisibility(volVis);
        btnMute.setVisibility(volVis);
        btnVolUp.setVisibility(volVis);
        btnMute.setText(s.muted ? "取消静音" : "静音");
        String volText = CastVolumePolicy.statusLabel(s.volume, s.volumeKnown, s.muted,
                s.canVolume, s.volumeError);
        if (!isImage && !s.canVolume && (s.volumeError == null || s.volumeError.isEmpty())) {
            btnVolDown.setAlpha(0.4f);
            btnMute.setAlpha(0.4f);
            btnVolUp.setAlpha(0.4f);
        } else {
            btnVolDown.setAlpha(1f);
            btnMute.setAlpha(1f);
            btnVolUp.setAlpha(1f);
        }
        if (s.restoringPrefetch) {
            line1.setText("正在恢复预载");
            line2.setText("正在恢复预载");
            line2.setTextColor(Color.parseColor("#F0B429"));
        } else if (s.restoring) {
            line1.setText("正在恢复上次投屏…");
            line2.setText("正在恢复上次投屏…");
            line2.setTextColor(Color.parseColor("#F0B429"));
        } else if (s.reconnecting) {
            long remain = s.reconnectRemainMs / 1000;
            line2.setText("连接中断，正在重连…" + (remain > 0 ? "（约 " + remain + "s）" : ""));
            line2.setTextColor(Color.parseColor("#F0B429"));
        } else if (!TextUtils.isEmpty(s.chainMessage)) {
            // 3.5.154：后台自动连播链状态（「后台自动连播中 · 下一集 …」/「后台自动连播已停止：原因」）。
            line2.setText(s.chainMessage);
            line2.setTextColor(Color.parseColor(s.chainStopped ? "#F2555A" : "#F0B429"));
        } else {
            String st = statusText(s);
            if (!isImage && s.durMs > 0) {
                long showPos = (s.seekPending && s.seekPendingTargetMs >= 0) ? s.seekPendingTargetMs : s.posMs;
                st += " " + CastSeekPolicy.formatShort(showPos) + " / " + CastSeekPolicy.formatShort(s.durMs);
            }
            if (!isImage) st += " · " + volText;
            line2.setText(st);
            line2.setTextColor(dimColor);
        }

        // 3.5.149：紧凑进度显示与 −10s/+10s；图片或未知时长禁用。
        boolean canSeek = !isImage && s.canSeek && s.durMs > 0;
        boolean showSeek = !isImage && (canSeek || s.durMs > 0 || s.seekPending
                || (s.seekError != null && !s.seekError.isEmpty()));
        seekRow.setVisibility(showSeek ? VISIBLE : GONE);
        if (showSeek) {
            btnSeekBack.setAlpha(canSeek ? 1f : 0.4f);
            btnSeekFwd.setAlpha(canSeek ? 1f : 0.4f);
            btnSeekBack.setEnabled(canSeek);
            btnSeekFwd.setEnabled(canSeek);
            String seekTxt;
            if (s.seekError != null && !s.seekError.isEmpty()) {
                seekTxt = s.seekError;
                seekLabel.setTextColor(Color.parseColor("#F2555A"));
            } else if (s.seekPending && s.seekPendingTargetMs >= 0) {
                seekTxt = "已跳转到 " + CastSeekPolicy.formatShort(s.seekPendingTargetMs) + "，等待接收端确认…";
                seekLabel.setTextColor(Color.parseColor("#F0B429"));
            } else if (!canSeek) {
                seekTxt = s.durMs > 0 ? "当前不可调整进度" : "未知时长，暂不可拖动进度";
                seekLabel.setTextColor(dimColor);
            } else {
                seekTxt = CastSeekPolicy.formatShort(s.posMs) + " / " + CastSeekPolicy.formatShort(s.durMs)
                        + " · 快退/快进 10 秒";
                seekLabel.setTextColor(dimColor);
            }
            seekLabel.setText(seekTxt);
        }

        boolean paused = "PAUSED_PLAYBACK".equals(upper(s.state));
        btnPause.setText(paused ? "继续" : "暂停");
        btnPause.setAlpha(s.canPause ? 1f : 0.4f);
        btnNext.setVisibility(s.hasNext ? VISIBLE : GONE);
        btnNext.setAlpha(s.hasNext ? 1f : 0.4f);
        btnOpen.setTextColor(accentColor);
    }

    private String statusText(CastService.Snapshot s) {
        String st = upper(s.state);
        String base;
        switch (st) {
            case "PLAYING": base = "正在播放"; break;
            case "PAUSED_PLAYBACK": base = "已暂停"; break;
            case "TRANSITIONING": base = "切换中"; break;
            case "STOPPED": base = "已停止"; break;
            case "NO_MEDIA_PRESENT": base = "无媒体"; break;
            default: base = TextUtils.isEmpty(s.state) ? "投屏中" : s.state;
        }
        if (s.durMs > 0 && s.posMs >= 0) {
            int pct = (int) Math.min(100, Math.max(0, 100 * s.posMs / s.durMs));
            return base + " " + pct + "%";
        }
        return base;
    }

    private static String upper(String v) {
        return v == null ? "" : v.toUpperCase(java.util.Locale.ROOT);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private int sp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().scaledDensity);
    }
}
