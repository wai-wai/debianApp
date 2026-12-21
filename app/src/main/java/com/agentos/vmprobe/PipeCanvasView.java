package com.agentos.vmprobe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.ArrayList;
import java.util.List;

/**
 * 流水线画布视图：把一条流水线的步骤画成横向节点链，节点之间用箭头连线。
 *
 * <p>刻意不引第三方图库（要保离线构建，也不想为一张图多 3 MB）：整块用 Canvas 自绘，
 * 触摸自己算——横滑滚动、点节点看输出、长按拖动换顺序都在 {@link #onTouchEvent} 里处理。
 *
 * <p>数据仍然是 {@code Pipeline.steps} + 运行时的 {@code TaskRunner.Task} 列表，
 * 和列表视图共用同一份，画布只是另一种画法。
 */
public class PipeCanvasView extends View {

    /** 点节点 / 拖完换位 的回调 */
    public interface Listener {
        void onNodeTap(int index);

        /** 只在成功换位后调用，from != to */
        void onReorder(int from, int to);
    }

    private static final int NODE_W = 145;       // dp
    private static final int NODE_H = 86;        // dp
    private static final int GAP = 32;           // dp，节点间连线长度
    private static final int VGAP = 22;          // dp，DAG 同一层节点之间的垂直间距
    private static final int PAD = 12;           // dp，首尾留白
    private static final int LONG_PRESS_MS = 380;
    /** 拖动时手指离屏幕边缘多近开始自动滚动（dp） */
    private static final int AUTO_SCROLL_EDGE = 56;

    private final int bg, panel, panelHi, line, text, dim, accent, ok, err, warn;
    private final float density;

    private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint cmdPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint metaPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint badgePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint emptyPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint hintPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path arrowPath = new Path();

    private final List<String> steps = new ArrayList<>();
    private final List<TaskRunner.Task> tasks = new ArrayList<>();
    // 3.5.34 DAG：每个节点的层级（列）、层内第几行、前置依赖表、被跳过标记
    private final List<List<Integer>> edges = new ArrayList<>();
    private int[] depth = new int[0];
    private int[] rowIdx = new int[0];
    private boolean[] blocked = new boolean[0];
    private boolean dagMode;
    private int maxDepth;
    private int maxRows;

    private Listener listener;
    private int scrollX0;                 // 当前横向滚动量（小于 0 时按 0 算）
    private int maxScroll;
    private float touchX, touchY;
    private float downX, downY;
    private int downScroll;
    private int hitIndex = -1;
    private boolean scrolling;
    private boolean dragging;
    private int dragIndex = -1;
    private int dragTarget = -1;
    private float dragOffset;            // 手指相对节点左边缘的偏移
    private float dragLeft;              // 拖动节点当前左边缘（内容坐标）
    private final int slop;

    public PipeCanvasView(Context c, int bg, int panel, int panelHi, int line,
                          int text, int dim, int accent, int ok, int err, int warn) {
        super(c);
        this.bg = bg;
        this.panel = panel;
        this.panelHi = panelHi;
        this.line = line;
        this.text = text;
        this.dim = dim;
        this.accent = accent;
        this.ok = ok;
        this.err = err;
        this.warn = warn;
        this.density = getResources().getDisplayMetrics().density;
        this.slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();

        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setStrokeWidth(dp(1f));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(1.5f));
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        arrowPaint.setStyle(Paint.Style.FILL);
        fillPaint.setStyle(Paint.Style.FILL);

        cmdPaint.setTypeface(android.graphics.Typeface.MONOSPACE);
        cmdPaint.setTextSize(dp(12f));
        metaPaint.setTypeface(android.graphics.Typeface.MONOSPACE);
        metaPaint.setTextSize(dp(10.5f));
        badgePaint.setTextSize(dp(11f));
        badgePaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        badgePaint.setTextAlign(Paint.Align.CENTER);
        emptyPaint.setTextSize(dp(12.5f));
        emptyPaint.setColor(dim);
        emptyPaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setTextSize(dp(10f));
        hintPaint.setTextAlign(Paint.Align.CENTER);

