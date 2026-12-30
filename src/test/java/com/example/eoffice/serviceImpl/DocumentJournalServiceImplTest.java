package com.example.eoffice.serviceImpl;

import com.example.eoffice.entity.DocumentActivity;
import com.example.eoffice.entity.User;
import com.example.eoffice.repository.DocumentActivityRepository;
import com.example.eoffice.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentJournalServiceImplTest {
    @Mock DocumentActivityRepository activities;
    @Mock UserRepository users;
    @Mock EntityManager entityManager;
    @InjectMocks DocumentJournal journal;

    private final User actor = new User();

    @BeforeEach void setUp() {
        actor.setId(1L);
        actor.setFullName("Người A");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("a@x.test", "n/a", List.of()));
        when(users.findByEmail("a@x.test")).thenReturn(Optional.of(actor));
    }

    @AfterEach void tearDown() { SecurityContextHolder.clearContext(); }

    private DocumentJournal.Entry read() {
        return new DocumentJournal.Entry("incoming", 5L, "READ", null, null, null);
    }

    @Test void firstReadIsRecordedOnce() {
        journal.record(read());
        ArgumentCaptor<DocumentActivity> saved = ArgumentCaptor.forClass(DocumentActivity.class);
        verify(activities).save(saved.capture());
        assertEquals("Người A", saved.getValue().getActor());
        verify(entityManager).lock(actor, LockModeType.PESSIMISTIC_WRITE);
    }

    @Test void repeatedReadIsIgnored() {
        when(activities.existsByKindAndDocumentIdAndActorIdAndAction("incoming", 5L, 1L, "READ")).thenReturn(true);
        journal.record(read());
        verify(activities, never()).save(any());
    }

    @Test void deliveryStoresRecipient() {
        User receiver = new User();
        receiver.setId(2L);
        receiver.setFullName("Người B");
        journal.record(new DocumentJournal.Entry("incoming", 5L, "DELIVERED", receiver, null, "Trình"));
        ArgumentCaptor<DocumentActivity> saved = ArgumentCaptor.forClass(DocumentActivity.class);
        verify(activities).save(saved.capture());
        assertEquals("Người B", saved.getValue().getRecipient());
        assertEquals("Trình", saved.getValue().getNote());
    }
}
