package com.agentos.vmprobe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

/**
 * 轻量 VT100 屏幕模型：字符网格 + ANSI 颜色 + 常用 CSI。
 *
 * 之前终端只是一个 StringBuilder：能吞掉 CSI 序列、能按 \r 重写当前行，但没有光标定位也没有颜色，
 * 所以 `ls --color` 一片灰、Tab 补全后重绘的提示符会串位。这里换成固定 cols×rows 的网格，
 * 支持 bash/readline 真正会用到的那一小撮控制序列：
 *
 *   - 移动：CUU/CUD/CUF/CUB(C/D)、CUP(H/f)、CHA(G)、VPA(d)、ESC 7/8 保存恢复
 *   - 擦除：ED(J)、EL(K)、ECH(X)、IL(L)、DL(M)、ICH(@)、DCH(P)
 *   - 颜色：SGR 0/1/22/30-37/39/40-47/49/90-97、38;5;n、38;2;r;g;b
 *   - 换行：LF 到底自动上滚，滚出去的行走 scrollback
 *
 * 全屏程序（vim/top）仍要看具体实现，但行式程序的显示已经正常。
 */
final class TermScreen {

    static final int DEFAULT_FG = 0;
    private static final int MAX_SCROLLBACK = 500;

    /** 16 色配色，跟应用深色主题对齐 */
    private static final int[] PALETTE = {
            0xFF8B98A8, 0xFFF2555A, 0xFF37C871, 0xFFF2B33D,
            0xFF5B8CFF, 0xFFC678DD, 0xFF56B6C2, 0xFFC8D3E0,
            0xFF9AA7B8, 0xFFFF7B80, 0xFF62DE96, 0xFFFFD479,
            0xFF87AAFF, 0xFFDD9CEC, 0xFF7FD3DD, 0xFFFFFFFF,
    };

    private int cols = 80;
    private int rows = 24;
    private char[] ch;
    private int[] fg;
    /** 每格字符属性位：1=粗体 2=下划线 4=反显（vim 状态行、top 表头靠它区分） */
    private int[] attr;

    /** DECSTBM 滚动区（0 基，闭区间）：vim/top 只滚中间几行，不要把整屏都推走 */
    private int top;
    private int bot;

    private final ArrayList<Line> scroll = new ArrayList<>();

    private int cx;
    private int cy;
    private int attrFg = DEFAULT_FG;
    /** 当前 SGR 的属性位，写字符时随字符一起存进 attr[] */
    private int attrBits;

    /** 属性位：1 粗体 / 2 下划线 / 4 反显 */
    static final int A_BOLD = 1, A_UNDER = 2, A_REVERSE = 4;
    private int savedX, savedY;
    private boolean wrapPending;
    /**
     * 每行「末尾是不是自动折行」：true 表示这行满了自动绕到下一行，下一行是它的续行。
     * 复制文本时按这个标记拼接，软折行就不会被当成两个真行插进换行符。
     */
    private boolean[] wrapNext = new boolean[0];
    /** CSI ?7 自动换行开关（关闭时字符打到行尾就停在最后一格） */
    private boolean autowrap = true;
    /** CSI ?25l 时隐藏光标 */
    private boolean cursorVisible = true;

    /** 备用屏（CSI ?1049/?47/?1047）：vim/top 全屏时不覆盖主屏和历史 */
    private boolean altActive;
    private char[] mainCh;
    private int[] mainFg;
    private int[] mainAttr;
    private int mainCx, mainCy, mainTop, mainBot;
    private boolean[] mainWrapNext;
    private char[] altCh;
    private int[] altFg;
    private int[] altAttr;

    /** 需要回写给 pty 的应答（光标位置查询等），由界面层注入 */
    private java.util.function.Consumer<String> replySink;

    // 解析状态机：0 地面，1 ESC 后，2 CSI 中，3 OSC 中，4 字符集选择（吃掉下一字节），5 OSC 里遇到 ESC
    private int state;
    private final StringBuilder csi = new StringBuilder();

