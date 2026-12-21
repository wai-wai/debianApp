package com.agentos.vmprobe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * 一套手画的线性图标。
 *
 * <p>为什么不用 drawable xml：这套 UI 全是代码拼的（没有 XML 布局），图标也要能随时按状态改色
 * （选中亮色、未选中灰、告警黄），走一个 Drawable 比给每个场景配一份着色后的 xml 干净得多；
 * 也不引第三方图标库，APK 不涨体积。
 *
 * <p>所有图形都按 24×24 的网格画，再等比缩放到要的尺寸；线宽 2 个单位，端点圆头，
 * 跟主流工具类 App（1Panel、Termux 那一类）的线性风格一致——它们基本都长这样：
 * 细线单色、24 网格、圆头圆角，不做写实插画。
 */
final class Icons {

    /* 语义化的图标编号：调用方只认名字，不认路径怎么写 */
    static final int HOME = 0;      /* 概览：房子 */
    static final int GRID = 1;      /* 功能：四宫格 */
    static final int LIST = 2;      /* 任务：带点的清单 */
    static final int FILE = 3;      /* 文件：折角文档 */
    static final int DOTS = 4;      /* 我的：三个点 */
    static final int CODE = 5;      /* 写代码 / Python：尖括号 */
    static final int WRENCH = 6;    /* 工具：扳手 */
    static final int BRANCH = 7;    /* 源 / 分发：分支 */
    static final int BOX = 8;       /* 软件包：盒子 */
    static final int SLIDERS = 9;   /* 设置：滑杆 */
    static final int GLOBE = 10;    /* 网站 / 网络：地球 */
    static final int CMD = 11;      /* 脚本：终端提示符 */
    static final int TERM = 12;     /* 终端窗口 */
    static final int SAVE = 13;     /* 备份：下载到托盘 */
    static final int BROOM = 14;    /* 清理：扫把 */
    static final int GAUGE = 15;    /* 体检 / 环境：仪表 */
    static final int CHEVRON = 16;  /* 行尾箭头 */
    static final int PLUG = 17;     /* 服务 / 自启：插头 */
    static final int CLOCK = 18;    /* 定时：钟 */
    static final int SHIELD = 19;   /* 保活 / 权限：盾 */
    static final int ARROW_OUT = 20;/* 打开：外链箭头 */

    private Icons() {
    }

    /** 老代码里用两个字母当图标（"py" / "box" / "repo"…），概览页又写整词（"python" / "tools"），两套都认 */
    static int kindFor(String glyph) {
        if (glyph == null || glyph.isEmpty()) return BOX;
        switch (glyph) {
            case "py":
            case "python":
            case "code":
                return CODE;
            case "box":
            case "tool":
            case "tools":
                return WRENCH;
            case "repo":
            case "git":
            case "mirror":
                return BRANCH;
            case "pkg":
            case "package":
                return BOX;
            case "set":
            case "setting":
            case "settings":
                return SLIDERS;
            case "web":
            case "site":
            case "maccms":
                return GLOBE;
            case "sh":
            case "script":
                return CMD;
            case "term":
            case "terminal":
                return TERM;
            case "save":
            case "backup":
                return SAVE;
            case "broom":
            case "clean":
                return BROOM;
            case "env":
            case "check":
                return GAUGE;
            case "svc":
            case "service":
                return PLUG;
            case "cron":
            case "timer":
            case "clock":
                return CLOCK;
            case "keep":
            case "boot":
                return SHIELD;
            default:
                return BOX;
        }
    }

    static Drawable of(Context c, int kind, int color, int sizeDp) {
        int px = Math.round(c.getResources().getDisplayMetrics().density * sizeDp);
        return new Icon(kind, color, px);
    }

    static Drawable of(Context c, String glyph, int color, int sizeDp) {
        return of(c, kindFor(glyph), color, sizeDp);
    }

    /** 24 网格上的线稿；缩放交给 Canvas.scale，画的时候不用管实际像素 */
    private static final class Icon extends Drawable {
        private final int kind;
        private final int px;
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF arc = new RectF();

        Icon(int kind, int color, int px) {
            this.kind = kind;
            this.px = Math.max(1, px);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            stroke.setStrokeWidth(2f);
            stroke.setColor(color);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(color);
        }

        @Override
        public void setAlpha(int alpha) {
            stroke.setAlpha(alpha);
            fill.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            stroke.setColorFilter(cf);
            fill.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }

        @Override
        public int getIntrinsicWidth() {
            return px;
        }

        @Override
        public int getIntrinsicHeight() {
            return px;
        }

        @Override
        public void draw(Canvas cv) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            final int save = cv.save();
            cv.translate(b.left, b.top);
            final float s = Math.min(b.width(), b.height()) / 24f;
            cv.scale(s, s);
            /* 线宽也跟着缩放，否则小图标上线条会糊成一团 */
            stroke.setStrokeWidth(2f);
            drawIcon(cv);
            cv.restoreToCount(save);
        }

