package com.qpforge.service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.HeaderFooter;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.qpforge.model.Doc;
import org.apache.poi.wp.usermodel.HeaderFooterType;
import org.apache.poi.xwpf.usermodel.*;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.List;

@Service
public class ExportService {

    private static String ins(Doc.Section s) {
        int n = s.questions().size();
        int a = s.attempt() <= 0 ? n : s.attempt();
        String lead = a < n ? "Answer any " + a + " of " + n + " questions" : "Answer all questions";
        return lead + "  (" + a + " \u00d7 " + s.marksPerQuestion() + " = " + a * s.marksPerQuestion() + " marks)";
    }

    private static String title(Doc.Header h) {
        return h.subject() + (h.subjectCode() == null || h.subjectCode().isBlank() ? "" : " (" + h.subjectCode() + ")");
    }

    public byte[] pdf(Doc.PaperDoc d, boolean key) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 56, 56, 56, 64);
            PdfWriter.getInstance(doc, out);
            HeaderFooter footer = new HeaderFooter(new Phrase("Page ", f(9, false)), true);
            footer.setAlignment(Element.ALIGN_CENTER);
            footer.setBorder(Rectangle.NO_BORDER);
            doc.setFooter(footer);
            doc.open();
            Doc.Header h = d.header();
            center(doc, h.institution(), 15, true);
            center(doc, h.examName() + (key ? " \u2013 Answer Key & Marking Scheme" : ""), 12, true);
            center(doc, title(h), 11, false);
            PdfPTable t = new PdfPTable(2);
            t.setWidthPercentage(100);
            t.setSpacingBefore(8);
            t.setSpacingAfter(8);
            cell(t, "Class / Semester: " + h.classOrSemester() + "   Year: " + h.academicYear(), Element.ALIGN_LEFT);
            cell(t, "Date: " + h.date(), Element.ALIGN_RIGHT);
            cell(t, "Duration: " + h.durationMinutes() + " minutes", Element.ALIGN_LEFT);
            cell(t, "Maximum Marks: " + h.maxMarks(), Element.ALIGN_RIGHT);
            doc.add(t);
            if (h.instructions() != null && !h.instructions().isBlank()) {
                doc.add(new Paragraph("General instructions", f(10, true)));
                doc.add(new Paragraph(h.instructions(), f(10, false)));
            }
            int n = 1;
            for (Doc.Section s : d.sections()) {
                Paragraph sh = new Paragraph(s.title(), f(12, true));
                sh.setAlignment(Element.ALIGN_CENTER);
                sh.setSpacingBefore(14);
                doc.add(sh);
                Paragraph si = new Paragraph(ins(s), f(9.5f, false));
                si.setAlignment(Element.ALIGN_CENTER);
                si.setSpacingAfter(6);
                doc.add(si);
                for (Doc.Question q : s.questions()) {
                    Paragraph p = new Paragraph(n++ + ".  " + q.text() + "   [" + q.marks() + "]", f(10.5f, false));
                    p.setSpacingBefore(5);
                    doc.add(p);
                    if (q.options() != null)
                        for (int i = 0; i < q.options().size(); i++)
                            doc.add(new Paragraph("      (" + (char) ('a' + i) + ") " + q.options().get(i), f(10, false)));
                    if (key) {
                        doc.add(new Paragraph("      Answer: " + nz(q.answer()), f(10, true)));
                        if (!nz(q.explanation()).isEmpty()) doc.add(new Paragraph("      " + q.explanation(), f(9.5f, false)));
                        if (!nz(q.rubric()).isEmpty()) doc.add(new Paragraph("      Marking: " + q.rubric(), f(9.5f, false)));
                    }
                }
            }
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("PDF export failed", e);
        }
    }

    public byte[] docx(Doc.PaperDoc d, boolean key) {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Doc.Header h = d.header();
            para(doc, h.institution(), 15, true, ParagraphAlignment.CENTER);
            para(doc, h.examName() + (key ? " \u2013 Answer Key & Marking Scheme" : ""), 12, true, ParagraphAlignment.CENTER);
            para(doc, title(h), 11, false, ParagraphAlignment.CENTER);
            para(doc, "Class / Semester: " + h.classOrSemester() + "    Year: " + h.academicYear() + "    Date: " + h.date(), 10, false, ParagraphAlignment.LEFT);
            para(doc, "Duration: " + h.durationMinutes() + " minutes    Maximum Marks: " + h.maxMarks(), 10, true, ParagraphAlignment.LEFT);
            if (h.instructions() != null && !h.instructions().isBlank()) {
                para(doc, "General instructions", 10, true, ParagraphAlignment.LEFT);
                para(doc, h.instructions(), 10, false, ParagraphAlignment.LEFT);
            }
            int n = 1;
            for (Doc.Section s : d.sections()) {
                para(doc, s.title(), 12, true, ParagraphAlignment.CENTER);
                para(doc, ins(s), 9.5, false, ParagraphAlignment.CENTER);
                for (Doc.Question q : s.questions()) {
                    para(doc, n++ + ".  " + q.text() + "   [" + q.marks() + "]", 10.5, false, ParagraphAlignment.LEFT);
                    List<String> opts = q.options();
                    if (opts != null)
                        for (int i = 0; i < opts.size(); i++)
                            para(doc, "      (" + (char) ('a' + i) + ") " + opts.get(i), 10, false, ParagraphAlignment.LEFT);
                    if (key) {
                        para(doc, "      Answer: " + nz(q.answer()), 10, true, ParagraphAlignment.LEFT);
                        if (!nz(q.explanation()).isEmpty()) para(doc, "      " + q.explanation(), 9.5, false, ParagraphAlignment.LEFT);
                        if (!nz(q.rubric()).isEmpty()) para(doc, "      Marking: " + q.rubric(), 9.5, false, ParagraphAlignment.LEFT);
                    }
                }
            }
            XWPFFooter ft = doc.createFooter(HeaderFooterType.DEFAULT);
            XWPFParagraph fp = ft.createParagraph();
            fp.setAlignment(ParagraphAlignment.CENTER);
            fp.createRun().setText("Page ");
            fp.getCTP().addNewFldSimple().setInstr("PAGE \\* MERGEFORMAT");
            doc.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("DOCX export failed", e);
        }
    }

    private static void para(XWPFDocument doc, String text, double size, boolean bold, ParagraphAlignment al) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(al);
        p.setSpacingAfter(80);
        XWPFRun r = p.createRun();
        r.setText(nz(text));
        r.setBold(bold);
        r.setFontSize((int) Math.round(size));
        r.setFontFamily("Times New Roman");
    }

    private static Font f(float size, boolean bold) {
        return FontFactory.getFont(FontFactory.TIMES_ROMAN, size, bold ? Font.BOLD : Font.NORMAL);
    }

    private static void center(Document doc, String text, float size, boolean bold) throws Exception {
        Paragraph p = new Paragraph(nz(text), f(size, bold));
        p.setAlignment(Element.ALIGN_CENTER);
        doc.add(p);
    }

    private static void cell(PdfPTable t, String text, int align) {
        PdfPCell c = new PdfPCell(new Phrase(text, f(10, false)));
        c.setBorder(Rectangle.NO_BORDER);
        c.setHorizontalAlignment(align);
        t.addCell(c);
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
