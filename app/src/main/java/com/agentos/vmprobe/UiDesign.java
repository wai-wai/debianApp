package com.agentos.vmprobe;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 3.5.155 统一设计系统（纯 framework 实现，离线可用、不新增依赖）。
 *
 * <p>集中管理浅色/深色双主题配色、圆角、间距、字号与状态色；所有新增图标走
 * {@code res/drawable/ic_ui_*.xml} vector drawable。菜单统一为圆角底部卡片式 Sheet，
 * 危险操作使用错误色并在执行前二次确认。
 */
final class UiDesign {

    private UiDesign() {}

    // ---- 色板（apply 时整体切换；MainActivity 的旧字段也从这里取值） ----
    static int BG = 0xFF0A0E14;
    static int PANEL = 0xFF131A24;
    static int PANEL_HI = 0xFF1B2432;
    static int SURFACE_LOW = 0xFF0F151E;
    static int LINE = 0xFF263140;
    static int TEXT = 0xFFF1F5FA;
    static int DIM = 0xFF95A3B8;
    static int ACCENT = 0xFF6C9BFF;
    static int OK = 0xFF35C98A;
    static int ERR = 0xFFFF6B70;
    static int WARN = 0xFFF3BB46;
    static int PRIMARY = 0xFF2F6BFF;
    static int ACCENT_SOFT = 0xFF1A2A4A;
    static int OK_SOFT = 0xFF133226;
    static int ERR_SOFT = 0xFF3A1F24;
    static int WARN_SOFT = 0xFF392C18;
    static int SCRIM = 0x99000000;
    static boolean LIGHT = false;

    // ---- 尺寸体系 ----
    static final int R_CARD = 18;
    static final int R_SMALL = 14;
    static final int R_BTN = 12;
    static final int R_SHEET = 22;
    static final int R_PILL = 999;
    static final int TOUCH_MIN = 48;
    static final int S1 = 4;
    static final int S2 = 8;
    static final int S3 = 12;
    static final int S4 = 16;
    static final int S5 = 24;

    static void apply(boolean light) {
        LIGHT = light;
        if (light) {
            BG = 0xFFF4F6FB;
            PANEL = 0xFFFFFFFF;
            PANEL_HI = 0xFFEEF2F8;
            SURFACE_LOW = 0xFFF8FAFD;
            LINE = 0xFFE2E8F0;
            TEXT = 0xFF0F172A;
            DIM = 0xFF64748B;
            ACCENT = 0xFF3468F5;
            OK = 0xFF12A36A;
            ERR = 0xFFE5484D;
            WARN = 0xFFB7790B;
            PRIMARY = 0xFF2F63F0;
            ACCENT_SOFT = 0xFFE8EFFF;
            OK_SOFT = 0xFFE3F6EE;
            ERR_SOFT = 0xFFFDECEC;
            WARN_SOFT = 0xFFFFF4DF;
            SCRIM = 0x660B1220;
        } else {
            BG = 0xFF0A0E14;
            PANEL = 0xFF131A24;
            PANEL_HI = 0xFF1B2432;
            SURFACE_LOW = 0xFF0F151E;
            LINE = 0xFF263140;
            TEXT = 0xFFF1F5FA;
            DIM = 0xFF95A3B8;
            ACCENT = 0xFF6C9BFF;
            OK = 0xFF35C98A;
            ERR = 0xFFFF6B70;
            WARN = 0xFFF3BB46;
            PRIMARY = 0xFF2F6BFF;
            ACCENT_SOFT = 0xFF1A2A4A;
            OK_SOFT = 0xFF133226;
            ERR_SOFT = 0xFF3A1F24;
            WARN_SOFT = 0xFF392C18;
            SCRIM = 0x99000000;
        }
    }

    static int softFor(int color) {
        if (color == OK) return OK_SOFT;
        if (color == ERR) return ERR_SOFT;
        if (color == WARN) return WARN_SOFT;
        if (color == ACCENT || color == PRIMARY) return ACCENT_SOFT;
        return PANEL_HI;
    }

    static int dp(Context c, float v) {
        return Math.round(c.getResources().getDisplayMetrics().density * v);
    }

