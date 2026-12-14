package com.qpforge.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "papers")
public class PaperEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public Long ownerId;
    public String title;
    public String status = "DRAFT";
    public int version;
    @Column(columnDefinition = "TEXT") public String json;
    public Instant updatedAt = Instant.now();
}
