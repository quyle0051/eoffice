package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.*;
import com.example.eoffice.entity.*;
import com.example.eoffice.repository.*;
import com.example.eoffice.search.IncomingDocumentChangedEvent;
import com.example.eoffice.service.IncomingDocumentService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IncomingWorkflowServiceTest {
    @Mock IncomingDocumentRepository docRepository;
    @Mock TaskRepository taskRepository;
    @Mock UserRepository userRepository;
    @Mock DepartmentRepository departmentRepository;
    @Mock TaskGroupRepository taskGroupRepository;
    @Mock IncomingDocumentService incomingDocumentService;
    @Mock ObjectMapper objectMapper;
    @Mock ApplicationEventPublisher publisher;
    @InjectMocks IncomingWorkflowService service;

    private static final String EMAIL = "chief@example.test";
    private IncomingDocument doc;
    private IncomingWorkflowRequest req;
    private User chief;
    private User director;

    @BeforeEach void setUp() {
        chief = user(1L, EMAIL, "Chief");
        director = user(2L, "director@example.test", "Director");
        doc = new IncomingDocument();
        doc.setId(10L);
        doc.setStatus(IncomingDocumentStatus.WAITING_OFFICE_CHIEF);
        doc.setCurrentHandler(chief);
        req = new IncomingWorkflowRequest();
        req.setReceiverId(2L);
        req.setDirectiveNote("Please review");
    }

    private User user(Long id, String email, String name) {
        User u = new User(); u.setId(id); u.setEmail(email); u.setFullName(name); return u;
    }

    private void mockSender() {
        when(docRepository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.of(doc));
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(chief));
    }

    private void rejected(int status) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.forwardToDirector(10L, EMAIL, req));
        assertEquals(status, ex.getStatusCode().value());
        verify(docRepository, never()).save(any());
        verifyNoInteractions(publisher);
    }

    @Test void f3_01_noCurrentHandler() {
        mockSender(); doc.setCurrentHandler(null); rejected(403);
    }

    @Test void f3_02_wrongHandler() {
        mockSender(); doc.setCurrentHandler(director); rejected(403);
    }

    @Test void f3_03_missingReceiver() {
        mockSender(); req.setReceiverId(null); rejected(400);
    }

    @Test void f3_04_nullNote() {
        mockSender(); req.setDirectiveNote(null); rejected(400);
    }

    @Test void f3_05_blankNote() {
        mockSender(); req.setDirectiveNote("   "); rejected(400);
    }

    @Test void f3_06_validForward() {
        mockSender();
        when(userRepository.findById(2L)).thenReturn(Optional.of(director));
        IncomingDocumentResponse expected = IncomingDocumentResponse.builder()
                .id(10L).status("WAITING_DIRECTOR").build();
        when(incomingDocumentService.findById(10L)).thenReturn(expected);
        assertSame(expected, service.forwardToDirector(10L, EMAIL, req));
        assertEquals(IncomingDocumentStatus.WAITING_DIRECTOR, doc.getStatus());
        assertSame(director, doc.getCurrentHandler());
        assertTrue(doc.getParticipants().contains(director));
        assertTrue(doc.getTraceHeaderList().contains("Please review"));
        verify(docRepository).save(doc);
        verify(publisher).publishEvent(any(IncomingDocumentChangedEvent.class));
    }

    @Test void f3_07_receiverNotFound() {
        mockSender(); when(userRepository.findById(2L)).thenReturn(Optional.empty()); rejected(400);
    }

    @Test void f3_08_documentNotFound() {
        when(docRepository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.empty()); rejected(404);
    }

    @Test void f3_09_senderNotFound() {
        when(docRepository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.of(doc));
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty()); rejected(401);
    }
}
