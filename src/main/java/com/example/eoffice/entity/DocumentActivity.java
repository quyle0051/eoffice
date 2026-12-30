package com.example.eoffice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@Table(name = "document_activity", indexes = @Index(columnList = "kind,document_id,id"))
public class DocumentActivity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String kind;
    @Column(name = "document_id", nullable = false)
    private Long documentId;
    private String action;
    private Long actorId;
    private String actor;
    private Long recipientId;
    private String recipient;
    private String department;
    private String position;
    @Column(columnDefinition = "TEXT")
    private String note;
    @Column(nullable = false)
    private LocalDateTime occurredAt;
}
