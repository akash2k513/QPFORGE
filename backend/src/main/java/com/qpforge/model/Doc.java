package com.qpforge.model;

import java.util.List;
import java.util.Map;

/** JSON shapes shared by the API, the AI prompts and the exporters. */
public final class Doc {
    private Doc() {}

    public record Question(String id, String text, String type, int marks, String difficulty, String bloom,
                           String unit, String source, List<String> options, String answer,
                           String explanation, String rubric) {}

    public record Section(String id, String title, String instructions, int marksPerQuestion, int attempt,
                          List<Question> questions) {}

    public record Header(String institution, String examName, String subject, String subjectCode,
                         String classOrSemester, String academicYear, String date, int durationMinutes,
                         int maxMarks, String instructions, String audience, String boardOrUniversity) {}

    public record PaperDoc(Header header, List<Section> sections, Map<String, Integer> weightage,
                           List<Long> materialIds) {}

    public record SectionSpec(String title, String type, int count, int attempt, int marks, String difficulty) {}

    public record GenerateRequest(Header header, List<SectionSpec> sections, Map<String, Integer> weightage,
                                  List<Long> materialIds, List<String> bloomLevels, String notes) {}

    public record Report(boolean ok, int displayedQuestions, int obtainableMarks, int maxMarks,
                         List<String> errors, List<String> warnings, Map<String, Integer> marksByDifficulty,
                         Map<String, Integer> marksByUnit, List<String> duplicates) {}

    public record EditRequest(PaperDoc paper, String instruction, String questionId, String sectionId) {}

    public record EditResult(PaperDoc paper, String changedQuestionId, String summary) {}

    public record SaveRequest(PaperDoc paper, String label) {}
}
