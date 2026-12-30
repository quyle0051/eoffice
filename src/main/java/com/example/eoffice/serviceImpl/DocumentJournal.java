package com.example.eoffice.serviceImpl;

import com.example.eoffice.entity.Department;
import com.example.eoffice.entity.DocumentActivity;
import com.example.eoffice.entity.User;
import com.example.eoffice.repository.DocumentActivityRepository;
import com.example.eoffice.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.context.event.EventListener;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DocumentJournal {
    private final DocumentActivityRepository activities;
    private final UserRepository users;
    private final EntityManager entityManager;

    public record Entry(String kind, Long documentId, String action, User recipient, String destination,
            String note) { }
    public record Member(Long id, String name, String department, String position) { }

    static Member member(User user) {
        Department dept = user.getDepartment();
        List<String> roles = new ArrayList<>();
        if (dept != null) {
            if (dept.getHead() != null && dept.getHead().getId().equals(user.getId())) {
                roles.add("Trưởng phòng");
            }
            if (dept.getDeputies().stream().anyMatch(u -> u.getId().equals(user.getId()))) {
                roles.add("Phó phòng");
            }
            if (dept.getClerks().stream().anyMatch(u -> u.getId().equals(user.getId()))) {
                roles.add("Văn thư đơn vị");
            }
        }
        return new Member(user.getId(), user.getFullName(), dept == null ? null : dept.getName(),
                String.join(", ", roles));
    }

    @EventListener
    public void record(Entry entry) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        User actor = auth == null ? null : users.findByEmail(auth.getName()).orElse(null);
        if ("READ".equals(entry.action())) {
            if (actor == null) {
                return;
            }
            // Serialize simultaneous opens by the same account, including across server instances.
            entityManager.lock(actor, LockModeType.PESSIMISTIC_WRITE);
            if (activities.existsByKindAndDocumentIdAndActorIdAndAction(
                    entry.kind(), entry.documentId(), actor.getId(), "READ")) {
                return;
            }
        }
        DocumentActivity event = new DocumentActivity();
        event.setKind(entry.kind());
        event.setDocumentId(entry.documentId());
        event.setAction(entry.action());
        event.setActorId(actor == null ? null : actor.getId());
        event.setActor(actor == null ? null : actor.getFullName());
        event.setRecipient(entry.destination());
        User subject = entry.recipient() != null ? entry.recipient() : actor;
        if (subject != null) {
            Member person = member(subject);
            event.setDepartment(person.department());
            event.setPosition(person.position());
            if (entry.recipient() != null) {
                event.setRecipientId(person.id());
                event.setRecipient(person.name());
            }
        }
        event.setNote(entry.note());
        event.setOccurredAt(LocalDateTime.now());
        activities.save(event);
    }
}
