package com.example.eoffice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@Table(name = "paper_directives", indexes = @Index(columnList = "document_id,id"))
public class PaperDirective {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "document_id", nullable = false)
    private Long documentId;
    @Column(nullable = false)
    private String fileName;
    @Column(nullable = false)
    private String mediaType;
    @Column(nullable = false)
    private String recordedBy;
    @Column(nullable = false)
    private LocalDateTime recordedAt;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String note;
    @Lob
    @Column(nullable = false, columnDefinition = "LONGBLOB")
    private byte[] content;
}
