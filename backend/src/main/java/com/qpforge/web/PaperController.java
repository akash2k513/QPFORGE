package com.qpforge.web;

import com.qpforge.model.Doc.*;
import com.qpforge.model.PaperEntity;
import com.qpforge.model.PaperVersion;
import com.qpforge.repo.PaperRepo;
import com.qpforge.repo.PaperVersionRepo;
import com.qpforge.security.AuthUser;
import com.qpforge.service.*;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class PaperController {
    private final PaperService papers;
    private final PaperRepo paperRepo;
    private final PaperVersionRepo versionRepo;
    private final AiService ai;
    private final MaterialService materials;
    private final ValidationService validator;
    private final ExportService exporter;
    private final JobService jobs;

    public PaperController(PaperService papers, PaperRepo paperRepo, PaperVersionRepo versionRepo, AiService ai,
                           MaterialService materials, ValidationService validator, ExportService exporter, JobService jobs) {
        this.papers = papers;
        this.paperRepo = paperRepo;
        this.versionRepo = versionRepo;
        this.ai = ai;
        this.materials = materials;
        this.validator = validator;
        this.exporter = exporter;
        this.jobs = jobs;
    }

    private Map<String, Object> view(PaperEntity p) {
        return Map.of("id", p.id, "title", p.title, "status", p.status, "version", p.version,
                "updatedAt", p.updatedAt.toString(), "paper", papers.read(p.json));
    }

    @GetMapping("/config")
    public Map<String, Object> config() { return Map.of("aiEnabled", ai.enabled()); }

    @GetMapping("/jobs/{id}")
    public Map<String, Object> job(@PathVariable String id, @AuthenticationPrincipal AuthUser u) {
        JobService.Job j = jobs.get(id, u.id());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", j.status);
        m.put("message", j.message);
        if (j.error != null) m.put("error", j.error);
        if ("DONE".equals(j.status)) m.put("result", j.result);
        return m;
    }

    @GetMapping("/papers")
    public List<Map<String, Object>> list(@AuthenticationPrincipal AuthUser u) {
        return paperRepo.findByOwnerId(u.id()).stream()
                .sorted((a, b) -> b.updatedAt.compareTo(a.updatedAt))
                .map(p -> Map.<String, Object>of("id", p.id, "title", p.title, "status", p.status,
                        "version", p.version, "updatedAt", p.updatedAt.toString())).toList();
    }

    @PostMapping("/papers/generate")
    public Map<String, Object> generate(@RequestBody GenerateRequest req, @AuthenticationPrincipal AuthUser u) {
        Limits.spec(req);
        Long uid = u.id();
        Retrieval.Index idx = materials.index(req.materialIds(), uid);
        JobService.Job j = jobs.submit(uid, progress -> view(papers.save(null, ai.generate(req, idx, progress), "Generated draft", uid)));
        return Map.of("jobId", j.id);
    }

    @GetMapping("/papers/{id}")
    public Map<String, Object> get(@PathVariable Long id, @AuthenticationPrincipal AuthUser u) {
        return view(papers.get(id, u.id()));
    }

    @PutMapping("/papers/{id}")
    public Map<String, Object> save(@PathVariable Long id, @RequestBody SaveRequest req, @AuthenticationPrincipal AuthUser u) {
        return view(papers.save(id, req.paper(), req.label(), u.id()));
    }

    @DeleteMapping("/papers/{id}")
    public void delete(@PathVariable Long id, @AuthenticationPrincipal AuthUser u) {
        paperRepo.delete(papers.get(id, u.id()));
        versionRepo.deleteAll(versionRepo.findByPaperIdOrderByNumberDesc(id));
    }

    @PostMapping("/papers/{id}/approve")
    public Map<String, Object> approve(@PathVariable Long id, @RequestBody Map<String, Boolean> body,
                                       @AuthenticationPrincipal AuthUser u) {
        boolean approve = Boolean.TRUE.equals(body.get("approved"));
        if (approve) {
            Report r = validator.validate(papers.read(papers.get(id, u.id()).json));
            if (!r.ok()) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Fix these before approving: " + String.join(" ", r.errors()));
        }
        return view(papers.setStatus(id, approve, u.id()));
    }

    @GetMapping("/papers/{id}/versions")
    public List<Map<String, Object>> versions(@PathVariable Long id, @AuthenticationPrincipal AuthUser u) {
        papers.get(id, u.id());
        return versionRepo.findByPaperIdOrderByNumberDesc(id).stream()
                .map(v -> Map.<String, Object>of("number", v.number, "label", v.label, "createdAt", v.createdAt.toString())).toList();
    }

    @GetMapping("/papers/{id}/versions/{n}")
    public PaperDoc version(@PathVariable Long id, @PathVariable int n, @AuthenticationPrincipal AuthUser u) {
        papers.get(id, u.id());
        PaperVersion v = versionRepo.findByPaperIdAndNumber(id, n)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Version not found"));
        return papers.read(v.json);
    }

    @PostMapping("/papers/{id}/versions/{n}/restore")
    public Map<String, Object> restore(@PathVariable Long id, @PathVariable int n, @AuthenticationPrincipal AuthUser u) {
        return view(papers.save(id, version(id, n, u), "Restored version " + n, u.id()));
    }

    @PostMapping("/validate")
    public Report validate(@RequestBody PaperDoc doc) {
        Limits.paper(doc);
        return validator.validate(doc);
    }

    @PostMapping("/ai/edit")
    public EditResult edit(@RequestBody EditRequest req, @AuthenticationPrincipal AuthUser u) {
        Limits.paper(req.paper());
        if (req.instruction() == null || req.instruction().isBlank() || req.instruction().length() > 1000)
            Limits.bad("Write an instruction of up to 1,000 characters.");
        return ai.edit(req, materials.index(req.paper().materialIds(), u.id()));
    }

    @PostMapping("/ai/answer-key")
    public Map<String, Object> answerKey(@RequestBody PaperDoc doc, @AuthenticationPrincipal AuthUser u) {
        Limits.paper(doc);
        Long uid = u.id();
        Retrieval.Index idx = materials.index(doc.materialIds(), uid);
        JobService.Job j = jobs.submit(uid, progress -> ai.answerKey(doc, idx, progress));
        return Map.of("jobId", j.id);
    }

    /** Only approved papers can be downloaded, so what is printed is what the teacher signed off. */
    @GetMapping("/papers/{id}/export")
    public ResponseEntity<byte[]> export(@PathVariable Long id, @RequestParam(defaultValue = "pdf") String format,
                                         @RequestParam(defaultValue = "false") boolean key,
                                         @AuthenticationPrincipal AuthUser u) {
        PaperEntity p = papers.get(id, u.id());
        if (!"APPROVED".equals(p.status))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Approve the paper before downloading it.");
        PaperDoc doc = papers.read(p.json);
        boolean pdf = !"docx".equalsIgnoreCase(format);
        byte[] bytes = pdf ? exporter.pdf(doc, key) : exporter.docx(doc, key);
        String name = (key ? "answer-key-" : "question-paper-") + id + (pdf ? ".pdf" : ".docx");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(pdf ? MediaType.APPLICATION_PDF
                        : MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .body(bytes);
    }
}
