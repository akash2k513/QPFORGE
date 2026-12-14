package com.qpforge.service;

import com.qpforge.model.Doc.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Size limits so one request cannot trigger huge AI calls or oversized documents. */
public final class Limits {
    private Limits() {}

    public static void bad(String m) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }

    public static void paper(PaperDoc d) {
        if (d == null || d.header() == null || d.sections() == null) bad("Invalid paper.");
        if (d.sections().size() > 30) bad("A paper can have at most 30 sections.");
        int n = 0;
        for (Section s : d.sections()) {
            if (s.id() == null || s.questions() == null) bad("Invalid section.");
            n += s.questions().size();
            for (Question q : s.questions()) {
                if (q.id() == null) bad("Invalid question.");
                if (q.text() != null && q.text().length() > 5000) bad("A question is too long (limit 5,000 characters).");
            }
        }
        if (n > 400) bad("A paper can have at most 400 questions.");
    }

    public static void spec(GenerateRequest r) {
        if (r == null || r.header() == null || r.sections() == null || r.sections().isEmpty()) bad("Invalid request.");
        if (r.sections().size() > 15) bad("Use at most 15 sections.");
        int total = 0;
        for (SectionSpec s : r.sections()) {
            if (s.count() < 1 || s.count() > 100 || s.marks() < 1) bad("Each section needs 1-100 questions and positive marks.");
            total += s.count();
        }
        if (total > 200) bad("Use at most 200 questions in total.");
        if (r.notes() != null && r.notes().length() > 5000) bad("Notes are too long.");
    }
}
