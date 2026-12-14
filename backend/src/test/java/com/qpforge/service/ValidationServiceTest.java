package com.qpforge.service;

import com.qpforge.model.Doc.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ValidationServiceTest {
    private final ValidationService validator = new ValidationService();

    private static Question q(String id, String text, int marks) {
        return new Question(id, text, "SHORT", marks, "Medium", "Understand", "Unit 1", "", null, "", "", "");
    }

    /** Questions use made-up unique words so the duplicate check never fires by accident. */
    private static Section section(String title, int shown, int attempt, int marks, String prefix) {
        List<Question> qs = new ArrayList<>();
        for (int i = 1; i <= shown; i++)
            qs.add(q(prefix + i, "alpha" + prefix + i + " beta" + prefix + i + " gamma" + prefix + i, marks));
        return new Section("s-" + prefix, title, "", marks, attempt, qs);
    }

    private static PaperDoc paper(int max, Section... sections) {
        Header h = new Header("School", "Term", "Physics", "PH1", "Class 10", "2026-27", "", 180, max, "", "SCHOOL", "CBSE");
        return new PaperDoc(h, List.of(sections), Map.of(), List.of());
    }

    @Test
    void marksAddUpWhenChoicesAreCounted() {
        // 20 x 1, any 5 of 7 x 4, any 4 of 6 x 10 = 20 + 20 + 40
        Report r = validator.validate(paper(80, section("Section A", 20, 20, 1, "a"),
                section("Section B", 7, 5, 4, "b"), section("Section C", 6, 4, 10, "c")));
        assertTrue(r.ok(), () -> "unexpected errors: " + r.errors());
        assertEquals(80, r.obtainableMarks());
        assertEquals(33, r.displayedQuestions());
    }

    @Test
    void flagsWhenObtainableMarksDifferFromMaximum() {
        Report r = validator.validate(paper(100, section("Section A", 20, 20, 1, "a"),
                section("Section B", 7, 5, 4, "b"), section("Section C", 6, 4, 10, "c")));
        assertFalse(r.ok());
        assertTrue(r.errors().stream().anyMatch(e -> e.contains("80")));
    }

    @Test
    void flagsWhenStudentsMustAnswerMoreThanShown() {
        Report r = validator.validate(paper(10, section("Section A", 3, 5, 2, "a")));
        assertFalse(r.ok());
    }

    @Test
    void flagsEmptySection() {
        Section empty = new Section("e", "Section E", "", 2, 1, List.of());
        assertFalse(validator.validate(paper(0, empty)).ok());
    }

    @Test
    void flagsIdenticalQuestionsAsDuplicates() {
        Section s = new Section("s", "Section A", "", 2, 2, List.of(
                q("1", "Explain Newton's second law of motion with an example", 2),
                q("2", "Explain Newton's second law of motion with an example", 2)));
        Report r = validator.validate(paper(4, s));
        assertEquals(1, r.duplicates().size());
    }

    @Test
    void warnsWhenQuestionMarksDifferFromSectionSetting() {
        Section s = new Section("s", "Section A", "", 2, 2, List.of(
                q("1", "alpha beta gamma", 2), q("2", "delta epsilon zeta", 3)));
        Report r = validator.validate(paper(4, s));
        assertFalse(r.warnings().isEmpty());
    }

    @Test
    void similarityIsOneForIdenticalAndZeroForDisjointText() {
        assertEquals(1.0, ValidationService.similarity("Define photosynthesis", "define PHOTOSYNTHESIS"), 1e-9);
        assertEquals(0.0, ValidationService.similarity("red green blue", "alpha beta gamma"), 1e-9);
    }

    @Test
    void similarityWorksForTamilText() {
        String a = "இந்திய அரசியலமைப்பு என்றால் என்ன";
        assertEquals(1.0, ValidationService.similarity(a, a), 1e-9);
        assertTrue(ValidationService.similarity(a, "ஒளிச்சேர்க்கை நடைபெறும் இடம் எது") < 0.3);
    }
}