    TermScreen() {
        alloc(cols, rows);
    }

    void setReplySink(java.util.function.Consumer<String> sink) {
        replySink = sink;
    }

    private void reply(String s) {
        if (replySink != null) replySink.accept(s);
    }

    private void enterAlt() {
        if (altActive) return;
        mainCh = ch;
        mainFg = fg;
        mainAttr = attr;
        mainCx = cx;
        mainCy = cy;
        mainTop = top;
        mainBot = bot;
        mainWrapNext = wrapNext;
        wrapNext = new boolean[rows];
        int n = cols * rows;
        if (altCh == null || altCh.length != n) {
            altCh = new char[n];
            altFg = new int[n];
            altAttr = new int[n];
        }
        ch = altCh;
        fg = altFg;
        attr = altAttr;
        Arrays.fill(ch, ' ');
        Arrays.fill(fg, DEFAULT_FG);
        Arrays.fill(attr, 0);
        cx = 0;
        cy = 0;
        top = 0;
        bot = rows - 1;
        wrapPending = false;
        altActive = true;
    }

    private void exitAlt() {
        if (!altActive) return;
        altCh = ch;
        altFg = fg;
        altAttr = attr;
        ch = mainCh;
        fg = mainFg;
        attr = mainAttr;
        cx = mainCx;
        cy = mainCy;
        top = mainTop;
        bot = mainBot;
        if (mainWrapNext != null) wrapNext = mainWrapNext;
        wrapPending = false;
        altActive = false;
    }

    boolean isAlt() { return altActive; }
    boolean cursorVisible() { return cursorVisible; }

    private void alloc(int c, int r) {
        cols = c;
        rows = r;
        ch = new char[c * r];
        fg = new int[c * r];
        attr = new int[c * r];
        wrapNext = new boolean[r];
        Arrays.fill(ch, ' ');
        Arrays.fill(fg, DEFAULT_FG);
        cx = cy = 0;
        top = 0;
        bot = r - 1;
        wrapPending = false;
    }

    void clear() {
        scroll.clear();
        exitAlt();
        altCh = null;
        alloc(cols, rows);
        cursorVisible = true;
        autowrap = true;
    }

    /** pty 改尺寸时跟着换网格：内容按左上对齐保留，其余留空 */
    void resize(int c, int r) {
        if (c == cols && r == rows) return;
        exitAlt();          // 全屏程序自己会重绘，先回主屏再改网格
        altCh = null;
        char[] oldCh = ch;
        int[] oldFg = fg;
        int[] oldAttr = attr;
        int oc = cols, or = rows;
        int oldCx = cx, oldCy = cy;
        int keepRows = Math.min(or, r);
        alloc(c, r);
        for (int y = 0; y < keepRows; y++) {
            int n = Math.min(oc, c);
            System.arraycopy(oldCh, y * oc, ch, y * c, n);
            System.arraycopy(oldFg, y * oc, fg, y * c, n);
            System.arraycopy(oldAttr, y * oc, attr, y * c, n);
        }
        // alloc 会把光标归零，这里必须还原，否则软键盘一收放光标就跳回左上角
        cx = clamp(oldCx, 0, c - 1);
        cy = clamp(oldCy, 0, r - 1);
    }

    int cols() { return cols; }
    int rows() { return rows; }
    int scrollCount() { return scroll.size(); }
    int cursorRow() { return (altActive ? 0 : scroll.size()) + cy; }
    int cursorCol() { return cx; }

    /** 备用屏是「贴屏」的：vim/top 不该被历史行顶着往下推 */
    int totalRows() { return (altActive ? 0 : scroll.size()) + rows; }

    char charAt(int row, int col) {
        if (col < 0 || col >= cols) return ' ';
        if (!altActive) {
            int s = scroll.size();
            if (row < s) {
                Line l = scroll.get(row);
                return col < l.ch.length ? l.ch[col] : ' ';
            }
            row -= s;
        }
        if (row < 0 || row >= rows) return ' ';
        return ch[row * cols + col];
    }

