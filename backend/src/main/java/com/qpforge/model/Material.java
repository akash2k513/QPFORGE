package com.qpforge.model;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;

@Entity
@Table(name = "materials")
public class Material {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public Long ownerId;
    public String name;
    public String subject;
    public int chars;
    @JsonIgnore @Column(columnDefinition = "TEXT") public String text;
    public Instant createdAt = Instant.now();
}
