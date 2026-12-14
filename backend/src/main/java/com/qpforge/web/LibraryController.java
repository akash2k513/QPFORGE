package com.qpforge.web;

import com.qpforge.model.BankQuestion;
import com.qpforge.model.Material;
import com.qpforge.repo.BankRepo;
import com.qpforge.repo.MaterialRepo;
import com.qpforge.security.AuthUser;
import com.qpforge.service.Limits;
import com.qpforge.service.MaterialService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Each teacher's own learning materials and question bank. */
@RestController
@RequestMapping("/api")
public class LibraryController {
    private final MaterialRepo materialRepo;
    private final MaterialService materialService;
    private final BankRepo bank;

    public LibraryController(MaterialRepo materialRepo, MaterialService materialService, BankRepo bank) {
        this.materialRepo = materialRepo;
        this.materialService = materialService;
        this.bank = bank;
    }

    @GetMapping("/materials")
    public List<Material> materials(@AuthenticationPrincipal AuthUser u) { return materialRepo.findByOwnerId(u.id()); }

    @PostMapping("/materials")
    public Material upload(@RequestParam MultipartFile file, @RequestParam(defaultValue = "") String subject,
                           @AuthenticationPrincipal AuthUser u) throws IOException {
        return materialService.store(file, subject, u.id());
    }

    @DeleteMapping("/materials/{id}")
    public void deleteMaterial(@PathVariable Long id, @AuthenticationPrincipal AuthUser u) {
        materialRepo.findByIdAndOwnerId(id, u.id()).ifPresent(materialRepo::delete);
    }

    @GetMapping("/bank")
    public List<BankQuestion> bank(@RequestParam(defaultValue = "") String q, @AuthenticationPrincipal AuthUser u) {
        String needle = q.toLowerCase();
        return bank.findByOwnerId(u.id()).stream()
                .filter(b -> needle.isBlank() || ((b.text == null ? "" : b.text) + " " + (b.subject == null ? "" : b.subject)
                        + " " + (b.unit == null ? "" : b.unit)).toLowerCase().contains(needle))
                .sorted((a, b) -> b.createdAt.compareTo(a.createdAt)).toList();
    }

    @PostMapping("/bank")
    public BankQuestion save(@RequestBody BankQuestion q, @AuthenticationPrincipal AuthUser u) {
        if (q.text == null || q.text.isBlank() || q.text.length() > 4000) Limits.bad("Question text must be 1-4,000 characters.");
        if (q.answer != null && q.answer.length() > 4000) q.answer = q.answer.substring(0, 4000);
        if (bank.countByOwnerId(u.id()) >= 5000) Limits.bad("Your question bank is full.");
        q.id = null;
        q.ownerId = u.id();
        return bank.save(q);
    }

    @DeleteMapping("/bank/{id}")
    public void deleteBank(@PathVariable Long id, @AuthenticationPrincipal AuthUser u) {
        bank.findByIdAndOwnerId(id, u.id()).ifPresent(bank::delete);
    }
}
