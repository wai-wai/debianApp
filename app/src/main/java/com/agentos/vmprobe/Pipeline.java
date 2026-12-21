package com.agentos.vmprobe;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 流水线：一组命令步骤。默认按顺序串行执行；步骤命令末尾加孤立 & 表示与下一步同时跑。
 * 3.5.34 起支持 DAG 依赖：文件中多一个 deps: 段，每行「步骤号=依赖步骤号,依赖步骤号」，
 * 0 表示无依赖（新分支起点）；没写的步骤默认依赖上一步。没有 deps: 段的老文件仍按原来的线性方式运行。
 *
 * 存储用一行一条的纯文本（files/pipelines/&lt;id&gt;.pipe），故意不用 JSON——
 * 手机上出问题时用 cat 就能看明白，不需要工具。
 */
final class Pipeline {

    private static final String MAGIC = "#agentos-pipeline 1";
    static final int MAX_STEPS = 60;

    String id;
    String name = "";
    final List<String> steps = new ArrayList<>();
    /** 某一步失败后是否继续往下跑（默认失败即停） */
    boolean continueOnError = false;
    /**
     * DAG 显式依赖：key 为步骤下标（0 起），value 为前置步骤下标列表；空列表表示显式无依赖（起点）。
     * 没出现在 map 里的步骤默认依赖上一步。map 为空时表示老式线性模式（含 & 并行组）。
     */
    final Map<Integer, List<Integer>> deps = new LinkedHashMap<>();

    Pipeline(String id) {
        this.id = id;
    }

    static File dir(File files) {
        return new File(files, "pipelines");
    }

    static List<Pipeline> list(File files) {
        File[] fs = dir(files).listFiles((d, n) -> n.endsWith(".pipe"));
        List<Pipeline> out = new ArrayList<>();
        if (fs == null) return out;
        Arrays.sort(fs, Comparator.comparingLong(File::lastModified).reversed());
        for (File f : fs) {
            Pipeline p = load(f);
            if (p != null) out.add(p);
        }
        return out;
    }

    static Pipeline load(File f) {
        try {
            String all = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            String id = f.getName().replace(".pipe", "");
            Pipeline p = new Pipeline(id);
            boolean inSteps = false;
            boolean inDeps = false;
            StringBuilder depText = new StringBuilder();
            for (String raw : all.split("\n", -1)) {
                String line = raw.endsWith("\r") ? raw.substring(0, raw.length() - 1) : raw;
                if (line.equals(MAGIC)) continue;
                if (inSteps) {
                    if (line.trim().equals("deps:")) {
                        inSteps = false;
                        inDeps = true;
                    } else if (!line.trim().isEmpty()) {
                        p.steps.add(line);
                    }
                    continue;
                }
                if (inDeps) {
                    if (!line.trim().isEmpty()) depText.append(line).append('\n');
                    continue;
                }
                if (line.startsWith("name=")) p.name = line.substring(5);
                else if (line.startsWith("continue=")) p.continueOnError = "1".equals(line.substring(9));
                else if (line.equals("steps:")) inSteps = true;
            }
            if (depText.length() > 0) {
                p.deps.putAll(parseDeps(depText.toString(), p.steps.size()));
            }
            if (p.name.isEmpty()) p.name = "未命名流水线";
            return p;
        } catch (Throwable t) {
            return null;
        }
    }

    void save(File files) throws IOException {
        File d = dir(files);
        //noinspection ResultOfMethodCallIgnored
        d.mkdirs();
        StringBuilder sb = new StringBuilder();
        sb.append(MAGIC).append('\n');
        sb.append("name=").append(name).append('\n');
        sb.append("continue=").append(continueOnError ? 1 : 0).append('\n');
        sb.append("steps:\n");
        for (String s : steps) sb.append(s).append('\n');
        if (!deps.isEmpty()) {
            sb.append("deps:\n");
            for (Map.Entry<Integer, List<Integer>> e : new TreeMap<>(deps).entrySet()) {
                sb.append(e.getKey() + 1).append('=');
                if (e.getValue() == null || e.getValue().isEmpty()) {
                    sb.append('0');
                } else {
                    for (int k = 0; k < e.getValue().size(); k++) {
                        if (k > 0) sb.append(',');
                        sb.append(e.getValue().get(k) + 1);
                    }
                }
                sb.append('\n');
            }
        }
        try (FileWriter w = new FileWriter(new File(d, id + ".pipe"))) {
            w.write(sb.toString());
        }
    }

    void delete(File files) {
        //noinspection ResultOfMethodCallIgnored
        new File(dir(files), id + ".pipe").delete();
    }

    /** 行数过多没有意义，界面也放不下 */
    int stepCount() {
        return steps.size();
    }

    boolean hasDag() {
        return !deps.isEmpty();
    }

