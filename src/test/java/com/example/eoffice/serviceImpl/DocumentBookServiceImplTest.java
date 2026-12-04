package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.*;
import com.example.eoffice.entity.*;
import com.example.eoffice.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentBookServiceImplTest {
    @Mock DocumentBookRepository documentBookRepository;
    @Mock DocumentBookTypeRepository bookTypeRepository;
    @Mock IncomingDocumentRepository incomingRepository;
    @Mock OutgoingDocumentRepository outgoingRepository;
    @Mock InternalDocumentRepository internalRepository;
    @InjectMocks DocumentBookServiceImpl service;

    private DocumentBookType type;
    private DocumentBook book;
    private DocumentBookRequest req;

    @BeforeEach
    void setUp() {
        type = new DocumentBookType();
        type.setId(1L);
        type.setCode("INCOMING");
        book = book(10L);
        req = new DocumentBookRequest();
        req.setName("Test book");
        req.setBookTypeId(1L);
        when(bookTypeRepository.findById(1L)).thenReturn(Optional.of(type));
    }

    private DocumentBook book(Long id) {
        DocumentBook b = new DocumentBook();
        b.setId(id);
        b.setName("Book " + id);
        b.setBookType(type);
        return b;
    }

    private void mockUpdate() {
        when(documentBookRepository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.of(book));
    }

    private void mockSave() {
        when(documentBookRepository.save(any(DocumentBook.class))).thenAnswer(i -> i.getArgument(0));
    }

    private void assertBadRequest() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.update(10L, req));
        assertEquals(400, ex.getStatusCode().value());
        verify(documentBookRepository, never()).save(any());
    }

    @Test void f2_01_noParent() {
        mockUpdate(); mockSave();
        assertNull(service.update(10L, req).getParentId());
        assertNull(book.getParent());
    }

    @Test void f2_02_parentNotFound() {
        mockUpdate(); req.setParentId(20L);
        when(documentBookRepository.findByIdAndDeletedFalse(20L)).thenReturn(Optional.empty());
        assertBadRequest();
    }

    @Test void f2_03_createWithParent() {
        req.setParentId(20L); mockSave();
        when(documentBookRepository.findByIdAndDeletedFalse(20L)).thenReturn(Optional.of(book(20L)));
        assertEquals(20L, service.create(req).getParentId());
    }

    @Test void f2_04_selfParent() {
        mockUpdate(); req.setParentId(10L);
        assertBadRequest();
    }

    @Test void f2_05_descendantParent() {
        mockUpdate(); req.setParentId(20L);
        DocumentBook child = book(20L);
        child.setParent(book);
        when(documentBookRepository.findByIdAndDeletedFalse(20L)).thenReturn(Optional.of(child));
        assertBadRequest();
    }

    @Test void f2_06_validRootParent() {
        mockUpdate(); mockSave(); req.setParentId(20L);
        DocumentBook parent = book(20L);
        when(documentBookRepository.findByIdAndDeletedFalse(20L)).thenReturn(Optional.of(parent));
        assertEquals(20L, service.update(10L, req).getParentId());
        assertSame(parent, book.getParent());
    }

    @Test void f2_07_validDeepParentChain() {
        mockUpdate(); mockSave(); req.setParentId(20L);
        DocumentBook parent = book(20L);
        DocumentBook ancestor = book(30L);
        ancestor.setParent(book(40L));
        parent.setParent(ancestor);
        when(documentBookRepository.findByIdAndDeletedFalse(20L)).thenReturn(Optional.of(parent));
        assertEquals(20L, service.update(10L, req).getParentId());
    }
}
