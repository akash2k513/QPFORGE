package com.qpforge.service;

import com.qpforge.model.Doc.*;
import org.springframework.stereotype.Service;

import java.util.*;

/** Checks the maths of the paper: shown vs. answerable questions, marks, mix and duplicates. */
@Service
public class ValidationService {

    public Report validate(PaperDoc p) {
        List<String> errors = new ArrayList<>(), warnings = new ArrayList<>(), dups = new ArrayList<>();
        Map<String, Integer> byDiff = new LinkedHashMap<>(), byUnit = new LinkedHashMap<>();
        List<Question> all = new ArrayList<>();
        int shown = 0, obtainable = 0;
        int max = p.header() == null ? 0 : p.header().maxMarks();

        for (Section s : nz(p.sections())) {
            List<Question> qs = nz(s.questions());
            shown += qs.size();
            int attempt = s.attempt() <= 0 ? qs.size() : s.attempt();
            if (qs.isEmpty()) errors.add(s.title() + " has no questions.");
            if (attempt > qs.size())
                errors.add(s.title() + ": students must answer " + attempt + " but only " + qs.size() + " are shown.");
            for (Question q : qs) {
                if (q.marks() != s.marksPerQuestion())
                    warnings.add(s.title() + ": a question carries " + q.marks() + " marks but the section is set to "
                            + s.marksPerQuestion() + " each.");
                if (q.text() == null || q.text().isBlank()) errors.add(s.title() + " has an empty question.");
                byDiff.merge(orElse(q.difficulty(), "Unspecified"), q.marks(), Integer::sum);
                byUnit.merge(orElse(q.unit(), "Unspecified"), q.marks(), Integer::sum);
                all.add(q);
            }
            obtainable += Math.min(attempt, qs.size()) * s.marksPerQuestion();
        }

        if (max > 0 && obtainable != max)
            errors.add("Students can score " + obtainable + " marks, but Maximum Marks is " + max + ".");

        // Chapter / unit weightage (compared to the share of marks shown on the paper).
        int totalShown = byUnit.values().stream().mapToInt(i -> i).sum();
        if (p.weightage() != null && totalShown > 0)
            p.weightage().forEach((unit, target) -> {
                int actual = Math.round(100f * byUnit.getOrDefault(unit, 0) / totalShown);
                if (Math.abs(actual - target) > 15)
                    warnings.add(unit + " has " + actual + "% of the marks; the target was " + target + "%.");
            });

        for (int i = 0; i < all.size(); i++)
            for (int j = i + 1; j < all.size(); j++)
                if (similarity(all.get(i).text(), all.get(j).text()) > 0.7)
                    dups.add("Questions " + (i + 1) + " and " + (j + 1) + " look alike.");

        return new Report(errors.isEmpty(), shown, obtainable, max, errors,
                warnings.stream().distinct().toList(), byDiff, byUnit, dups);
    }

    static double similarity(String a, String b) {
        Set<String> x = tokens(a), y = tokens(b);
        if (x.isEmpty() || y.isEmpty()) return 0;
        Set<String> inter = new HashSet<>(x);
        inter.retainAll(y);
        Set<String> union = new HashSet<>(x);
        union.addAll(y);
        return (double) inter.size() / union.size();
    }

    private static Set<String> tokens(String s) {
        if (s == null) return Set.of();
        return new HashSet<>(Arrays.asList(s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}\\s]", " ").trim().split("\\s+")));
    }

    private static <T> List<T> nz(List<T> l) { return l == null ? List.of() : l; }
    private static String orElse(String s, String d) { return s == null || s.isBlank() ? d : s; }
}
