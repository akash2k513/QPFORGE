package com.qpforge.service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Splits learning materials into passages and picks the ones most relevant to a query (BM25 ranking), so a whole
 * textbook, or several books, can be used even though only part of it fits into one AI request.
 */
public final class Retrieval {
    private Retrieval() {}

    static final int CHUNK = 1500;
    private static final Pattern PAGE = Pattern.compile("\\[page (\\d+)]");
    private static final Pattern SPLIT = Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+");
    private static final Set<String> STOP = Set.of("the", "and", "for", "are", "was", "were", "with", "that", "this",
            "from", "has", "have", "had", "not", "but", "you", "your", "all", "can", "its", "into", "out", "who", "what",
            "when", "where", "which", "how", "why", "does", "did", "than", "then", "them", "they", "their", "there",
            "these", "those", "will", "would", "should", "could", "may", "might", "also", "any", "each", "such", "one",
            "two", "per", "use", "used", "using");

    public record Chunk(String file, String page, String text, Map<String, Integer> tf, int len) {}

    static List<String> tokens(String s) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        for (String t : SPLIT.split(s.toLowerCase(Locale.ROOT))) if (t.length() >= 2 && !STOP.contains(t)) out.add(t);
        return out;
    }

    /** Cuts one file's text into passages of about 1,500 characters, remembering the page each starts on. */
    public static List<Chunk> chunk(String file, String text) {
        List<Chunk> out = new ArrayList<>();
        StringBuilder buf = new StringBuilder();
        String page = "", bufPage = "";
        for (String raw : text.split("\\R")) {
            String line = raw.strip();
            Matcher m = PAGE.matcher(line);
            if (m.matches()) { page = m.group(1); continue; }
            if (line.isEmpty()) continue;
            for (int i = 0; i < line.length(); i += CHUNK) {
                if (buf.length() == 0) bufPage = page;
                buf.append(line, i, Math.min(line.length(), i + CHUNK)).append('\n');
                if (buf.length() >= CHUNK) { out.add(make(file, bufPage, buf.toString())); buf.setLength(0); }
            }
        }
        if (buf.length() > 0) out.add(make(file, bufPage, buf.toString()));
        return out;
    }

    private static Chunk make(String file, String page, String text) {
        Map<String, Integer> tf = new HashMap<>();
        List<String> toks = tokens(text);
        for (String t : toks) tf.merge(t, 1, Integer::sum);
        return new Chunk(file, page, text, tf, Math.max(1, toks.size()));
    }

    private static int cost(Chunk c) { return c.text().length() + c.file().length() + 20; }

    /** A searchable set of passages from all selected files. */
    public static final class Index {
        private final List<Chunk> chunks;
        private final Map<String, Integer> df = new HashMap<>();
        private final double avgLen;
        private final long totalCost;

        public Index(List<Chunk> chunks) {
            this.chunks = List.copyOf(chunks);
            long cost = 0, len = 0;
            for (Chunk c : this.chunks) {
                cost += cost(c);
                len += c.len();
                for (String t : c.tf().keySet()) df.merge(t, 1, Integer::sum);
            }
            this.totalCost = cost;
            this.avgLen = this.chunks.isEmpty() ? 1 : (double) len / this.chunks.size();
        }

        public boolean isEmpty() { return chunks.isEmpty(); }

        /** The raw text without labels, for the offline sample generator. */
        public String plainText(int max) {
            StringBuilder sb = new StringBuilder();
            for (Chunk c : chunks) {
                if (sb.length() >= max) break;
                sb.append(c.text()).append('\n');
            }
            return sb.toString();
        }

        /** The passages most relevant to the query, labelled like [book.pdf, p.42], within the character budget. */
        public String context(String query, int budget) {
            int n = chunks.size();
            if (n == 0) return "";
            List<Integer> picked = new ArrayList<>();
            if (totalCost <= budget) {
                for (int i = 0; i < n; i++) picked.add(i);
            } else {
                List<String> q = tokens(query);
                double[] score = new double[n];
                for (int i = 0; i < n; i++) {
                    Chunk c = chunks.get(i);
                    double s = 0;
                    for (String t : q) {
                        Integer f = c.tf().get(t);
                        if (f == null) continue;
                        int d = df.getOrDefault(t, 1);
                        double idf = Math.log(1 + (n - d + 0.5) / (d + 0.5));
                        s += idf * (f * 2.5) / (f + 1.5 * (0.25 + 0.75 * c.len() / avgLen));
                    }
                    score[i] = s;
                }
                Integer[] order = new Integer[n];
                for (int i = 0; i < n; i++) order[i] = i;
                Arrays.sort(order, (a, b) -> Double.compare(score[b], score[a]));
                if (score[order[0]] > 0) {
                    long used = 0;
                    for (int idx : order) {
                        if (score[idx] <= 0) break;
                        int cost = cost(chunks.get(idx));
                        if (!picked.isEmpty() && used + cost > budget) continue;
                        picked.add(idx);
                        used += cost;
                    }
                } else {
                    // No keyword overlap: spread evenly through the material.
                    int k = (int) Math.max(1, Math.min(n, budget / Math.max(1, totalCost / n)));
                    for (int j = 0; j < k; j++) picked.add(j * n / k);
                }
                Collections.sort(picked);
            }
            StringBuilder sb = new StringBuilder();
            for (int idx : picked) {
                Chunk c = chunks.get(idx);
                sb.append('[').append(c.file());
                if (!c.page().isEmpty()) sb.append(", p.").append(c.page());
                sb.append("]\n").append(c.text()).append('\n');
            }
            return sb.toString();
        }
    }
}