    int fgAt(int row, int col) {
        if (col < 0 || col >= cols) return DEFAULT_FG;
        if (!altActive) {
            int s = scroll.size();
            if (row < s) {
                Line l = scroll.get(row);
                return col < l.fg.length ? l.fg[col] : DEFAULT_FG;
            }
            row -= s;
        }
        if (row < 0 || row >= rows) return DEFAULT_FG;
        return fg[row * cols + col];
    }

    /** 取某格属性位（含 scrollback 行） */
    int attrAt(int row, int col) {
        if (col < 0 || col >= cols) return 0;
        if (!altActive) {
            int s = scroll.size();
            if (row < s) {
                Line l = scroll.get(row);
                return col < l.attr.length ? l.attr[col] : 0;
            }
            row -= s;
        }
        if (row < 0 || row >= rows) return 0;
        return attr[row * cols + col];
    }

    int attrFg() { return attrFg; }
    int attrBits() { return attrBits; }
    int scrollTop() { return top; }
    int scrollBot() { return bot; }

    /** row 这一行是不是上一行的软折行续行（复制时不该在两者之间插换行） */
    boolean isContinuation(int row) {
        if (row <= 0) return false;
        if (!altActive) {
            int s = scroll.size();
            if (row <= s) return scroll.get(row - 1).wrap;
            int r = row - s;
            return r - 1 < wrapNext.length && wrapNext[r - 1];
        }
        return row - 1 < wrapNext.length && wrapNext[row - 1];
    }

    /** 某行的纯文本；trimEnd=false 时保留行尾补的空格（软折行中间不能裁） */
    String rowText(int row, boolean trimEnd) {
        StringBuilder line = new StringBuilder(cols);
        for (int c = 0; c < cols; c++) {
            char ch1 = charAt(row, c);
            line.append(ch1 == 0 ? ' ' : ch1);
        }
        if (trimEnd) {
            int e = line.length();
            while (e > 0 && line.charAt(e - 1) == ' ') e--;
            return line.substring(0, e);
        }
        return line.toString();
    }

