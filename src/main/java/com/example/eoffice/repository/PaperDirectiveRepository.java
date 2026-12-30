package com.example.eoffice.repository;

import com.example.eoffice.entity.PaperDirective;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PaperDirectiveRepository extends JpaRepository<PaperDirective, Long> {
    record Summary(Long id, String fileName, String recordedBy, LocalDateTime recordedAt, String note) { }

    List<Summary> findByDocumentIdOrderByIdDesc(Long documentId);
    Optional<PaperDirective> findByIdAndDocumentId(Long id, Long documentId);
}
