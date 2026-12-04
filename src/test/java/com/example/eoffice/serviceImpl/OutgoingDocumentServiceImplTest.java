package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.OutgoingDocumentResponse;
import com.example.eoffice.entity.*;
import com.example.eoffice.repository.*;
import com.example.eoffice.search.OutgoingSearchService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutgoingDocumentServiceImplTest {
    @Mock OutgoingDocumentRepository outgoingRepository;
    @Mock DocumentBookRepository bookRepository;
    @Mock DocumentTypeRepository typeRepository;
    @Mock OrganRepository organRepository;
    @Mock UserRepository userRepository;
    @Mock ApplicationEventPublisher publisher;
    @Mock OutgoingSearchService searchService;
    @InjectMocks OutgoingDocumentServiceImpl service;

    private OutgoingDocument doc;

    @BeforeEach void setUp() {
        doc = new OutgoingDocument(); doc.setId(10L);
        doc.setStatus(OutgoingDocumentStatus.REGISTERED);
    }

    private void mockDocumentAndSave() {
        when(outgoingRepository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.of(doc));
        when(outgoingRepository.save(doc)).thenReturn(doc);
    }

    private OutgoingDocumentRecipient recipient(String status) {
        OutgoingDocumentRecipient r = new OutgoingDocumentRecipient();
        r.setDeliveryStatus(status); return r;
    }

    private void issue() {
        OutgoingDocumentResponse result = service.issueDocument(10L);
        assertEquals("ISSUED", result.getStatus());
        assertEquals(OutgoingDocumentStatus.ISSUED, doc.getStatus());
        assertNotNull(doc.getIssuedTime());
        verify(outgoingRepository).save(doc);
    }

    @Test void f5_01_nullRecipients() {
        mockDocumentAndSave(); doc.setRecipients(null); issue();
    }

    @Test void f5_02_emptyRecipients() {
        mockDocumentAndSave(); issue();
    }

    @Test void f5_03_pendingRecipient() {
        mockDocumentAndSave();
        OutgoingDocumentRecipient r = recipient("PENDING"); doc.getRecipients().add(r);
        issue(); assertEquals("SENT", r.getDeliveryStatus()); assertNotNull(r.getSentAt());
    }

    @Test void f5_04_nonPendingRecipientUnchanged() {
        mockDocumentAndSave();
        OutgoingDocumentRecipient r = recipient("RECEIVED");
        LocalDateTime old = LocalDateTime.of(2026, 12, 1, 8, 0); r.setSentAt(old);
        doc.getRecipients().add(r);
        issue(); assertEquals("RECEIVED", r.getDeliveryStatus()); assertEquals(old, r.getSentAt());
    }

    @Test void f5_05_multipleRecipients() {
        mockDocumentAndSave();
        OutgoingDocumentRecipient first = recipient("PENDING");
        OutgoingDocumentRecipient second = recipient("pending");
        OutgoingDocumentRecipient third = recipient("FAILED");
        doc.getRecipients().addAll(List.of(first, second, third));
        issue();
        assertEquals("SENT", first.getDeliveryStatus()); assertNotNull(first.getSentAt());
        assertEquals("SENT", second.getDeliveryStatus()); assertNotNull(second.getSentAt());
        assertEquals("FAILED", third.getDeliveryStatus()); assertNull(third.getSentAt());
    }

    @Test void f5_06_documentNotFound() {
        when(outgoingRepository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.empty());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.issueDocument(10L));
        assertEquals(404, ex.getStatusCode().value()); verify(outgoingRepository, never()).save(any());
    }
}
