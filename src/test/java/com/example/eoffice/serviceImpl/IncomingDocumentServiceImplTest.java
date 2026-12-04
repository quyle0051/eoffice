package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.*;
import com.example.eoffice.entity.*;
import com.example.eoffice.repository.*;
import com.example.eoffice.search.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IncomingDocumentServiceImplTest {
    @Mock IncomingDocumentRepository repository;
    @Mock DocumentBookRepository bookRepository;
    @Mock DocumentTypeRepository typeRepository;
    @Mock TaskRepository taskRepository;
    @Mock ApplicationEventPublisher publisher;
    @Mock IncomingSearchService searchService;
    @InjectMocks IncomingDocumentServiceImpl service;

    private IncomingDocument doc;
    private IncomingDocumentRequest req;
    private static final LocalDate OLD_DATE = LocalDate.of(2026, 12, 1);
    private static final LocalDate NEW_DATE = LocalDate.of(2026, 12, 2);
    private static final String VIEWER = "viewer@example.test";

    @BeforeEach void setUp() {
        SecurityContextHolder.clearContext();
        DocumentBook book = new DocumentBook(); book.setId(1L);
        doc = new IncomingDocument(); doc.setId(10L);
        doc.setDocumentBook(book); doc.setArrivalDate(OLD_DATE);
        req = new IncomingDocumentRequest();
        req.setDocumentBookId(1L); req.setDocumentTypeId(2L);
        req.setSubject("Updated document"); req.setArrivalDate(NEW_DATE);
    }

    @AfterEach void clearSecurityContext() { SecurityContextHolder.clearContext(); }

    private void mockDocument() {
        when(repository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.of(doc));
    }

    private void mockType() {
        DocumentType type = new DocumentType(); type.setId(2L);
        when(typeRepository.findById(2L)).thenReturn(Optional.of(type));
    }

    private void mockSave() {
        mockType(); when(repository.save(doc)).thenReturn(doc);
    }

    private void updated(LocalDate expectedDate) {
        IncomingDocumentResponse result = service.update(10L, req);
        assertEquals("Updated document", result.getSubject());
        assertEquals(expectedDate, result.getArrivalDate());
        assertEquals(2L, result.getDocumentTypeId());
        verify(repository).save(doc);
        verify(publisher).publishEvent(any(IncomingDocumentChangedEvent.class));
    }

    private void rejectUpdate(int status) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.update(10L, req));
        assertEquals(status, ex.getStatusCode().value());
        verify(repository, never()).save(any());
        verifyNoInteractions(publisher);
    }

    // F4 - update
    @Test void f4_01_validUpdate() {
        mockDocument(); mockSave(); updated(NEW_DATE);
    }

    @Test void f4_02_changeBookRejected() {
        mockDocument(); req.setDocumentBookId(99L); rejectUpdate(400);
    }

    @Test void f4_03_noOldBook() {
        mockDocument(); mockSave(); doc.setDocumentBook(null); updated(NEW_DATE);
    }

    @Test void f4_04_changeYearRejected() {
        mockDocument(); req.setArrivalDate(LocalDate.of(2027, 1, 1)); rejectUpdate(400);
    }

    @Test void f4_05_nullNewArrivalDate() {
        mockDocument(); mockSave(); req.setArrivalDate(null); updated(OLD_DATE);
    }

    @Test void f4_06_nullOldArrivalDate() {
        mockDocument(); mockSave(); doc.setArrivalDate(null); updated(NEW_DATE);
    }

    @Test void f4_07_documentNotFound() {
        when(repository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.empty()); rejectUpdate(404);
    }

    @Test void f4_08_issuedDateAfterArrival() {
        mockDocument(); mockType(); req.setIssuedDate(NEW_DATE.plusDays(1)); rejectUpdate(400);
    }

    @Test void f4_09_dueDateBeforeArrival() {
        mockDocument(); mockType(); req.setDueDate(NEW_DATE.minusDays(1)); rejectUpdate(400);
    }

    // F6 - canUserViewDocument, through findById
    private void loginAs(String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(VIEWER, null,
                        List.of(new SimpleGrantedAuthority(role))));
    }

    private User user(String email) {
        User u = new User(); u.setEmail(email); return u;
    }

    private void allowed() { assertEquals(10L, service.findById(10L).getId()); }

    private void forbidden() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.findById(10L));
        assertEquals(403, ex.getStatusCode().value());
    }

    @Test void f6_01_currentHandlerMatches() {
        mockDocument(); loginAs("ROLE_HEAD");
        doc.setCurrentHandler(user("VIEWER@example.test")); allowed();
    }

    @Test void f6_02_participantMatches() {
        mockDocument(); loginAs("ROLE_HEAD");
        doc.setCurrentHandler(user("other@example.test"));
        doc.getParticipants().add(user(VIEWER)); allowed();
    }

    @Test void f6_03_participantDoesNotMatch() {
        mockDocument(); loginAs("ROLE_HEAD");
        doc.getParticipants().add(user("other@example.test")); forbidden();
    }

    @Test void f6_04_nullParticipants() {
        mockDocument(); loginAs("ROLE_HEAD"); doc.setParticipants(null); forbidden();
    }

    @Test void f6_05_emptyParticipants() {
        mockDocument(); loginAs("ROLE_HEAD"); forbidden();
    }

    @Test void f6_06_adminBypassesRestriction() {
        mockDocument(); loginAs("ROLE_ADMIN"); allowed();
    }

    @Test void f6_07_clerkBypassesRestriction() {
        mockDocument(); loginAs("ROLE_CLERK"); allowed();
    }
}