    static GradientDrawable round(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, dp(c, 1)), stroke);
        return g;
    }

    static GradientDrawable topRound(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        float r = dp(c, radiusDp);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        if (stroke != 0) g.setStroke(Math.max(1, dp(c, 1)), stroke);
        return g;
    }

    static Drawable pressable(Context c, GradientDrawable content) {
        int ripple = LIGHT ? 0x1F0F172A : 0x2EFFFFFF;
        return new RippleDrawable(ColorStateList.valueOf(ripple), content, null);
    }

    static Drawable icon(Context c, int resId, int color, int sizeDp) {
        try {
            Drawable d = c.getResources().getDrawable(resId, null).mutate();
            d.setTint(color);
            int px = dp(c, sizeDp);
            d.setBounds(0, 0, px, px);
            return d;
        } catch (Throwable t) {
            return Icons.of(c, Icons.BOX, color, sizeDp);
        }
    }

    /** 旧 Icons 编号 → 新 vector drawable（导航/卡片/空态统一用 XML 矢量图标）。 */
    static int iconResForKind(int kind) {
        switch (kind) {
            case Icons.HOME: return R.drawable.ic_ui_home;
            case Icons.GRID: return R.drawable.ic_ui_grid;
            case Icons.LIST: return R.drawable.ic_ui_tasks;
            case Icons.FILE: return R.drawable.ic_ui_files;
            case Icons.DOTS: return R.drawable.ic_ui_more;
            case Icons.CODE: return R.drawable.ic_ui_code;
            case Icons.WRENCH: return R.drawable.ic_ui_tools;
            case Icons.BRANCH: return R.drawable.ic_ui_peers;
            case Icons.BOX: return R.drawable.ic_ui_pkg;
            case Icons.SLIDERS: return R.drawable.ic_ui_settings;
            case Icons.GLOBE: return R.drawable.ic_ui_web;
            case Icons.CMD: return R.drawable.ic_ui_terminal;
            case Icons.TERM: return R.drawable.ic_ui_terminal;
            case Icons.SAVE: return R.drawable.ic_ui_backup;
            case Icons.BROOM: return R.drawable.ic_ui_broom;
            case Icons.GAUGE: return R.drawable.ic_ui_check;
            case Icons.CHEVRON: return R.drawable.ic_ui_chevron;
            case Icons.PLUG: return R.drawable.ic_ui_services;
            case Icons.CLOCK: return R.drawable.ic_ui_clock;
            case Icons.SHIELD: return R.drawable.ic_ui_shield;
            case Icons.ARROW_OUT: return R.drawable.ic_ui_detail;
            default: return R.drawable.ic_ui_pkg;
        }
    }

    static int iconResForGlyph(String glyph) {
        return iconResForKind(Icons.kindFor(glyph));
    }

    /** 按中文动作名配一个 vector 图标；没有匹配的返回 0。 */
    static int iconForLabel(String label) {
        if (label == null) return 0;
        String s = label;
        if (s.contains("删除") || s.contains("清空") || s.contains("去掉") || s.contains("卸")) return R.drawable.ic_ui_delete;
        if (s.contains("复制")) return R.drawable.ic_ui_copy;
        if (s.contains("日志") || s.contains("输出")) return R.drawable.ic_ui_log;
        if (s.contains("重启") || s.contains("重新启动") || s.contains("重跑") || s.contains("重试") || s.contains("刷新")) return R.drawable.ic_ui_restart;
        if (s.contains("停止") || s.contains("停下") || s.contains("取消")) return R.drawable.ic_ui_stop;
        if (s.contains("启动") || s.contains("打开") || s.contains("运行") || s.contains("播放") || s.contains("继续")) return R.drawable.ic_ui_play;
        if (s.contains("终端") || s.contains("脚本") || s.contains("命令")) return R.drawable.ic_ui_terminal;
        if (s.contains("投屏")) return R.drawable.ic_ui_cast;
        if (s.contains("音量") || s.contains("静音")) return R.drawable.ic_ui_volume;
        if (s.contains("设置") || s.contains("主题") || s.contains("阈值")) return R.drawable.ic_ui_settings;
        if (s.contains("详情") || s.contains("说明") || s.contains("详情页") || s.contains("为什么")) return R.drawable.ic_ui_detail;
        if (s.contains("体检") || s.contains("自检") || s.contains("检查")) return R.drawable.ic_ui_check;
        if (s.contains("清理") || s.contains("瘦身") || s.contains("清掉")) return R.drawable.ic_ui_broom;
        if (s.contains("备份") || s.contains("快照") || s.contains("导出") || s.contains("恢复")) return R.drawable.ic_ui_backup;
        if (s.contains("文件") || s.contains("目录")) return R.drawable.ic_ui_files;
        if (s.contains("设备") || s.contains("多机")) return R.drawable.ic_ui_devices;
        if (s.contains("网络") || s.contains("测网") || s.contains("地址") || s.contains("网页") || s.contains("网站")) return R.drawable.ic_ui_network;
        if (s.contains("安装") || s.contains("商店") || s.contains("软件包")) return R.drawable.ic_ui_store;
        if (s.contains("添加") || s.contains("新建")) return R.drawable.ic_ui_add;
        if (s.contains("历史")) return R.drawable.ic_ui_history;
        return 0;
    }

    static void setIcon(TextView t, int resId, int color, int sizeDp, boolean atEnd) {
        if (t == null || resId == 0) return;
        Drawable d = icon(t.getContext(), resId, color, sizeDp);
        t.setCompoundDrawablePadding(dp(t.getContext(), 6));
        if (atEnd) t.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, d, null);
        else t.setCompoundDrawablesRelativeWithIntrinsicBounds(d, null, null, null);
    }

    static void setIcon(ImageView iv, int resId, int color) {
        if (iv == null) return;
        iv.setImageDrawable(icon(iv.getContext(), resId, color, 24));
        iv.setScaleType(ImageView.ScaleType.CENTER);
    }

    // ---- Sheet / 确认框 ----

    static final class Row {
        String group;
        int iconRes;
        String title;
        String sub;
        boolean danger;
        boolean enabled;
        Runnable action;

        Row(String group, int iconRes, String title, String sub, boolean danger, boolean enabled, Runnable action) {
            this.group = group;
            this.iconRes = iconRes;
            this.title = title;
            this.sub = sub;
            this.danger = danger;
            this.enabled = enabled;
            this.action = action;
        }
    }

    static Row row(String group, int iconRes, String title, String sub, boolean danger, Runnable action) {
        return new Row(group, iconRes, title, sub, danger, true, action);
    }

    static Row disabled(String group, int iconRes, String title, String sub) {
        return new Row(group, iconRes, title, sub, false, false, null);
    }

    static Row danger(String group, int iconRes, String title, String sub, Runnable action) {
        return new Row(group, iconRes, title, sub, true, true, action);
    }

    /** 统一样式的圆角底部 Sheet：分组标题 + 图标 + 主文案 + 说明副文案 + 危险操作红色。 */
    static void showSheet(Activity a, String title, String subtitle, Row... rows) {
        if (a == null || a.isFinishing() || rows == null || rows.length == 0) return;
        final Dialog dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout outer = new LinearLayout(a);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(a, 10), 0, dp(a, 10), dp(a, 12));

        LinearLayout sheet = new LinearLayout(a);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(round(a, PANEL, LINE, R_SHEET));
        sheet.setElevation(dp(a, 12));
        sheet.setPadding(dp(a, 16), dp(a, 10), dp(a, 16), dp(a, 12));

        View handle = new View(a);
        handle.setBackground(round(a, LINE, 0, R_PILL));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(a, 40), dp(a, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = dp(a, 10);
        sheet.addView(handle, hlp);

        if (!TextUtils.isEmpty(title)) {
            TextView tv = new TextView(a);
            tv.setText(title);
            tv.setTextColor(TEXT);
            tv.setTextSize(17f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            sheet.addView(tv);
        }
        if (!TextUtils.isEmpty(subtitle)) {
            TextView tv = new TextView(a);
            tv.setText(subtitle);
            tv.setTextColor(DIM);
            tv.setTextSize(12f);
            tv.setPadding(0, dp(a, 3), 0, dp(a, 4));
            tv.setMaxLines(2);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            sheet.addView(tv);
        }

        ScrollView sc = new ScrollView(a);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        sc.addView(list, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        String lastGroup = null;
        boolean first = true;
        for (final Row r : rows) {
            if (r == null) continue;
            if (!TextUtils.isEmpty(r.group) && !r.group.equals(lastGroup)) {
                lastGroup = r.group;
                TextView g = new TextView(a);
                g.setText(r.group);
                g.setTextColor(DIM);
                g.setTextSize(11f);
                g.setTypeface(Typeface.DEFAULT_BOLD);
                g.setLetterSpacing(0.06f);
                g.setPadding(dp(a, 4), first ? dp(a, 6) : dp(a, 14), dp(a, 4), dp(a, 5));
                list.addView(g);
            }
            first = false;
            LinearLayout item = new LinearLayout(a);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setMinimumHeight(dp(a, 56));
            item.setPadding(dp(a, 8), dp(a, 8), dp(a, 8), dp(a, 8));
            item.setBackground(pressable(a, round(a, 0, 0, R_SMALL)));
            item.setAlpha(r.enabled ? 1f : 0.42f);

            int fg = r.danger ? ERR : (r.enabled ? TEXT : DIM);
            ImageView ic = new ImageView(a);
            int iconRes = r.iconRes != 0 ? r.iconRes
                    : (r.danger ? R.drawable.ic_ui_delete : R.drawable.ic_ui_detail);
            ic.setImageDrawable(icon(a, iconRes, r.danger ? ERR : ACCENT, 20));
            ic.setScaleType(ImageView.ScaleType.CENTER);
            ic.setBackground(round(a, r.danger ? ERR_SOFT : PANEL_HI, 0, R_BTN));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(a, 38), dp(a, 38));
            ilp.rightMargin = dp(a, 12);
            item.addView(ic, ilp);

            LinearLayout col = new LinearLayout(a);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView tt = new TextView(a);
            tt.setText(r.title == null ? "" : r.title);
            tt.setTextColor(fg);
            tt.setTextSize(14.5f);
            tt.setTypeface(Typeface.DEFAULT_BOLD);
            tt.setSingleLine(true);
            tt.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(tt);
            if (!TextUtils.isEmpty(r.sub)) {
                TextView st = new TextView(a);
                st.setText(r.sub);
                st.setTextColor(r.danger ? ERR : DIM);
                st.setTextSize(11.5f);
                st.setSingleLine(true);
                st.setEllipsize(TextUtils.TruncateAt.END);
                st.setPadding(0, dp(a, 2), 0, 0);
                col.addView(st);
            }
            item.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            ImageView chev = new ImageView(a);
            chev.setImageDrawable(icon(a, R.drawable.ic_ui_chevron, r.danger ? ERR : DIM, 16));
            chev.setScaleType(ImageView.ScaleType.CENTER);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(a, 16), dp(a, 16));
            clp.leftMargin = dp(a, 6);
            item.addView(chev, clp);

            item.setOnClickListener(v -> {
                if (!r.enabled) return;
                try { dlg.dismiss(); } catch (Throwable ignored) {}
                if (r.action != null) r.action.run();
            });
            list.addView(item, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        sheet.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(a, 4);
        // ScrollView with weight inside WRAP_CONTENT sheet: cap height via max height is not direct,
        // so use a reasonable fixed maximum height (content still wraps for few rows by list padding).
        sheet.removeView(sc);
        int maxH = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.72f);
        int rowCount = 0, groupCount = 0;
        String gprev = null;
        for (Row r : rows) {
            if (r == null) continue;
            rowCount++;
            if (!TextUtils.isEmpty(r.group) && !r.group.equals(gprev)) { groupCount++; gprev = r.group; }
        }
        int desiredH = dp(a, rowCount * 56 + groupCount * 30 + 12);
        sc.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.min(maxH, desiredH)));
        sheet.addView(sc);

        TextView cancel = new TextView(a);
        cancel.setText("取消");
        cancel.setTextColor(TEXT);
        cancel.setTextSize(14f);
        cancel.setTypeface(Typeface.DEFAULT_BOLD);
        cancel.setGravity(Gravity.CENTER);
        cancel.setMinHeight(dp(a, TOUCH_MIN));
        cancel.setPadding(dp(a, 10), dp(a, 12), dp(a, 10), dp(a, 12));
        cancel.setBackground(pressable(a, round(a, PANEL_HI, LINE, R_BTN)));
        cancel.setOnClickListener(v -> dlg.dismiss());
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cancelLp.topMargin = dp(a, 10);
        sheet.addView(cancel, cancelLp);

        outer.addView(sheet, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        dlg.setContentView(outer);
        configureWindow(dlg, a, Gravity.BOTTOM, 0.52f);
        try { dlg.show(); } catch (Throwable ignored) {}
    }

    /** 简单字符串列表菜单统一转成 Sheet（保留原 items 文案与点击下标语义）。 */
    static void showListSheet(Activity a, String title, String[] items, android.content.DialogInterface.OnClickListener l) {
        if (a == null || items == null) return;
        Row[] rows = new Row[items.length];
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            String it = items[i] == null ? "" : items[i];
            boolean danger = it.contains("删除") || it.contains("清空") || it.contains("去掉") || it.contains("卸掉");
            rows[i] = new Row("请选择", iconForLabel(it) != 0 ? iconForLabel(it) : R.drawable.ic_ui_detail,
                    it, "", danger, true, () -> {
                        if (l != null) l.onClick(null, idx);
                    });
        }
        showSheet(a, title, "", rows);
    }

    /** 统一二次确认框：危险操作用错误色按钮；文案与调用方传入一致。 */
    static void confirm(Activity a, String title, String msg, String positive, String negative,
                        boolean danger, Runnable onOk) {
        if (a == null || a.isFinishing()) return;
        final Dialog dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout outer = new LinearLayout(a);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(a, 24), dp(a, 12), dp(a, 24), dp(a, 12));
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(a, PANEL, LINE, R_SHEET));
        card.setElevation(dp(a, 12));
        card.setPadding(dp(a, 20), dp(a, 20), dp(a, 20), dp(a, 16));

        ImageView ic = new ImageView(a);
        ic.setImageDrawable(icon(a, danger ? R.drawable.ic_ui_warning : R.drawable.ic_ui_detail, danger ? ERR : ACCENT, 24));
        ic.setScaleType(ImageView.ScaleType.CENTER);
        ic.setBackground(round(a, danger ? ERR_SOFT : ACCENT_SOFT, 0, R_BTN));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(a, 46), dp(a, 46));
        ilp.bottomMargin = dp(a, 14);
        card.addView(ic, ilp);

        TextView tt = new TextView(a);
        tt.setText(title == null ? "" : title);
        tt.setTextColor(TEXT);
        tt.setTextSize(17f);
        tt.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(tt);

        if (!TextUtils.isEmpty(msg)) {
            TextView body = new TextView(a);
            body.setText(msg);
            body.setTextColor(DIM);
            body.setTextSize(13f);
            body.setLineSpacing(dp(a, 3), 1f);
            body.setPadding(0, dp(a, 8), 0, 0);
            card.addView(body);
        }

        LinearLayout btns = new LinearLayout(a);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(a, 18);
        TextView neg = new TextView(a);
        neg.setText(TextUtils.isEmpty(negative) ? "取消" : negative);
        neg.setTextColor(TEXT);
        neg.setTextSize(14f);
        neg.setTypeface(Typeface.DEFAULT_BOLD);
        neg.setGravity(Gravity.CENTER);
        neg.setMinHeight(dp(a, TOUCH_MIN));
        neg.setBackground(pressable(a, round(a, PANEL_HI, LINE, R_BTN)));
        neg.setOnClickListener(v -> dlg.dismiss());
        btns.addView(neg, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pos = new TextView(a);
        pos.setText(TextUtils.isEmpty(positive) ? "确定" : positive);
        pos.setTextColor(Color.WHITE);
        pos.setTextSize(14f);
        pos.setTypeface(Typeface.DEFAULT_BOLD);
        pos.setGravity(Gravity.CENTER);
        pos.setMinHeight(dp(a, TOUCH_MIN));
        pos.setBackground(pressable(a, round(a, danger ? ERR : PRIMARY, 0, R_BTN)));
        pos.setOnClickListener(v -> {
            try { dlg.dismiss(); } catch (Throwable ignored) {}
            if (onOk != null) onOk.run();
        });
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        plp.leftMargin = dp(a, 10);
        btns.addView(pos, plp);
        card.addView(btns, blp);

        outer.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        dlg.setContentView(outer);
        configureWindow(dlg, a, Gravity.CENTER, 0.55f);
        try { dlg.show(); } catch (Throwable ignored) {}
    }

    private static void configureWindow(Dialog dlg, Activity a, int gravity, float dim) {
        Window w = dlg.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(gravity);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.width = WindowManager.LayoutParams.MATCH_PARENT;
        lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
        lp.dimAmount = dim;
        int widthDp = a.getResources().getConfiguration().screenWidthDp;
        if (widthDp >= 600) {
            int side = Math.max(24, (widthDp - 560) / 2);
            lp.width = dp(a, widthDp - side * 2);
        }
        w.setAttributes(lp);
        if (Build.VERSION.SDK_INT >= 21) w.setStatusBarColor(Color.TRANSPARENT);
    }
}
