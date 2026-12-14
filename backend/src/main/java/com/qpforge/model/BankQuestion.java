package com.qpforge.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "bank_questions")
public class BankQuestion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public Long ownerId;
    @Column(length = 4000) public String text;
    public String type;
    public int marks;
    public String difficulty;
    public String bloom;
    public String subject;
    public String unit;
    @Column(length = 4000) public String answer;
    public Instant createdAt = Instant.now();
}