        setBackgroundColor(bg);
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    /** 每次状态变化调用；tasks 里允许有 null（还没提交的步骤）；blocked 表示因前置失败被跳过 */
    public void setData(Pipeline pipe, List<TaskRunner.Task> t, boolean[] b) {
        steps.clear();
        if (pipe != null) steps.addAll(pipe.steps);
        tasks.clear();
        if (t != null) tasks.addAll(t);
        int n = steps.size();
        blocked = b != null ? b.clone() : new boolean[n];
        dagMode = pipe != null && pipe.hasDag();
        edges.clear();
        depth = new int[n];
        rowIdx = new int[n];
        maxDepth = 0;
        maxRows = 0;
        if (dagMode) {
            List<List<Integer>> g = pipe.edges();
            if (g != null) edges.addAll(g);
            int[] used = new int[n + 1];
            for (int i = 0; i < n; i++) {
                int d = 0;
                List<Integer> ds = i < edges.size() ? edges.get(i) : null;
                if (ds != null) {
                    for (int dep : ds) {
                        if (dep >= 0 && dep < i) d = Math.max(d, depth[dep] + 1);
                    }
                }
                depth[i] = d;
                if (d > maxDepth) maxDepth = d;
                rowIdx[i] = used[d]++;
                if (rowIdx[i] + 1 > maxRows) maxRows = rowIdx[i] + 1;
            }
        }
        if (dragIndex >= 0) {
            dragging = false;
            dragIndex = -1;
            dragTarget = -1;
        }
        int oldMax = maxScroll;
        clampScroll();
        if (oldMax != maxScroll || dagMode || n > 0) requestLayout();
        invalidate();
    }

    // ---- 尺寸 ----

    private float dp(float v) {
        return v * density;
    }

    private int nodeW() {
        return Math.round(dp(NODE_W));
    }

    private int nodeH() {
        return Math.round(dp(NODE_H));
    }

    private int gap() {
        return Math.round(dp(GAP));
    }

    private int pad() {
        return Math.round(dp(PAD));
    }

    private int vgap() {
        return Math.round(dp(VGAP));
    }

    private boolean isBlocked(int i) {
        return i >= 0 && i < blocked.length && blocked[i];
    }

    private int contentW() {
        int n = steps.size();
        if (n == 0) return 0;
        if (dagMode) {
            return pad() * 2 + (maxDepth + 1) * nodeW() + maxDepth * gap();
        }
        return pad() * 2 + n * nodeW() + (n - 1) * gap();
    }

    private int contentH() {
        if (dagMode && maxRows > 0) {
            return (int) (dp(14f) + maxRows * nodeH() + Math.max(0, maxRows - 1) * vgap() + dp(34f));
        }
        return (int) (nodeH() + dp(56));
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        maxScroll = Math.max(0, contentW() - w);
        clampScroll();
        setMeasuredDimension(w, resolveSize(contentH(), heightSpec));
    }

    private void clampScroll() {
        if (scrollX0 > maxScroll) scrollX0 = maxScroll;
        if (scrollX0 < 0) scrollX0 = 0;
    }

    private float nodeLeft(int i) {
        if (dagMode) return pad() + depthOf(i) * (nodeW() + gap());
        return pad() + i * (nodeW() + gap());
    }

    private int depthOf(int i) {
        return i >= 0 && i < depth.length ? depth[i] : 0;
    }

    private float nodeTop(int i) {
        if (dagMode) return (float) (dp(14f) + rowIdxOf(i) * (nodeH() + vgap()));
        return (float) dp(16f);
    }

    private int rowIdxOf(int i) {
        return i >= 0 && i < rowIdx.length ? rowIdx[i] : 0;
    }

    // ---- 绘制 ----

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (steps.isEmpty()) {
            canvas.drawText("这条流水线还没有步骤", getWidth() / 2f,
                    getHeight() / 2f + dp(4f), emptyPaint);
            return;
        }
        boolean runningAny = false;
        for (TaskRunner.Task t : tasks) {
            if (t != null && TaskRunner.RUNNING.equals(t.state)) {
                runningAny = true;
                break;
            }
        }
        // 运行中给节点呼吸感：按时间算一个 0..1 的脉动，驱动重绘
        float pulse = 0.5f;
        if (runningAny) {
            long now = SystemClock.uptimeMillis();
            pulse = (float) (0.5 + 0.5 * Math.sin(now % 1400 / 1400.0 * Math.PI * 2));
            postInvalidateOnAnimation();
        }

        canvas.save();
        canvas.translate(-scrollX0, 0);

