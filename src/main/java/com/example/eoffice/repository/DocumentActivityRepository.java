package com.example.eoffice.repository;

import com.example.eoffice.entity.DocumentActivity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface DocumentActivityRepository extends JpaRepository<DocumentActivity, Long> {
    boolean existsByKindAndDocumentIdAndActorIdAndAction(String kind, Long documentId, Long actorId, String action);

    @Query("""
            select a from DocumentActivity a
            where a.kind = :kind and a.documentId = :id
              and (a.action <> 'READ' or a.actorId is null or not exists (
                select older.id from DocumentActivity older
                where older.kind = a.kind and older.documentId = a.documentId
                  and older.action = 'READ' and older.actorId = a.actorId
                  and (older.occurredAt < a.occurredAt or (older.occurredAt = a.occurredAt and older.id < a.id))
              ))
            order by a.id desc
            """)
    List<DocumentActivity> history(@Param("kind") String kind, @Param("id") Long id);
}
