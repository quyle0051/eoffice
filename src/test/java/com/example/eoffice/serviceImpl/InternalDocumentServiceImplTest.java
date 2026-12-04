
package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.InternalDocumentRequest;
import com.example.eoffice.dto.InternalDocumentResponse;
import com.example.eoffice.entity.*;
import com.example.eoffice.repository.*;
import com.example.eoffice.search.InternalSearchService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InternalDocumentServiceImplTest {

    @Mock
    private InternalDocumentRepository repository;

    @Mock
    private DocumentBookRepository bookRepository;

    @Mock
    private DocumentTypeRepository typeRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationEventPublisher publisher;

    @Mock
    private InternalSearchService searchService;

    @InjectMocks
    private InternalDocumentServiceImpl service;

    private InternalDocument doc;
    private InternalDocumentRequest req;

    @BeforeEach
    void setUp() {
        DocumentBook book = new DocumentBook();
        book.setId(1L);

        doc = new InternalDocument();
        doc.setId(10L);
        doc.setDocumentBook(book);
        doc.setStatus(InternalDocumentStatus.REGISTERED);
        doc.setIssuedDate(LocalDate.of(2026, 12, 1));

        req = new InternalDocumentRequest();
        req.setDocumentBookId(1L);
        req.setDocumentTypeId(1L);
        req.setCodeNotation("N3-TEST");
        req.setSubject("Van ban kiem thu");
        req.setIssuedDate(LocalDate.of(2026, 12, 2));
        req.setIssueImmediately(false);
    }

    private void mockValidUpdate() {
        DocumentType type = new DocumentType();
        type.setId(1L);

        when(repository.findByIdAndDeletedFalse(10L))
                .thenReturn(Optional.of(doc));

        when(typeRepository.findById(1L))
                .thenReturn(Optional.of(type));

        when(repository.save(doc)).thenReturn(doc);
    }

    // UT-F1-01: Cap nhat hop le
    @Test
    void updateValidDocument() {
        mockValidUpdate();

        InternalDocumentResponse result =
                service.update(10L, req);

        assertEquals("REGISTERED", result.getStatus());
        assertEquals("Van ban kiem thu", result.getSubject());

        verify(repository).save(doc);
        verify(publisher).publishEvent(any(Object.class));
    }

    // UT-F1-02: Van ban da ban hanh
    @Test
    void updateIssuedDocument() {
        doc.setStatus(InternalDocumentStatus.ISSUED);

        when(repository.findByIdAndDeletedFalse(10L))
                .thenReturn(Optional.of(doc));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.update(10L, req)
        );

        assertEquals(409, ex.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    // UT-F1-03: Thay doi so van ban
    @Test
    void updateDifferentBook() {
        req.setDocumentBookId(2L);

        when(repository.findByIdAndDeletedFalse(10L))
                .thenReturn(Optional.of(doc));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.update(10L, req)
        );

        assertEquals(400, ex.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    // UT-F1-04: Thay doi nam ban hanh
    @Test
    void updateDifferentYear() {
        req.setIssuedDate(LocalDate.of(2027, 1, 1));

        when(repository.findByIdAndDeletedFalse(10L))
                .thenReturn(Optional.of(doc));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.update(10L, req)
        );

        assertEquals(400, ex.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    // UT-F1-05: Ban hanh ngay sau khi cap nhat
    @Test
    void updateAndIssueImmediately() {
        req.setIssueImmediately(true);
        mockValidUpdate();

        InternalDocumentResponse result =
                service.update(10L, req);

        assertEquals("ISSUED", result.getStatus());
        assertNotNull(doc.getIssuedTime());
        verify(repository).save(doc);
    }

    // UT-F1-06: Van ban khong ton tai
    @Test
    void updateNonExistingDocument() {
        when(repository.findByIdAndDeletedFalse(10L))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.update(10L, req)
        );

        assertEquals(404, ex.getStatusCode().value());
    }
}