        // 先画连线，节点盖在上面
        if (dagMode) {
            drawDagEdges(canvas);
        } else {
            int cy = (int) (dp(16f) + nodeH() / 2f);
            for (int i = 0; i < steps.size() - 1; i++) {
                float fromX = nodeLeft(i) + nodeW();
                float toX = nodeLeft(i + 1);
                int c = connectorColor(i);
                linePaint.setColor(c);
                float ly = cy;
                canvas.drawLine(fromX + dp(6f), ly, toX - dp(7f), ly, linePaint);
                drawArrow(canvas, toX, ly, c);

                // 已完成的两步之间加一个小圆点，视觉上表示「已走过」
                TaskRunner.Task prev = taskAt(i);
                if (prev != null && TaskRunner.DONE.equals(prev.state)) {
                    fillPaint.setColor(c);
                    canvas.drawCircle((fromX + toX) / 2f, ly, dp(2f), fillPaint);
                }
            }
        }

        for (int i = 0; i < steps.size(); i++) {
            float left = nodeLeft(i);
            float top = nodeTop(i);
            if (dragging && i == dragIndex) left = dragLeft;
            drawNode(canvas, i, left, top, top + nodeH(), pulse, dragging && i == dragIndex);
        }
        canvas.restore();

        if (!runningAny) {
            hintPaint.setColor(dim);
            String hint = dagMode ? "依赖模式 · 点节点看输出 · 左右滑动"
                    : "长按节点拖动排序 · 点节点看输出 · 左右滑动";
            canvas.drawText(hint, getWidth() / 2f, getHeight() - dp(12f), hintPaint);
        }
    }

    private void drawArrow(Canvas canvas, float tipX, float tipY, int color) {
        arrowPaint.setColor(color);
        arrowPath.reset();
        arrowPath.moveTo(tipX - dp(1f), tipY);
        arrowPath.lineTo(tipX - dp(8f), tipY - dp(4f));
        arrowPath.lineTo(tipX - dp(8f), tipY + dp(4f));
        arrowPath.close();
        canvas.drawPath(arrowPath, arrowPaint);
    }

    /** DAG 连线：从每个前置节点右侧连到当前节点左侧，跨层用平滑曲线 */
    private void drawDagEdges(Canvas canvas) {
        for (int i = 0; i < steps.size() && i < edges.size(); i++) {
            List<Integer> ds = edges.get(i);
            if (ds == null) continue;
            for (int d : ds) {
                if (d < 0 || d >= steps.size()) continue;
                float x1 = nodeLeft(d) + nodeW();
                float y1 = nodeTop(d) + nodeH() / 2f;
                float x2 = nodeLeft(i);
                float y2 = nodeTop(i) + nodeH() / 2f;
                int c = connectorColor(d);
                linePaint.setColor(c);
                arrowPath.reset();
                Path path = new Path();
                path.moveTo(x1 + dp(5f), y1);
                if (Math.abs(y2 - y1) < 1f) {
                    path.lineTo(x2 - dp(8f), y2);
                } else {
                    float mx = (x1 + x2) / 2f;
                    path.cubicTo(mx, y1, mx, y2, x2 - dp(8f), y2);
                }
                canvas.drawPath(path, linePaint);
                drawArrow(canvas, x2, y2, c);
            }
        }
    }

    private TaskRunner.Task taskAt(int i) {
        return i >= 0 && i < tasks.size() ? tasks.get(i) : null;
    }

    private int connectorColor(int i) {
        if (isBlocked(i)) return line;
        TaskRunner.Task t = taskAt(i);
        if (t == null) return line;
        if (TaskRunner.DONE.equals(t.state)) return (ok & 0x00FFFFFF) | 0x99000000;
        if (TaskRunner.RUNNING.equals(t.state)) return accent;
        if (TaskRunner.QUEUED.equals(t.state)) return line;
        return (err & 0x00FFFFFF) | 0x99000000;
    }

    private int nodeStateColor(int i) {
        if (isBlocked(i)) return warn;
        TaskRunner.Task t = taskAt(i);
        if (t == null) return dim;
        if (TaskRunner.RUNNING.equals(t.state)) return accent;
        if (TaskRunner.DONE.equals(t.state)) return ok;
        if (TaskRunner.QUEUED.equals(t.state)) return dim;
        if (TaskRunner.CANCELLED.equals(t.state)) return warn;
        return err;
    }

    private void drawNode(Canvas canvas, int i, float left, float top, float bottom,
                          float pulse, boolean lifted) {
        int sc = nodeStateColor(i);
        TaskRunner.Task t = taskAt(i);
        boolean running = t != null && TaskRunner.RUNNING.equals(t.state);
        boolean skipped = isBlocked(i);
        boolean failed = t != null && t.finished() && !TaskRunner.DONE.equals(t.state);

        if (lifted) {
            // 拖动时抬起来一点：阴影（用描边模拟，避免引 BlurMaskFilter 的兼容坑）
            rect.set(left - dp(4f), top - dp(4f), left + nodeW() + dp(4f), bottom + dp(4f));
            fillPaint.setColor((sc & 0x00FFFFFF) | 0x33000000);
            canvas.drawRoundRect(rect, dp(16f), dp(16f), fillPaint);
        }

        rect.set(left, top, left + nodeW(), bottom);

        // 底：运行中提亮一级，失败带一层薄红
        if (running) fillPaint.setColor(panelHi);
        else fillPaint.setColor(panel);
        canvas.drawRoundRect(rect, dp(12f), dp(12f), fillPaint);

        if (failed) {
            fillPaint.setColor((err & 0x00FFFFFF) | 0x1A000000);
            canvas.drawRoundRect(rect, dp(12f), dp(12f), fillPaint);
        }

        // 描边：运行中用脉动 alpha 做呼吸
        boxPaint.setColor(sc);
        if (running) boxPaint.setAlpha((int) (110 + 120 * pulse));
        else boxPaint.setAlpha(255);
        boxPaint.setStrokeWidth(running ? dp(1.8f) : dp(1f));
        canvas.drawRoundRect(rect, dp(12f), dp(12f), boxPaint);
        boxPaint.setAlpha(255);

        // 序号徽章
        float br = dp(11f);
        float bx = left + dp(16f) + br;
        float by = top + dp(16f) + br;
        fillPaint.setColor((sc & 0x00FFFFFF) | 0x26000000);
        canvas.drawCircle(bx, by, br, fillPaint);
        badgePaint.setColor(sc);
        String badge = skipped ? "–"
                : t != null && TaskRunner.DONE.equals(t.state) ? "✓"
                : running ? "●" : String.valueOf(i + 1);
        canvas.drawText(badge, bx, by + dp(4f), badgePaint);

        // 命令（单行省略）；末尾 & 是和下一步并行的标记（仅线性模式），不作为命令的一部分展示
        String raw = steps.get(i);
        String cmd = Pipeline.stripParallel(raw);
        if (!dagMode && Pipeline.endsWithAmp(raw) && i + 1 < steps.size()) cmd = cmd + "  ∥";
        float textLeft = left + dp(12f);
        float textRight = left + nodeW() - dp(12f);
        float cmdY = by + dp(26f);
        if (skipped) cmdPaint.setColor(dim); else cmdPaint.setColor(text);
        CharSequence shown = TextUtils.ellipsize(cmd, cmdPaint, textRight - textLeft, TextUtils.TruncateAt.END);
        canvas.drawText(shown.toString(), textLeft, cmdY, cmdPaint);

        // 状态行
        metaPaint.setColor(sc);
        String meta = metaText(i, t);
        CharSequence mshown = TextUtils.ellipsize(meta, metaPaint, textRight - textLeft, TextUtils.TruncateAt.END);
        canvas.drawText(mshown.toString(), textLeft, cmdY + dp(20f), metaPaint);
    }

    private String metaText(int i, TaskRunner.Task t) {
        if (isBlocked(i)) return "已跳过";
        if (t == null) return "等待";
        if (TaskRunner.RUNNING.equals(t.state)) return "运行中";
        if (TaskRunner.QUEUED.equals(t.state)) return "排队中";
        if (TaskRunner.CANCELLED.equals(t.state)) return "已停止";
        // 节点只有 145dp，成功态靠 ✓ 徽章已经说明，这里只留耗时；失败才写 exit
        StringBuilder sb = new StringBuilder();
        long ms = t.costMs();
        if (ms > 0) sb.append(ms < 1000 ? ms + " ms"
                : String.format(java.util.Locale.US, "%.1f s", ms / 1000.0));
        boolean ok = TaskRunner.DONE.equals(t.state) && t.exit == 0;
        if (!ok) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("exit ").append(t.exit);
        }
        return sb.length() == 0 ? t.state : sb.toString();
    }

    // ---- 触摸：横滑 / 点节点 / 长按拖动排序 ----

    private Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (hitIndex < 0 || scrolling || dagMode) return;
            dragging = true;
            dragIndex = hitIndex;
            dragTarget = hitIndex;
            dragLeft = nodeLeft(hitIndex);
            dragOffset = touchX - dragLeft;
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            invalidate();
        }
    };

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchX = e.getX() + scrollX0;
                touchY = e.getY();
                downX = e.getX();
                downY = e.getY();
                downScroll = scrollX0;
                scrolling = false;
                dragging = false;
                dragIndex = -1;
                dragTarget = -1;
                hitIndex = hitTest(touchX, touchY);
                if (hitIndex >= 0 && !dagMode) {
                    touchX = e.getX() + scrollX0;
                    postDelayed(longPress, LONG_PRESS_MS);
                }
                return true;

            case MotionEvent.ACTION_MOVE:
                float dx = e.getX() - downX;
                if (dragging) {
                    dragLeft = e.getX() + scrollX0 - dragOffset;
                    // 自动贴边滚动：拖到边缘时把画布往后推，否则拖不到看不见的节点
                    int edge = (int) dp(AUTO_SCROLL_EDGE);
                    float finger = e.getX();
                    if (finger > getWidth() - edge) {
                        scrollX0 = Math.min(maxScroll, scrollX0 + (int) dp(8f));
                    } else if (finger < edge) {
                        scrollX0 = Math.max(0, scrollX0 - (int) dp(8f));
                    }
                    // 被拖的节点始终留在可见区域内，避免「拖出屏幕看不见」
                    float min = scrollX0 + dp(4f);
                    float max = scrollX0 + getWidth() - nodeW() - dp(4f);
                    if (max < min) max = min;
                    if (dragLeft < min) dragLeft = min;
                    if (dragLeft > max) dragLeft = max;
                    dragTarget = nearestIndex(dragLeft + nodeW() / 2f);
                    invalidate();
                    return true;
                }
                if (!scrolling && Math.abs(dx) > slop) {
                    removeCallbacks(longPress);
                    scrolling = true;
                    hitIndex = -1;
                }
                if (scrolling) {
                    scrollX0 = downScroll - (int) dx;
                    clampScroll();
                    invalidate();
                    return true;
                }
                if (Math.abs(dx) > slop || Math.abs(e.getY() - downY) > slop) {
                    removeCallbacks(longPress);
                }
                return true;

            case MotionEvent.ACTION_UP:
                removeCallbacks(longPress);
                if (dragging) {
                    dragging = false;
                    int from = dragIndex;
                    int to = dragTarget;
                    dragIndex = -1;
                    dragTarget = -1;
                    if (from >= 0 && to >= 0 && from != to && listener != null) {
                        listener.onReorder(from, to);
                    } else {
                        invalidate();
                    }
                    return true;
                }
                if (!scrolling && hitIndex >= 0) {
                    float dxUp = Math.abs(e.getX() - downX);
                    float dyUp = Math.abs(e.getY() - downY);
                    if (dxUp < slop && dyUp < slop && listener != null) {
                        listener.onNodeTap(hitIndex);
                    }
                }
                clickFeedback(hitIndex);
                hitIndex = -1;
                scrolling = false;
                return true;

            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPress);
                if (dragging) {
                    dragging = false;
                    dragIndex = -1;
                    dragTarget = -1;
                    invalidate();
                }
                hitIndex = -1;
                scrolling = false;
                return true;
        }
        return super.onTouchEvent(e);
    }

    private void clickFeedback(int i) {
        if (i >= 0) performClick();
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private int hitTest(float cx, float cy) {
        if (dagMode) {
            for (int i = 0; i < steps.size(); i++) {
                float l = nodeLeft(i);
                float t = nodeTop(i);
                if (cx >= l && cx <= l + nodeW() && cy >= t && cy <= t + nodeH()) return i;
            }
            return -1;
        }
        if (cy < (getHeight() - nodeH()) / 2f || cy > (getHeight() + nodeH()) / 2f) return -1;
        for (int i = 0; i < steps.size(); i++) {
            float l = nodeLeft(i);
            if (cx >= l && cx <= l + nodeW()) return i;
        }
        return -1;
    }

    private int nearestIndex(float centerX) {
        int best = 0;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < steps.size(); i++) {
            float d = Math.abs(nodeLeft(i) + nodeW() / 2f - centerX);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }
}