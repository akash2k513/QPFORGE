package com.qpforge.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "paper_versions")
public class PaperVersion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public Long paperId;
    public int number;
    public String label;
    @Column(columnDefinition = "TEXT") public String json;
    public Instant createdAt = Instant.now();
}
