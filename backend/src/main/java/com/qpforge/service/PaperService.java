package com.qpforge.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qpforge.model.Doc.*;
import com.qpforge.model.PaperEntity;
import com.qpforge.model.PaperVersion;
import com.qpforge.repo.PaperRepo;
import com.qpforge.repo.PaperVersionRepo;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
public class PaperService {
    private final PaperRepo papers;
    private final PaperVersionRepo versions;
    private final ObjectMapper om;

    public PaperService(PaperRepo papers, PaperVersionRepo versions, ObjectMapper om) {
        this.papers = papers;
        this.versions = versions;
        this.om = om;
    }

    /** Papers are only visible to their owner; anyone else gets "not found". */
    public PaperEntity get(Long id, Long ownerId) {
        return papers.findById(id).filter(p -> ownerId.equals(p.ownerId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paper not found"));
    }

    public PaperDoc read(String json) {
        try { return om.readValue(json, PaperDoc.class); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    /** Saves the paper and snapshots it as a new version. Editing an approved paper returns it to draft. */
    @Transactional
    public PaperEntity save(Long id, PaperDoc doc, String label, Long ownerId) {
        Limits.paper(doc);
        try {
            PaperEntity p = id == null ? new PaperEntity() : get(id, ownerId);
            if (id == null) p.ownerId = ownerId;
            p.title = doc.header().examName() + " \u2013 " + doc.header().subject();
            p.json = om.writeValueAsString(doc);
            p.version += 1;
            p.status = "DRAFT";
            p.updatedAt = Instant.now();
            p = papers.save(p);
            PaperVersion v = new PaperVersion();
            v.paperId = p.id;
            v.number = p.version;
            String l = label == null || label.isBlank() ? (p.version == 1 ? "Generated draft" : "Saved edit") : label;
            v.label = l.length() > 100 ? l.substring(0, 100) : l;
            v.json = p.json;
            versions.save(v);
            return p;
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public PaperEntity setStatus(Long id, boolean approved, Long ownerId) {
        PaperEntity p = get(id, ownerId);
        p.status = approved ? "APPROVED" : "DRAFT";
        return papers.save(p);
    }
}
