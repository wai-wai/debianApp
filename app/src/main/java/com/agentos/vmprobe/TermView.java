package com.agentos.vmprobe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * 把 {@link TermScreen} 的网格画到屏幕上。
 *
 * 高度 = (scrollback 行数 + 当前屏行数) × 行高，所以直接丢进 ScrollView 就能看历史输出；
 * 同色相邻字符合并成一次 drawText，80 列 × 数百行也不会掉帧。
 */
final class TermView extends View {

    private final TermScreen screen;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cursorPaint = new Paint();
    private final Paint bgPaint = new Paint();
    private final Paint underlinePaint = new Paint();
    /** 反显字符用的“底色字”，和终端面板背景同色，看起来就是反白块挖字 */
    private static final int REVERSE_TEXT = 0xFF0D141C;
    private final int padL, padT, padR, padB;
    private final int defaultColor;
    private float cw;
    private float lineH;
    private float baseline;
    private float textSizeSp = 12.5f;
    private Runnable onSizeChanged;
    private int lastW = -1, lastH = -1;

    /* ---- 长按选行复制 ---- */
    /** 选区变化（抬手）回调，参数是选中的纯文本 */
    interface SelectionListener {
        void onSelection(String text);
    }

    private final Paint selPaint = new Paint();
    private final Paint hiPaint = new Paint();
    private final int touchSlop;
    private SelectionListener selListener;
    /** 搜索命中行（绝对行号），黄底标出来 */
    private java.util.Set<Integer> hiRows;
    /** 记录高亮时的总行数：终端一有新输出，行号就整体下移，旧高亮直接作废 */
    private int hiAtTotal = -1;
    /** 选区是整行式的：锚定行 → 拖动行，列方向不细分 */
    private boolean selActive;
    private int selAnchorRow = -1, selEndRow = -1;
    private boolean longPressed;
    private float downX, downY;
    private int downRow;
    private long lastEdgeScroll;
    private final Runnable longPressAction = () -> {
        longPressed = true;
        selActive = true;
        selAnchorRow = selEndRow = downRow;
        // 父容器（ScrollView）从这一刻起不许抢事件，否则一拖就变成滚动
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        invalidate();
    };