        private void drawIcon(Canvas cv) {
            path.reset();
            switch (kind) {
                case HOME:
                    /* 屋顶 + 方盒：上面一个尖，下面一扇门 */
                    path.moveTo(3.5f, 11f);
                    path.lineTo(12f, 3.8f);
                    path.lineTo(20.5f, 11f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(5.5f, 10.6f);
                    path.lineTo(5.5f, 20f);
                    path.lineTo(18.5f, 20f);
                    path.lineTo(18.5f, 10.6f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(10f, 20f);
                    path.lineTo(10f, 14.5f);
                    path.lineTo(14f, 14.5f);
                    path.lineTo(14f, 20f);
                    cv.drawPath(path, stroke);
                    break;
                case GRID:
                    drawRound(cv, 3.5f, 3.5f, 10.6f, 10.6f, 2.2f);
                    drawRound(cv, 13.4f, 3.5f, 20.5f, 10.6f, 2.2f);
                    drawRound(cv, 3.5f, 13.4f, 10.6f, 20.5f, 2.2f);
                    drawRound(cv, 13.4f, 13.4f, 20.5f, 20.5f, 2.2f);
                    break;
                case LIST:
                    for (int i = 0; i < 3; i++) {
                        float y = 6.5f + i * 5.5f;
                        cv.drawCircle(5f, y, 1.25f, fill);
                        path.reset();
                        path.moveTo(9f, y);
                        path.lineTo(20f, y);
                        cv.drawPath(path, stroke);
                    }
                    break;
                case FILE:
                    path.reset();
                    path.moveTo(6f, 3.5f);
                    path.lineTo(14f, 3.5f);
                    path.lineTo(18.5f, 8f);
                    path.lineTo(18.5f, 20.5f);
                    path.lineTo(6f, 20.5f);
                    path.close();
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(14f, 3.6f);
                    path.lineTo(14f, 8.2f);
                    path.lineTo(18.4f, 8.2f);
                    cv.drawPath(path, stroke);
                    break;
                case DOTS:
                    cv.drawCircle(6f, 12f, 1.7f, fill);
                    cv.drawCircle(12f, 12f, 1.7f, fill);
                    cv.drawCircle(18f, 12f, 1.7f, fill);
                    break;
                case CODE:
                    path.reset();
                    path.moveTo(9.5f, 7f);
                    path.lineTo(4.5f, 12f);
                    path.lineTo(9.5f, 17f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(14.5f, 7f);
                    path.lineTo(19.5f, 12f);
                    path.lineTo(14.5f, 17f);
                    cv.drawPath(path, stroke);
                    break;
                case WRENCH:
                    /* 斜扳手：头是个开口的圆环 */
                    arc.set(12.4f, 2.6f, 21.4f, 11.6f);
                    cv.drawArc(arc, -35f, 250f, false, stroke);
                    path.reset();
                    path.moveTo(13.6f, 10.2f);
                    path.lineTo(4.2f, 19.6f);
                    cv.drawPath(path, stroke);
                    break;
                case BRANCH:
                    cv.drawCircle(7f, 5.5f, 2.2f, stroke);
                    cv.drawCircle(7f, 18.5f, 2.2f, stroke);
                    cv.drawCircle(17f, 9.5f, 2.2f, stroke);
                    path.reset();
                    path.moveTo(7f, 7.7f);
                    path.lineTo(7f, 16.3f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(9.2f, 5.5f);
                    path.lineTo(14.8f, 5.5f);
                    path.lineTo(14.8f, 9.5f);
                    cv.drawPath(path, stroke);
                    break;
                case BOX:
                    path.reset();
                    path.moveTo(3.5f, 8f);
                    path.lineTo(12f, 3.5f);
                    path.lineTo(20.5f, 8f);
                    path.lineTo(20.5f, 17f);
                    path.lineTo(12f, 21f);
                    path.lineTo(3.5f, 17f);
                    path.close();
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(3.5f, 8f);
                    path.lineTo(12f, 12.3f);
                    path.lineTo(20.5f, 8f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(12f, 12.3f);
                    path.lineTo(12f, 21f);
                    cv.drawPath(path, stroke);
                    break;
                case SLIDERS:
                    for (int i = 0; i < 3; i++) {
                        float y = 6.5f + i * 5.5f;
                        path.reset();
                        path.moveTo(3.5f, y);
                        path.lineTo(20.5f, y);
                        cv.drawPath(path, stroke);
                        cv.drawCircle(i == 0 ? 8f : i == 1 ? 15f : 10.5f, y, 2.2f, fill);
                    }
                    break;
                case GLOBE:
                    cv.drawCircle(12f, 12f, 8.6f, stroke);
                    path.reset();
                    path.moveTo(3.6f, 12f);
                    path.lineTo(20.4f, 12f);
                    cv.drawPath(path, stroke);
                    arc.set(7.4f, 3.4f, 16.6f, 20.6f);
                    cv.drawArc(arc, 90f, 180f, false, stroke);
                    arc.set(7.4f, 3.4f, 16.6f, 20.6f);
                    cv.drawArc(arc, 270f, 180f, false, stroke);
                    break;
                case CMD:
                    drawRound(cv, 3.2f, 4.2f, 20.8f, 19.8f, 2.6f);
                    path.reset();
                    path.moveTo(7.4f, 9.6f);
                    path.lineTo(10.4f, 12f);
                    path.lineTo(7.4f, 14.4f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(12.4f, 14.6f);
                    path.lineTo(16.6f, 14.6f);
                    cv.drawPath(path, stroke);
                    break;
                case TERM:
                    drawRound(cv, 2.8f, 4.4f, 21.2f, 19.6f, 2.4f);
                    path.reset();
                    path.moveTo(2.8f, 9f);
                    path.lineTo(21.2f, 9f);
                    cv.drawPath(path, stroke);
                    cv.drawCircle(5.6f, 6.7f, 0.9f, fill);
                    cv.drawCircle(8.4f, 6.7f, 0.9f, fill);
                    cv.drawCircle(11.2f, 6.7f, 0.9f, fill);
                    break;
                case SAVE:
                    path.reset();
                    path.moveTo(12f, 3.6f);
                    path.lineTo(12f, 14.4f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(7.6f, 10.2f);
                    path.lineTo(12f, 14.6f);
                    path.lineTo(16.4f, 10.2f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(4.4f, 16.4f);
                    path.lineTo(4.4f, 19.6f);
                    path.lineTo(19.6f, 19.6f);
                    path.lineTo(19.6f, 16.4f);
                    cv.drawPath(path, stroke);
                    break;
                case BROOM:
                    path.reset();
                    path.moveTo(16.4f, 3.6f);
                    path.lineTo(8.6f, 11.4f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(6.6f, 10.2f);
                    path.lineTo(13.2f, 16.8f);
                    path.lineTo(9.6f, 20.4f);
                    path.lineTo(3.2f, 13.8f);
                    path.close();
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(8.2f, 15.6f);
                    path.lineTo(11.6f, 12.2f);
                    cv.drawPath(path, stroke);
                    break;
                case GAUGE:
                    arc.set(3.2f, 5.2f, 20.8f, 22.8f);
                    cv.drawArc(arc, 180f, 180f, false, stroke);
                    path.reset();
                    path.moveTo(12f, 17.2f);
                    path.lineTo(16f, 10.6f);
                    cv.drawPath(path, stroke);
                    cv.drawCircle(12f, 17.2f, 1.4f, fill);
                    break;
                case CHEVRON:
                    path.reset();
                    path.moveTo(9.5f, 6f);
                    path.lineTo(15.5f, 12f);
                    path.lineTo(9.5f, 18f);
                    cv.drawPath(path, stroke);
                    break;
                case PLUG:
                    path.reset();
                    path.moveTo(8.4f, 3.6f);
                    path.lineTo(8.4f, 8f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(15.6f, 3.6f);
                    path.lineTo(15.6f, 8f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(5.6f, 8f);
                    path.lineTo(18.4f, 8f);
                    path.lineTo(18.4f, 12.2f);
                    path.addArc(new RectF(5.6f, 8f, 18.4f, 18.8f), 0f, 180f);
                    path.close();
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(12f, 18.6f);
                    path.lineTo(12f, 21f);
                    cv.drawPath(path, stroke);
                    break;
                case CLOCK:
                    cv.drawCircle(12f, 12f, 8.6f, stroke);
                    path.reset();
                    path.moveTo(12f, 6.8f);
                    path.lineTo(12f, 12.2f);
                    path.lineTo(16f, 14.2f);
                    cv.drawPath(path, stroke);
                    break;
                case SHIELD:
                    path.reset();
                    path.moveTo(12f, 3.2f);
                    path.lineTo(19.6f, 6.2f);
                    path.lineTo(19.6f, 12.2f);
                    path.cubicTo(19.6f, 16.8f, 16.2f, 19.8f, 12f, 21f);
                    path.cubicTo(7.8f, 19.8f, 4.4f, 16.8f, 4.4f, 12.2f);
                    path.lineTo(4.4f, 6.2f);
                    path.close();
                    cv.drawPath(path, stroke);
                    break;
                case ARROW_OUT:
                    path.reset();
                    path.moveTo(8.4f, 8.4f);
                    path.lineTo(8.4f, 15.6f);
                    path.lineTo(15.6f, 15.6f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(12.4f, 11.6f);
                    path.lineTo(19.4f, 4.6f);
                    cv.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(14.6f, 4.6f);
                    path.lineTo(19.4f, 4.6f);
                    path.lineTo(19.4f, 9.4f);
                    cv.drawPath(path, stroke);
                    break;
                default:
                    cv.drawCircle(12f, 12f, 8f, stroke);
                    break;
            }
        }

        private void drawRound(Canvas cv, float l, float t, float r, float b, float rad) {
            arc.set(l, t, r, b);
            cv.drawRoundRect(arc, rad, rad, stroke);
        }
    }

    /** 透明占位：给没有图标的位置留同宽空白，避免文字跳动 */
    static Drawable blank(Context c, int sizeDp) {
        int px = Math.round(c.getResources().getDisplayMetrics().density * sizeDp);
        return new Icon(-1, Color.TRANSPARENT, px);
    }
}
