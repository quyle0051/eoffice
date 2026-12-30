package com.example.eoffice.serviceImpl;

import com.example.eoffice.entity.DocumentActivity;
import com.example.eoffice.entity.IncomingDocument;
import com.example.eoffice.entity.TaskStatus;
import com.example.eoffice.entity.User;
import com.example.eoffice.repository.DocumentActivityRepository;
import com.example.eoffice.repository.IncomingDocumentRepository;
import com.example.eoffice.repository.TaskRepository;
import com.example.eoffice.service.IncomingDocumentService;
import com.example.eoffice.service.InternalDocumentService;
import com.example.eoffice.service.OutgoingDocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DocumentDetailService {
    private final IncomingDocumentService incoming;
    private final InternalDocumentService internal;
    private final OutgoingDocumentService outgoing;
    private final IncomingDocumentRepository incomingRecords;
    private final TaskRepository tasks;
    private final DocumentJournal journal;
    private final DocumentActivityRepository activities;

    public record Work(Long id, String title, String assignee, String groupName, TaskStatus status,
                       LocalDateTime start, LocalDateTime end) { }
    public record Detail(Object document, List<DocumentJournal.Member> participants,
                         List<Work> tasks, List<DocumentActivity> history) { }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Detail load(String kind, Long id, boolean recordRead) {
        Object document = switch (kind) {
            case "incoming" -> incoming.findById(id);
            case "internal" -> internal.findById(id);
            case "outgoing" -> outgoing.findById(id);
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        };
        List<DocumentJournal.Member> participants = List.of();
        List<Work> work = List.of();
        if (kind.equals("incoming")) {
            IncomingDocument doc = incomingRecords.findByIdAndDeletedFalse(id).orElseThrow();
            Set<User> readers = new LinkedHashSet<>(doc.getParticipants());
            if (doc.getCurrentHandler() != null) {
                readers.add(doc.getCurrentHandler());
            }
            participants = readers.stream().map(DocumentJournal::member)
                    .sorted(Comparator.comparing(DocumentJournal.Member::name)).toList();
            work = tasks.findByIncomingDocumentIdOrderByIdDesc(id).stream().map(t -> new Work(
                    t.getId(), t.getTitle(), t.getAssignee().getFullName(),
                    t.getTaskGroup() == null ? null : t.getTaskGroup().getName(),
                    t.getStatus(), t.getStartTime(), t.getEndTime())).toList();
        }
        if (recordRead) {
            journal.record(new DocumentJournal.Entry(kind, id, "READ", null, null, null));
        }
        return new Detail(document, participants, work, activities.history(kind, id));
    }
}
