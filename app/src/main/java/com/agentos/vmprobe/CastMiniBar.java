package com.agentos.vmprobe;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * 3.5.140：全局迷你投屏控制条。
 *
 * <p>附着在 MainActivity 主界面容器顶部，只要 {@link CastService} 有活动会话就显示；
 * 会话结束立即隐藏。文案随 {@link CastService.Snapshot} 实时刷新：正在投屏 · 设备名 · 标题 ·
 * 状态/进度；提供暂停/继续、下一集（仅可切换时可用）、停止、打开控制。
 * 3.5.149：新增紧凑进度行（当前/总时长 + −10s/+10s），原有按钮行布局不变。
 * 3.5.155：胶囊化（大圆角、描边、浮起阴影），进度条可视化，按钮改为浅色药丸并加大触控面积，
 * 音量/静音/下一集独立一行，浅/深色跟随 UiDesign 主题。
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
        /** 3.5.168：投屏睡眠定时（设置/取消，仅当前活动会话按墙钟计时）。 */
        default void onSleepTimer() {}
        default void onSleepCancel() {}
        /** 3.5.171：迷你条快捷加时 15 分钟（仅墙钟定时显示）。 */
        default void onSleepExtend() {}
        /** 3.5.172：原生迷你条打开接收端画面与字幕设置。 */
        default void onCastPrefs() {}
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
    private final TextView btnSleep;
    private final TextView btnSleepExtend;
    private final TextView btnSleepCancel;
    private final TextView sleepLabel;
    private final LinearLayout sleepRow;
    /** 3.5.172：视频投屏的画质/字幕远程设置入口与当前状态。 */
    private final LinearLayout prefsRow;
    private final TextView btnCastPrefs;
    private final TextView castPrefsLabel;
    private final ProgressBar pb;
    private final Callbacks callbacks;
    private final int dimColor;
    private final int accentColor;

    public CastMiniBar(Context c, int bg, int textColor, int dimColor, int accentColor, Callbacks cb) {
        super(c);
        this.callbacks = cb;
        this.dimColor = dimColor;
        this.accentColor = accentColor;
        setOrientation(VERTICAL);
        setBackground(UiDesign.round(c, bg, UiDesign.LINE, 24));
        setElevation(dp(8));
        setPadding(dp(14), dp(11), dp(14), dp(10));
        setClipToOutline(false);

        LinearLayout mainRow = new LinearLayout(c);
        mainRow.setOrientation(HORIZONTAL);
        mainRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout textCol = new LinearLayout(c);
        textCol.setOrientation(VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        line1 = makeLabel(textColor, 13f, Typeface.BOLD);
        line2 = makeLabel(dimColor, 11f, Typeface.NORMAL);
        textCol.addView(line1, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        textCol.addView(line2, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        mainRow.addView(textCol, colLp);

        btnPause = makeButton("暂停", accentColor, v -> { if (callbacks != null) callbacks.onPauseToggle(); });
        btnOpen = makeButton("打开", accentColor, v -> { if (callbacks != null) callbacks.onOpen(); });
        btnStop = makeButton("停止", UiDesign.ERR, v -> { if (callbacks != null) callbacks.onStop(); });
        mainRow.addView(btnPause);
        mainRow.addView(btnOpen);
        mainRow.addView(btnStop);
        addView(mainRow, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // 3.5.155：可视化进度条（仅音视频且有时长时显示）
        pb = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgressTintList(ColorStateList.valueOf(accentColor));
        pb.setProgressBackgroundTintList(ColorStateList.valueOf(UiDesign.PANEL_HI));
        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, dp(4));
        pblp.topMargin = dp(8);
        addView(pb, pblp);

        // 3.5.155：音量/静音/下一集独立一行，药丸按钮更容易点到
        LinearLayout volRow = new LinearLayout(c);
        volRow.setOrientation(HORIZONTAL);
        volRow.setGravity(Gravity.CENTER_VERTICAL);
        volRow.setPadding(0, dp(4), 0, 0);
        btnVolDown = makeButton("音量−", accentColor, v -> { if (callbacks != null) callbacks.onVolumeDown(); });
        btnVolUp = makeButton("音量+", accentColor, v -> { if (callbacks != null) callbacks.onVolumeUp(); });
        btnMute = makeButton("静音", accentColor, v -> { if (callbacks != null) callbacks.onMuteToggle(); });
        btnNext = makeButton("下一集", accentColor, v -> { if (callbacks != null) callbacks.onNext(); });
        volRow.addView(btnVolDown, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        vlp.leftMargin = dp(6);
        volRow.addView(btnMute, vlp);
        LinearLayout.LayoutParams vlp2 = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        vlp2.leftMargin = dp(6);
        volRow.addView(btnVolUp, vlp2);
        LinearLayout.LayoutParams vlp3 = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        vlp3.leftMargin = dp(6);
        volRow.addView(btnNext, vlp3);
        addView(volRow, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // 3.5.149：紧凑进度行（不挤压原有暂停/下一集/停止/音量按钮布局）。
        seekRow = new LinearLayout(c);
        seekRow.setOrientation(HORIZONTAL);
        seekRow.setGravity(Gravity.CENTER_VERTICAL);
        seekRow.setPadding(0, dp(5), 0, 0);
        btnSeekBack = makeButton("−10s", accentColor, v -> { if (callbacks != null) callbacks.onSeekBack(); });
        btnSeekBack.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11f);
        btnSeekBack.setPadding(dp(10), dp(3), dp(10), dp(3));
        btnSeekFwd = makeButton("+10s", accentColor, v -> { if (callbacks != null) callbacks.onSeekForward(); });
        btnSeekFwd.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11f);
        btnSeekFwd.setPadding(dp(10), dp(3), dp(10), dp(3));
        seekLabel = makeLabel(dimColor, 11f, Typeface.NORMAL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        slp.leftMargin = dp(8);
        slp.rightMargin = dp(8);
        seekRow.addView(btnSeekBack);
        seekRow.addView(seekLabel, slp);
        seekRow.addView(btnSeekFwd);
        addView(seekRow, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // 3.5.168/3.5.171：睡眠定时行（按钮行与状态行分开，避免「定时停止 / +15 分钟 / 取消定时」和倒计时在手机上挤压）。
        sleepRow = new LinearLayout(c);
        sleepRow.setOrientation(VERTICAL);
        sleepRow.setPadding(0, dp(5), 0, 0);
        LinearLayout sleepBtns = new LinearLayout(c);
        sleepBtns.setOrientation(HORIZONTAL);
        sleepBtns.setGravity(Gravity.CENTER_VERTICAL);
        btnSleep = makeButton("定时停止", accentColor, v -> { if (callbacks != null) callbacks.onSleepTimer(); });
        btnSleep.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11f);
        btnSleep.setPadding(dp(10), dp(3), dp(10), dp(3));
        btnSleepExtend = makeButton("+15 分钟", accentColor, v -> { if (callbacks != null) callbacks.onSleepExtend(); });
        btnSleepExtend.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11f);
        btnSleepExtend.setPadding(dp(10), dp(3), dp(10), dp(3));
        btnSleepExtend.setVisibility(GONE);
        btnSleepCancel = makeButton("取消定时", UiDesign.WARN, v -> { if (callbacks != null) callbacks.onSleepCancel(); });
        btnSleepCancel.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11f);
        btnSleepCancel.setPadding(dp(10), dp(3), dp(10), dp(3));
        sleepBtns.addView(btnSleep);
        sleepBtns.addView(btnSleepExtend);
        sleepBtns.addView(btnSleepCancel);
        sleepRow.addView(sleepBtns, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        sleepLabel = makeLabel(dimColor, 11f, Typeface.NORMAL);
        LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        slp2.topMargin = dp(4);
        sleepRow.addView(sleepLabel, slp2);
        addView(sleepRow, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // 3.5.172：视频投屏专用「画面与字幕」行（图片/音频与无会话隐藏）。
        prefsRow = new LinearLayout(c);
        prefsRow.setOrientation(VERTICAL);
        prefsRow.setPadding(0, dp(5), 0, 0);
        btnCastPrefs = makeButton("画面与字幕", accentColor, v -> { if (callbacks != null) callbacks.onCastPrefs(); });
        btnCastPrefs.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11f);
        btnCastPrefs.setPadding(dp(10), dp(3), dp(10), dp(3));
        LinearLayout prefsBtns = new LinearLayout(c);
        prefsBtns.setOrientation(HORIZONTAL);
        prefsBtns.addView(btnCastPrefs);
        prefsRow.addView(prefsBtns, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        castPrefsLabel = makeLabel(dimColor, 11f, Typeface.NORMAL);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(4);
        prefsRow.addView(castPrefsLabel, plp);
        prefsRow.setVisibility(GONE);
        addView(prefsRow, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        setVisibility(GONE);
    }

    /** 3.5.172：由 MainActivity 的轮询/提交结果刷新迷你条中的接收端设置状态。 */
    public void setCastPrefsStatus(String text, boolean error) {
        if (castPrefsLabel == null) return;
        castPrefsLabel.setText(text == null ? "" : text);
        castPrefsLabel.setTextColor(error ? UiDesign.WARN : dimColor);
    }

    private TextView makeLabel(int color, float spUnits, int style) {
        TextView t = new TextView(getContext());
        t.setTextColor(color);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, spUnits);
        t.setTypeface(Typeface.DEFAULT, style);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private GradientDrawable pill(int color) {
        int fill = color == UiDesign.ERR ? UiDesign.ERR_SOFT
                : (color == accentColor ? UiDesign.ACCENT_SOFT : UiDesign.PANEL_HI);
        return UiDesign.round(getContext(), fill, color == UiDesign.ERR ? color : 0, 999);
    }

    private TextView makeButton(String label, int color, OnClickListener l) {
        TextView b = new TextView(getContext());
        b.setText(label);
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f);
        b.setTextColor(color);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setMinHeight(dp(48));
        b.setMinWidth(dp(48));
        b.setPadding(dp(11), dp(7), dp(11), dp(7));
        b.setOnClickListener(l);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(UiDesign.LIGHT ? 0x1F0F172A : 0x2EFFFFFF),
                pill(color), null));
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
            line2.setTextColor(UiDesign.WARN);
        } else if (s.restoring) {
            line1.setText("正在恢复上次投屏…");
            line2.setText("正在恢复上次投屏…");
            line2.setTextColor(UiDesign.WARN);
        } else if (s.reconnecting) {
            long remain = s.reconnectRemainMs / 1000;
            line2.setText("连接中断，正在重连…" + (remain > 0 ? "（约 " + remain + "s）" : ""));
            line2.setTextColor(UiDesign.WARN);
        } else if (!TextUtils.isEmpty(s.chainMessage)) {
            // 3.5.154：后台自动连播链状态（「后台自动连播中 · 下一集 …」/「后台自动连播已停止：原因」）。
            line2.setText(s.chainMessage);
            line2.setTextColor(s.chainStopped ? UiDesign.ERR : UiDesign.WARN);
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

        // 3.5.155：进度条随播放位置/待确认 seek 位置刷新
        boolean showPb = !isImage && s.durMs > 0
                && !s.restoring && !s.restoringPrefetch && !s.reconnecting;
        pb.setVisibility(showPb ? VISIBLE : GONE);
        if (showPb) {
            long showPos = (s.seekPending && s.seekPendingTargetMs >= 0) ? s.seekPendingTargetMs : s.posMs;
            int pct = (int) Math.min(100, Math.max(0, 100L * showPos / s.durMs));
            pb.setProgress(pct);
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
                seekLabel.setTextColor(UiDesign.ERR);
            } else if (s.seekPending && s.seekPendingTargetMs >= 0) {
                seekTxt = "已跳转到 " + CastSeekPolicy.formatShort(s.seekPendingTargetMs) + "，等待接收端确认…";
                seekLabel.setTextColor(UiDesign.WARN);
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
        boolean isVideo = CastReceiverPrefsPolicy.isVideoCast(true, s.mime, "");
        prefsRow.setVisibility(isVideo ? VISIBLE : GONE);
        // 3.5.168/3.5.169：睡眠定时状态与取消按钮（时长模式倒计时来自持久化截止时间；本集播完模式固定提示）。
        btnSleepExtend.setVisibility(GONE);
        if (s.sleepTimerActive && (s.sleepEndOfItem || CastSleepTimerPolicy.isEndOfItemMode(s.sleepMode))) {
            sleepLabel.setText(CastSleepTimerPolicy.END_OF_ITEM_STATUS);
            sleepLabel.setTextColor(UiDesign.WARN);
            btnSleepCancel.setText("取消定时");
            btnSleepCancel.setVisibility(VISIBLE);
        } else if (s.sleepTimerActive && s.sleepDeadlineMs > 0) {
            long now = System.currentTimeMillis();
            sleepLabel.setText(CastSleepTimerPolicy.statusText(s.sleepDeadlineMs, now));
            sleepLabel.setTextColor(UiDesign.WARN);
            btnSleepExtend.setVisibility(VISIBLE);
            btnSleepCancel.setText("取消定时");
            btnSleepCancel.setVisibility(VISIBLE);
        } else {
            sleepLabel.setText("");
            sleepLabel.setTextColor(dimColor);
            btnSleepCancel.setVisibility(GONE);
        }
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