    /** 编辑器里的依赖文本：每行 步骤号=依赖号（1 起），显式无依赖写 0；没有依赖返回空串 */
    String toDepsText() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, List<Integer>> e : new TreeMap<>(deps).entrySet()) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.getKey() + 1).append('=');
            if (e.getValue() == null || e.getValue().isEmpty()) {
                sb.append('0');
            } else {
                for (int k = 0; k < e.getValue().size(); k++) {
                    if (k > 0) sb.append(',');
                    sb.append(e.getValue().get(k) + 1);
                }
            }
        }
        return sb.toString();
    }

    void setDeps(Map<Integer, List<Integer>> m) {
        deps.clear();
        if (m != null) {
            for (Map.Entry<Integer, List<Integer>> e : m.entrySet()) {
                deps.put(e.getKey(), new ArrayList<>(e.getValue()));
            }
        }
    }

    /**
     * 解析并校验编辑框里的依赖文本。返回的 map 和 deps 字段同结构（0 起下标，空列表=显式起点）。
     * 校验：格式、范围、不能依赖自己、0 不能和别的号混写、不能有环。
     */
    static Map<Integer, List<Integer>> parseDeps(String text, int n) {
        LinkedHashMap<Integer, List<Integer>> out = new LinkedHashMap<>();
        if (text == null) return out;
        String[] lines = text.split("\n", -1);
        Pattern pat = Pattern.compile("^(\\d+)\\s*(?:=|:|：|->)\\s*(\\S+)\\s*$");
        for (int li = 0; li < lines.length; li++) {
            String line = lines[li].trim();
            if (line.isEmpty()) continue;
            Matcher m = pat.matcher(line);
            if (!m.matches()) {
                throw new IllegalArgumentException("第 " + (li + 1) + " 行格式应为 步骤号=依赖号，例如 3=1,2 或 5=0");
            }
            int target;
            try {
                target = Integer.parseInt(m.group(1));
            } catch (Throwable t) {
                throw new IllegalArgumentException("第 " + (li + 1) + " 行步骤号不是数字");
            }
            if (target < 1 || target > n) {
                throw new IllegalArgumentException("第 " + (li + 1) + " 行步骤号 " + target + " 超出范围 1~" + n);
            }
            String rhs = m.group(2);
            List<Integer> list = new ArrayList<>();
            boolean root = false;
            for (String tok : rhs.split("[,，、]+")) {
                String s = tok.trim();
                if (s.isEmpty()) continue;
                int v;
                try {
                    v = Integer.parseInt(s);
                } catch (Throwable t) {
                    throw new IllegalArgumentException("第 " + (li + 1) + " 行依赖号「" + s + "」不是数字");
                }
                if (v == 0) {
                    root = true;
                } else if (v < 1 || v > n) {
                    throw new IllegalArgumentException("第 " + (li + 1) + " 行依赖号 " + v + " 超出范围 1~" + n);
                } else {
                    if (v == target) throw new IllegalArgumentException("第 " + (li + 1) + " 行第 " + target + " 步不能依赖自己");
                    if (!list.contains(v - 1)) list.add(v - 1);
                }
            }
            if (root) {
                if (!list.isEmpty()) throw new IllegalArgumentException("第 " + (li + 1) + " 行：0 表示无依赖，不能和其它依赖号同时写");
                list.clear();
            } else if (list.isEmpty()) {
                throw new IllegalArgumentException("第 " + (li + 1) + " 行缺少依赖号；无依赖请写 0");
            }
            out.put(target - 1, list);
        }
        effectiveDeps(out, n); // 环检测
        return out;
    }

    /** 把「显式依赖 + 未写步骤默认依赖上一步」展开成每一步的依赖表，并顺手检查环 */
    static List<List<Integer>> effectiveDeps(Map<Integer, List<Integer>> explicit, int n) {
        List<List<Integer>> g = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            List<Integer> d = new ArrayList<>();
            if (explicit != null && explicit.containsKey(i)) {
                List<Integer> src = explicit.get(i);
                if (src != null) d.addAll(src);
            } else if (i > 0) {
                d.add(i - 1);
            }
            g.add(d);
        }
        // Kahn 拓扑
        int[] indeg = new int[n];
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i < n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < n; i++) {
            for (int d : g.get(i)) {
                if (d < 0 || d >= n || d == i) throw new IllegalArgumentException("第 " + (i + 1) + " 步依赖不合法");
                next.get(d).add(i);
                indeg[i]++;
            }
        }
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int i = 0; i < n; i++) if (indeg[i] == 0) q.add(i);
        int seen = 0;
        while (!q.isEmpty()) {
            int u = q.poll();
            seen++;
            for (int v : next.get(u)) {
                if (--indeg[v] == 0) q.add(v);
            }
        }
        if (seen != n) {
            throw new IllegalArgumentException("依赖关系存在循环，请检查是否互相依赖");
        }
        return g;
    }

    /** 当前流水线的实际依赖表；非 DAG 模式返回 null */
    List<List<Integer>> edges() {
        if (!hasDag()) return null;
        return effectiveDeps(deps, steps.size());
    }

    /**
     * 这一步是否要和下一步「同时跑」。
     *
     * <p>用 shell 直觉的写法：命令末尾加一个孤立的 {@code &}（如 {@code echo A &}）。
     * 约定比另开一份 JSON 元数据更省事——手写、cat 都看得懂，也能直接粘到普通 shell 里理解。
     * 最后一步的 {@code &} 没有「下一步」，按串行处理。DAG 模式下按依赖表调度，不再使用这个标记。
     */
    boolean parallelAt(int i) {
        if (i < 0 || i + 1 >= steps.size()) return false;
        return endsWithAmp(steps.get(i));
    }

    static boolean endsWithAmp(String cmd) {
        String s = cmd.trim();
        return s.length() > 1 && s.endsWith("&") && !s.endsWith("&&");
    }

    /** 真正交给运行时执行的命令：去掉末尾那个并行标记 */
    static String stripParallel(String cmd) {
        if (!endsWithAmp(cmd)) return cmd;
        String s = cmd.trim();
        return s.substring(0, s.length() - 1).trim();
    }
}