    /**
     * 把 [from,to) 行拼成纯文本：软折行直接接上（不插换行、不裁中间空格），
     * 只有真换行才断开。dumpText 与选区复制都走这里。
     */
    String joinRows(int from, int to) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (int r = Math.max(0, from); r < to && r < totalRows(); r++) {
            boolean cont = isContinuation(r);
            boolean openNext = isContinuation(r + 1);
            if (!first && !cont) sb.append('\n');
            first = false;
            sb.append(rowText(r, !openNext));
        }
        int e = sb.length();
        while (e > 0 && (sb.charAt(e - 1) == '\n' || sb.charAt(e - 1) == ' ')) e--;
        return sb.substring(0, e);
    }

    /** 把屏上内容导成纯文本（含历史），tailLines<=0 表示全要；用于长按复制 */
    String dumpText(int tailLines) {
        int total = totalRows();
        int from = 0;
        if (tailLines > 0 && total > tailLines) from = total - tailLines;
        return joinRows(from, total);
    }

    /** 当前屏 + 历史里找含关键字的行（大小写不敏感），返回行号，自上而下 */
    ArrayList<Integer> findRows(String kw) {
        ArrayList<Integer> out = new ArrayList<>();
        if (kw == null || kw.isEmpty()) return out;
        String k = kw.toLowerCase(Locale.ROOT);
        int total = totalRows();
        for (int r = 0; r < total; r++) {
            if (rowText(r, true).toLowerCase(Locale.ROOT).contains(k)) out.add(r);
        }
        return out;
    }

    void feed(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (state) {
                case 1:
                    if (c == '[') {
                        csi.setLength(0);
                        state = 2;
                    } else if (c == ']') {
                        state = 3;
                    } else if (c == '7') {
                        savedX = cx;
                        savedY = cy;
                        state = 0;
                    } else if (c == '8') {
                        cx = savedX;
                        cy = savedY;
                        state = 0;
                    } else if (c == 'M') {
                        reverseIndex();
                        state = 0;
                    } else if (c == '(' || c == ')' || c == '*' || c == '+') {
                        state = 4;
                    } else if (c == 'P' || c == '^' || c == '_' || c == 'X') {
                        /* DCS/PM/APC/SOS 都是字符串，必须整段吞掉，否则 vim 的 `ESC P zz ESC \`
                           会把中间内容当普通字符画到屏幕上 */
                        state = 6;
                    } else {
                        state = 0;
                    }
                    break;
                case 2:
                    if (c >= 0x40 && c <= 0x7e) {
                        dispatch(csi.toString(), c);
                        state = 0;
                    } else {
                        csi.append(c);
                    }
                    break;
                case 3:
                    if (c == 7) state = 0;
                    else if (c == 0x1b) state = 5;
                    break;
                case 4:
                    state = 0;
                    break;
                case 5:
                    if (c == '\\') state = 0;
                    else state = 3;
                    break;
                case 6:
                    if (c == 0x1b) state = 7;          // DCS 里遇 ESC，看下一个是否 ST 的 '\'
                    else if (c == 0x07) state = 0;     // 有些程序用 BEL 收尾
                    break;
                case 7:
                    if (c == '\\') state = 0;
                    else if (c == 0x1b) state = 7;
                    else state = 6;
                default:
                    ground(c);
            }
        }
    }

    private void ground(char c) {
        if (c == 0x1b) {
            state = 1;
            return;
        }
        switch (c) {
            case '\r':
                cx = 0;
                wrapPending = false;
                return;
            case '\n':
                wrapNext[cy] = false;      // 真换行：这一行的结尾不是折行
                lineFeed();
                wrapPending = false;
                return;
            case '\b':
                if (cx > 0) cx--;
                wrapPending = false;
                return;
            case '\t':
                cx = Math.min(cols - 1, (cx / 8 + 1) * 8);
                wrapPending = false;
                return;
            case 7:
                return;
            default:
                break;
        }
        if (c < 0x20) return;
        put(c);
    }

    private void put(char c) {
        int w = isWide(c) ? 2 : 1;
        if (wrapPending && autowrap) {
            cx = 0;
            wrapNext[cy] = true;          // 本行满了自动绕行：标成软折行
            lineFeed();
            wrapPending = false;
        }
        if (cx + w > cols) {
            if (autowrap) {
                cx = 0;
                wrapNext[cy] = true;
                lineFeed();
            } else {
                cx = Math.max(0, cols - w);   // ?7l：顶在最后一格反复覆盖
            }
        }
        int idx = cy * cols + cx;
        ch[idx] = c;
        fg[idx] = attrFg;
        attr[idx] = attrBits;
        if (w == 2 && cx + 1 < cols) {
            ch[idx + 1] = 0;         // 宽字符占位，绘制时跳过
            fg[idx + 1] = attrFg;
            attr[idx + 1] = attrBits;
        }
        cx += w;
        if (cx >= cols) {
            cx = cols - 1;
            wrapPending = autowrap;
        }
    }

    static boolean isWide(char c) {
        return (c >= 0x1100 && c <= 0x115F)
                || (c >= 0x2E80 && c <= 0xA4CF)
                || (c >= 0xAC00 && c <= 0xD7A3)
                || (c >= 0xF900 && c <= 0xFAFF)
                || (c >= 0xFE30 && c <= 0xFE6F)
                || (c >= 0xFF00 && c <= 0xFF60)
                || (c >= 0xFFE0 && c <= 0xFFE6);
    }

    private void lineFeed() {
        if (cy == bot) scrollUp();
        else if (cy < rows - 1) cy++;
    }

    private void reverseIndex() {
        if (cy == top) scrollDown();
        else if (cy > 0) cy--;
    }

    /** 在 DECSTBM 滚动区内上滚一行；整屏滚动时把滚出去的行存进 scrollback */
    private void scrollUp() {
        if (top == 0 && bot == rows - 1) {
            Line ln = new Line(Arrays.copyOfRange(ch, 0, cols),
                    Arrays.copyOfRange(fg, 0, cols),
                    Arrays.copyOfRange(attr, 0, cols),
                    wrapNext[0]);
            scroll.add(ln);
            if (scroll.size() > MAX_SCROLLBACK) scroll.remove(0);
        }
        if (bot > top) {
            int n = (bot - top) * cols;
            System.arraycopy(ch, (top + 1) * cols, ch, top * cols, n);
            System.arraycopy(fg, (top + 1) * cols, fg, top * cols, n);
            System.arraycopy(attr, (top + 1) * cols, attr, top * cols, n);
            System.arraycopy(wrapNext, top + 1, wrapNext, top, bot - top);
        }
        Arrays.fill(ch, bot * cols, bot * cols + cols, ' ');
        Arrays.fill(fg, bot * cols, bot * cols + cols, DEFAULT_FG);
        Arrays.fill(attr, bot * cols, bot * cols + cols, 0);
        wrapNext[bot] = false;
    }

    private void scrollDown() {
        if (bot > top) {
            int n = (bot - top) * cols;
            System.arraycopy(ch, top * cols, ch, (top + 1) * cols, n);
            System.arraycopy(fg, top * cols, fg, (top + 1) * cols, n);
            System.arraycopy(attr, top * cols, attr, (top + 1) * cols, n);
            System.arraycopy(wrapNext, top, wrapNext, top + 1, bot - top);
        }
        Arrays.fill(ch, top * cols, top * cols + cols, ' ');
        Arrays.fill(fg, top * cols, top * cols + cols, DEFAULT_FG);
        Arrays.fill(attr, top * cols, top * cols + cols, 0);
        wrapNext[top] = false;
    }

    // ---------------- CSI ----------------

    /** 私有模式（CSI ? Pm h/l）：只处理全屏程序真正依赖的几个 */
    private void privateMode(int[] p, boolean on) {
        for (int v : p) {
            if (v == 1049 || v == 47 || v == 1047) {
                if (on) enterAlt();
                else exitAlt();
            } else if (v == 25) {
                cursorVisible = on;
            } else if (v == 7) {
                autowrap = on;
                if (!on) wrapPending = false;
            }
        }
    }

    private void dispatch(String body, char cmd) {
        char f = 0;
        if (!body.isEmpty()) {
            f = body.charAt(0);
        }
        boolean priv = (f == '?' || f == '>' || f == '!' || f == '=');
        if (priv) {
            String rest = body.substring(1);
            if (f == '?' && (cmd == 'h' || cmd == 'l')) {
                privateMode(params(rest), cmd == 'h');
            }
            /* > 开头是 xterm 扩展（modifyOtherKeys 等），! 是软重置，其余私有序列一律不认 */
            return;
        }
        int[] p = params(body);
        int n = p.length > 0 ? Math.max(1, p[0]) : 1;
        switch (cmd) {
            case 'n':
                /* CSI 6n：光标位置报告，vim/readline 会在启动时问一次，不回就干等超时 */
                if (p0(p, 0) == 6) reply("\u001b[" + (cy + 1) + ";" + (cx + 1) + "R");
                break;
            case 's':
                savedX = cx;
                savedY = cy;
                break;
            case 'u':
                cx = clamp(savedX, 0, cols - 1);
                cy = clamp(savedY, 0, rows - 1);
                break;
            case 'A': cy = Math.max(0, cy - n); wrapPending = false; break;
            case 'B': cy = Math.min(rows - 1, cy + n); wrapPending = false; break;
            case 'C': cx = Math.min(cols - 1, cx + n); wrapPending = false; break;
            case 'D': cx = Math.max(0, cx - n); wrapPending = false; break;
            case 'E': cy = Math.min(rows - 1, cy + n); cx = 0; break;
            case 'F': cy = Math.max(0, cy - n); cx = 0; break;
            case 'G': cx = clamp(p0(p, 1) - 1, 0, cols - 1); break;
            case 'd': cy = clamp(p0(p, 1) - 1, 0, rows - 1); break;
            case 'H':
            case 'f':
                cy = clamp(p0(p, 1) - 1, 0, rows - 1);
                cx = clamp(p.length > 1 ? p[1] - 1 : 0, 0, cols - 1);
                wrapPending = false;
                break;
            case 'J': eraseDisplay(n); break;
            case 'K': eraseLine(n); break;
            case 'X': eraseChars(n); break;
            case 'L': insertLines(n); break;
            case 'M': deleteLines(n); break;
            case '@': insertChars(n); break;
            case 'P': deleteChars(n); break;
            case 'S': for (int i = 0; i < n; i++) scrollUp(); break;
            case 'T': for (int i = 0; i < n; i++) scrollDown(); break;
            case 'r': {
                /* DECSTBM：设置滚动区（1 基），无参或非法回整屏；标准还会把光标回首页 */
                int t = p.length > 0 && p[0] > 0 ? p[0] - 1 : 0;
                int b = p.length > 1 && p[1] > 0 ? p[1] - 1 : rows - 1;
                t = clamp(t, 0, rows - 1);
                b = clamp(b, 0, rows - 1);
                if (t < b) {
                    top = t;
                    bot = b;
                } else {
                    top = 0;
                    bot = rows - 1;
                }
                cx = 0;
                cy = top;
                wrapPending = false;
                break;
            }
            case 'm': sgr(p); break;
            default:
                if (priv) return;
                break;
        }
    }

    private static int p0(int[] p, int def) {
        return p.length > 0 && p[0] > 0 ? p[0] : def;
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static int[] params(String body) {
        if (body.isEmpty()) return new int[0];
        String[] parts = body.split(";");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = parts[i].isEmpty() ? 0 : Integer.parseInt(parts[i].trim());
            } catch (NumberFormatException e) {
                out[i] = 0;
            }
        }
        return out;
    }

    private void eraseDisplay(int mode) {
        if (mode == 2 || mode == 3) {
            Arrays.fill(ch, ' ');
            Arrays.fill(fg, DEFAULT_FG);
        } else if (mode == 1) {
            for (int y = 0; y <= cy; y++) {
                int end = (y == cy) ? cx : cols - 1;
                for (int x = 0; x <= end; x++) blank(x, y);
            }
        } else {
            for (int y = cy; y < rows; y++) {
                int start = (y == cy) ? cx : 0;
                for (int x = start; x < cols; x++) blank(x, y);
            }
        }
    }

    private void eraseLine(int mode) {
        int from = 0;
        int to = cols - 1;
        if (mode == 0) from = cx;
        else if (mode == 1) to = cx;
        for (int x = from; x <= to; x++) blank(x, cy);
    }

    private void eraseChars(int n) {
        for (int i = 0; i < n && cx + i < cols; i++) blank(cx + i, cy);
    }

    private void insertLines(int n) {
        for (int k = 0; k < n; k++) {
            System.arraycopy(ch, cy * cols, ch, (cy + 1) * cols, cols * (rows - cy - 1));
            System.arraycopy(fg, cy * cols, fg, (cy + 1) * cols, cols * (rows - cy - 1));
            System.arraycopy(attr, cy * cols, attr, (cy + 1) * cols, cols * (rows - cy - 1));
            Arrays.fill(ch, cy * cols, cy * cols + cols, ' ');
            Arrays.fill(fg, cy * cols, cy * cols + cols, DEFAULT_FG);
            Arrays.fill(attr, cy * cols, cy * cols + cols, 0);
        }
    }

    private void deleteLines(int n) {
        for (int k = 0; k < n; k++) {
            System.arraycopy(ch, (cy + 1) * cols, ch, cy * cols, cols * (rows - cy - 1));
            System.arraycopy(fg, (cy + 1) * cols, fg, cy * cols, cols * (rows - cy - 1));
            System.arraycopy(attr, (cy + 1) * cols, attr, cy * cols, cols * (rows - cy - 1));
            Arrays.fill(ch, (rows - 1) * cols, rows * cols, ' ');
            Arrays.fill(fg, (rows - 1) * cols, rows * cols, DEFAULT_FG);
            Arrays.fill(attr, (rows - 1) * cols, rows * cols, 0);
        }
    }

    private void insertChars(int n) {
        n = Math.min(n, cols - cx);
        if (n <= 0) return;
        int row = cy * cols;
        System.arraycopy(ch, row + cx, ch, row + cx + n, cols - cx - n);
        System.arraycopy(fg, row + cx, fg, row + cx + n, cols - cx - n);
        System.arraycopy(attr, row + cx, attr, row + cx + n, cols - cx - n);
        for (int i = 0; i < n; i++) blank(cx + i, cy);
    }

    private void deleteChars(int n) {
        n = Math.min(n, cols - cx);
        if (n <= 0) return;
        int row = cy * cols;
        System.arraycopy(ch, row + cx + n, ch, row + cx, cols - cx - n);
        System.arraycopy(fg, row + cx + n, fg, row + cx, cols - cx - n);
        System.arraycopy(attr, row + cx + n, attr, row + cx, cols - cx - n);
        for (int i = cols - n; i < cols; i++) blank(i, cy);
    }

    private void blank(int x, int y) {
        ch[y * cols + x] = ' ';
        fg[y * cols + x] = DEFAULT_FG;
        attr[y * cols + x] = 0;
    }

    // ---------------- SGR ----------------

    private void sgr(int[] p) {
        if (p.length == 0) {
            attrFg = DEFAULT_FG;
            attrBits = 0;
            return;
        }
        for (int i = 0; i < p.length; i++) {
            int v = p[i];
            if (v == 0) {
                attrFg = DEFAULT_FG;
                attrBits = 0;
            } else if (v == 1) {
                attrBits |= A_BOLD;
            } else if (v == 22) {
                attrBits &= ~A_BOLD;
            } else if (v == 4) {
                attrBits |= A_UNDER;
            } else if (v == 24) {
                attrBits &= ~A_UNDER;
            } else if (v == 7) {
                attrBits |= A_REVERSE;
            } else if (v == 27) {
                attrBits &= ~A_REVERSE;
            } else if (v >= 30 && v <= 37) {
                attrFg = PALETTE[v - 30];
            } else if (v == 39) {
                attrFg = DEFAULT_FG;
            } else if (v >= 90 && v <= 97) {
                attrFg = PALETTE[v - 90 + 8];
            } else if (v == 38) {
                if (i + 1 < p.length && p[i + 1] == 5) {
                    if (i + 2 < p.length) attrFg = xterm256(p[i + 2]);
                    i += 2;
                } else if (i + 4 < p.length && p[i + 1] == 2) {
                    attrFg = 0xFF000000 | (p[i + 2] << 16) | (p[i + 3] << 8) | p[i + 4];
                    i += 4;
                }
            } else if (v >= 40 && v <= 47 || v >= 100 && v <= 107 || v == 49) {
                // 背景色暂不支持（面板底色就是全部背景）
            }
        }
    }

    private static int xterm256(int n) {
        if (n < 0) return DEFAULT_FG;
        if (n < 16) return PALETTE[n];
        if (n < 232) {
            int i = n - 16;
            int r = i / 36;
            int g = (i % 36) / 6;
            int b = i % 6;
            return 0xFF000000 | (level(r) << 16) | (level(g) << 8) | level(b);
        }
        if (n < 256) {
            int gray = 8 + (n - 232) * 10;
            return 0xFF000000 | (gray << 16) | (gray << 8) | gray;
        }
        return DEFAULT_FG;
    }

    private static int level(int v) {
        return v == 0 ? 0 : 55 + v * 40;
    }

    private static final class Line {
        final char[] ch;
        final int[] fg;
        final int[] attr;
        /** 这一行末尾是自动折行（下一条历史行是它的续行） */
        final boolean wrap;

        Line(char[] c, int[] f, int[] a, boolean w) {
            ch = c;
            fg = f;
            attr = a;
            wrap = w;
        }
    }
}