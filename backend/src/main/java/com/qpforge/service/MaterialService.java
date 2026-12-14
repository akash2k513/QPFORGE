package com.qpforge.service;

import com.qpforge.model.Material;
import com.qpforge.repo.MaterialRepo;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Service
public class MaterialService {
    private final MaterialRepo repo;

    public MaterialService(MaterialRepo repo) { this.repo = repo; }

    public Material store(MultipartFile file, String subject, Long ownerId) throws IOException {
        if (repo.countByOwnerId(ownerId) >= 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You have reached the limit of 100 files.");
        String name = clean(file.getOriginalFilename());
        String lower = name.toLowerCase();
        boolean pdfFile = lower.endsWith(".pdf");
        if (!pdfFile && !lower.endsWith(".txt") && !lower.endsWith(".md"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF, TXT or MD files are allowed.");
        byte[] bytes = file.getBytes();
        String text;
        if (pdfFile) {
            if (bytes.length < 5 || !new String(bytes, 0, 5, StandardCharsets.ISO_8859_1).equals("%PDF-"))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This file is not a valid PDF.");
            try (PDDocument pdf = Loader.loadPDF(bytes)) {
                StringBuilder sb = new StringBuilder();
                PDFTextStripper stripper = new PDFTextStripper();
                for (int i = 1; i <= Math.min(pdf.getNumberOfPages(), 1500); i++) {
                    stripper.setStartPage(i);
                    stripper.setEndPage(i);
                    sb.append("[page ").append(i).append("]\n").append(stripper.getText(pdf)).append('\n');
                }
                text = sb.toString();
            } catch (IOException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This PDF could not be read.");
            }
        } else {
            for (byte x : bytes) if (x == 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This file is not plain text.");
            text = new String(bytes, StandardCharsets.UTF_8);
        }
        Material m = new Material();
        m.ownerId = ownerId;
        m.name = name;
        m.subject = subject == null ? "" : (subject.length() > 100 ? subject.substring(0, 100) : subject);
        m.text = text;
        m.chars = text.length();
        return repo.save(m);
    }

    private static String clean(String n) {
        if (n == null || n.isBlank()) return "upload";
        n = n.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");
        return n.length() > 120 ? n.substring(n.length() - 120) : n;
    }

    /** Splits the chosen files into passages so the most relevant ones can be picked for each AI request. */
    public Retrieval.Index index(List<Long> ids, Long ownerId) {
        if (ids == null || ids.isEmpty()) return new Retrieval.Index(List.of());
        List<Retrieval.Chunk> all = new ArrayList<>();
        for (Material m : repo.findByIdInAndOwnerId(ids, ownerId))
            all.addAll(Retrieval.chunk(m.name, m.text == null ? "" : m.text));
        return new Retrieval.Index(all);
    }
}