    TermView(Context c, TermScreen screen, int defaultColor, int accent) {
        super(c);
        this.screen = screen;
        this.defaultColor = defaultColor;
        float d = getResources().getDisplayMetrics().density;
        padL = padR = Math.round(13 * d);
        padT = padB = Math.round(10 * d);
        paint.setTypeface(Typeface.MONOSPACE);
        paint.setColor(defaultColor);
        applyFont();
        cursorPaint.setColor((accent & 0x00FFFFFF) | 0x33000000);
        selPaint.setColor((accent & 0x00FFFFFF) | 0x55000000);
        hiPaint.setColor(0x55FFC107);          // 搜索命中：半透明琥珀
        touchSlop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    /** 字号变了就整套度量跟着重算：cw 决定列数，lineH 决定行数 */
    private void applyFont() {
        paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, textSizeSp,
                getResources().getDisplayMetrics()));
        Paint.FontMetrics fm = paint.getFontMetrics();
        cw = Math.max(1f, paint.measureText("M"));
        lineH = Math.max(1f, fm.descent - fm.ascent);
        baseline = -fm.ascent;
    }

    /** 终端字号（sp）：改完调用方要自己再 syncPtySize 一次，让 pty 窗口尺寸跟上 */
    void setTextSizeSp(float sp) {
        float v = Math.max(8f, Math.min(24f, sp));
        if (Math.abs(v - textSizeSp) < 0.01f) return;
        textSizeSp = v;
        applyFont();
        requestLayout();
        invalidate();
    }

    float textSizeSp() {
        return textSizeSp;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = padL + padR + (int) Math.ceil(cw * screen.cols());
        int h = padT + padB + (int) Math.ceil(lineH * screen.totalRows());
        setMeasuredDimension(Math.max(w, getSuggestedMinimumWidth()),
                Math.max(h, getSuggestedMinimumHeight()));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int rows = screen.totalRows();
        int cols = screen.cols();
        if (hiRows != null && hiAtTotal != rows) hiRows = null;   // 行号已漂移，别画错
        int selFrom = selActive ? Math.min(selAnchorRow, selEndRow) : -1;
        int selTo = selActive ? Math.max(selAnchorRow, selEndRow) : -1;
        StringBuilder run = new StringBuilder(cols);
        for (int r = 0; r < rows; r++) {
            float rowTop = padT + r * lineH;
            if (rowTop > getHeight()) break;
            float y = rowTop + baseline;
            if (hiRows != null && hiRows.contains(r)) {
                canvas.drawRect(padL, rowTop, padL + cols * cw, rowTop + lineH, hiPaint);
            }
            if (r >= selFrom && r <= selTo) {
                canvas.drawRect(padL, rowTop, padL + cols * cw, rowTop + lineH, selPaint);
            }
            int runStart = -1;
            int runColor = 0;
            int runAttr = 0;
            run.setLength(0);
            for (int x = 0; x < cols; x++) {
                char ch = screen.charAt(r, x);
                if (ch == 0) continue;                 // 宽字符的第二格，跳过即可
                int raw = screen.fgAt(r, x);
                int color = raw == TermScreen.DEFAULT_FG ? defaultColor : raw;
                int a = screen.attrAt(r, x);
                if (runStart < 0) {
                    runStart = x;
                    runColor = color;
                    runAttr = a;
                } else if (color != runColor || a != runAttr) {
                    drawRun(canvas, run, runStart, y, rowTop, runColor, runAttr);
                    runStart = x;
                    runColor = color;
                    runAttr = a;
                    run.setLength(0);
                }
                run.append(ch);
            }
            if (runStart >= 0 && run.length() > 0) {
                drawRun(canvas, run, runStart, y, rowTop, runColor, runAttr);
            }
        }
        int cr = screen.cursorRow();
        int cc = screen.cursorCol();
        if (screen.cursorVisible() && cr >= 0 && cc >= 0) {
            float left = padL + cc * cw;
            float top = padT + cr * lineH;
            canvas.drawRect(left, top, left + cw, top + lineH, cursorPaint);
        }
    }

    /** 画一段同色同属性的字符：粗体加粗、下划线补线、反显先铺底再挖字 */
    private void drawRun(Canvas canvas, StringBuilder text, int startCol, float y,
                         float rowTop, int color, int a) {
        boolean rev = (a & TermScreen.A_REVERSE) != 0;
        boolean under = (a & TermScreen.A_UNDER) != 0;
        boolean bold = (a & TermScreen.A_BOLD) != 0;
        String s = text.toString();
        float x = padL + startCol * cw;
        int cells = dispWidth(s);
        float w = Math.max(cw, cells * cw);
        paint.setFakeBoldText(bold);
        if (rev) {
            bgPaint.setColor(color);
            canvas.drawRect(x, rowTop, x + w, rowTop + lineH, bgPaint);
        }
        paint.setColor(rev ? REVERSE_TEXT : color);
        // 逐字符按格定位，CJK 宽字符占两格才不会把后面的字挤歪
        float cx = x;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            canvas.drawText(String.valueOf(c), cx, y, paint);
            cx += (TermScreen.isWide(c) ? 2 : 1) * cw;
        }
        if (under) {
            underlinePaint.setColor(rev ? REVERSE_TEXT : color);
            canvas.drawRect(x, y + 1.5f, x + w, y + 2.5f, underlinePaint);
        }
        paint.setFakeBoldText(false);
    }

    /** 显示宽度：CJK 等宽字符占两格 */
    private static int dispWidth(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) n += TermScreen.isWide(s.charAt(i)) ? 2 : 1;
        return n == 0 ? 1 : n;
    }

    int colsForWidth(int w) {
        return Math.max(20, (int) ((w - padL - padR) / cw));
    }

    int rowsForHeight(int h) {
        return Math.max(6, (int) ((h - padT - padB) / lineH));
    }

    void reset() {
        clearSelection();
        screen.clear();
        requestLayout();
        invalidate();
    }

    /* ---------------- 长按选行 ---------------- */

    void setSelectionListener(SelectionListener l) {
        selListener = l;
    }

    /** 标出搜索命中的行（null / 空 = 清掉） */
    void setHighlights(java.util.List<Integer> rows) {
        if (rows == null || rows.isEmpty()) {
            hiRows = null;
        } else {
            hiRows = new java.util.HashSet<>(rows);
            hiAtTotal = screen.totalRows();
        }
        invalidate();
    }

    void clearHighlights() {
        if (hiRows == null) return;
        hiRows = null;
        invalidate();
    }

    boolean hasHighlights() {
        return hiRows != null && screen.totalRows() == hiAtTotal;
    }

    /** 某行的顶部 y（含 padding），给 ScrollView 定位用 */
    int yForRow(int row) {
        return padT + (int) (row * lineH);
    }

    int rowHeightPx() {
        return Math.max(1, (int) Math.ceil(lineH));
    }

    boolean hasSelection() {
        return selActive;
    }

    void clearSelection() {
        if (!selActive && selAnchorRow < 0 && selEndRow < 0) return;
        selActive = false;
        selAnchorRow = selEndRow = -1;
        invalidate();
    }

    /** 屏幕 y 坐标 → 行号（含 scrollback 的绝对行，越界夹到两端） */
    private int rowAt(float y) {
        int total = screen.totalRows();
        int r = (int) Math.floor((y - padT) / lineH);
        if (r < 0) r = 0;
        if (r > total - 1) r = total - 1;
        return r;
    }

    /** 用屏幕绝对坐标算行号：拖动中父容器一滚，View 自身坐标就会漂，只有 rawY 是稳的 */
    private int rowAtRaw(MotionEvent ev) {
        int[] loc = new int[2];
        getLocationOnScreen(loc);
        return rowAt(ev.getRawY() - loc[1]);
    }

    /** 拖到可见区上/下边缘时带着父 ScrollView 滚一行，一屏装不下的日志才选得动 */
    private void edgeScroll(MotionEvent ev) {
        if (!(getParent() instanceof android.widget.ScrollView)) return;
        android.widget.ScrollView sv = (android.widget.ScrollView) getParent();
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastEdgeScroll < 55) return;
        int[] sl = new int[2];
        sv.getLocationOnScreen(sl);
        float ry = ev.getRawY();
        if (ry < sl[1] + lineH && sv.getScrollY() > 0) {
            sv.scrollBy(0, -(int) lineH);
            lastEdgeScroll = now;
        } else if (ry > sl[1] + sv.getHeight() - lineH
                && sv.getScrollY() < contentHeight() - sv.getHeight()) {
            sv.scrollBy(0, (int) lineH);
            lastEdgeScroll = now;
        }
    }

    /** 选中行导成纯文本：整行、软折行自动接上（中间不插换行），行尾补的空格去掉 */
    String selectionText() {
        if (!selActive) return "";
        int r0 = Math.max(0, Math.min(selAnchorRow, selEndRow));
        int r1 = Math.max(selAnchorRow, selEndRow);
        return screen.joinRows(r0, r1 + 1);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                downRow = rowAt(downY);
                longPressed = false;
                if (selActive) clearSelection();       // 点一下正文 = 放弃上次选区
                removeCallbacks(longPressAction);
                postDelayed(longPressAction, ViewConfiguration.getLongPressTimeout());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (longPressed) {
                    int r = rowAtRaw(ev);              // 上下拖 = 扩行
                    if (r != selEndRow) {
                        selEndRow = r;
                        invalidate();
                    }
                    edgeScroll(ev);
                } else if (Math.abs(ev.getY() - downY) > touchSlop
                        || Math.abs(ev.getX() - downX) > touchSlop) {
                    removeCallbacks(longPressAction);   // 动了就是滚屏，不能当长按
                }
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPressAction);
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                if (longPressed) {
                    selEndRow = rowAtRaw(ev);
                    longPressed = false;
                    invalidate();
                    if (selListener != null) selListener.onSelection(selectionText());
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPressAction);
                longPressed = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return super.onTouchEvent(ev);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(longPressAction);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (r - l != lastW || b - t != lastH) {
            lastW = r - l;
            lastH = b - t;
            // 高度变了说明 scrollback 长出新行，交给外面把 ScrollView 贴到底部
            if (onSizeChanged != null) onSizeChanged.run();
        }
    }

    void setOnSizeChanged(Runnable r) {
        onSizeChanged = r;
    }

    /** 内容总高度（含 scrollback），用于把 ScrollView 停在最底部 */
    int contentHeight() {
        return padT + padB + (int) Math.ceil(lineH * screen.totalRows());
    }

    /** 想让最后一行贴在可见区底部时的 scrollY；View 还没量完时也算得对 */
    int bottomScrollY(int viewportH) {
        return Math.max(0, contentHeight() - viewportH);
    }
}