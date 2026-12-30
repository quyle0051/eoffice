package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.*;
import com.example.eoffice.entity.*;
import com.example.eoffice.repository.*;
import com.example.eoffice.service.IncomingDocumentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IncomingWorkflowActionsServiceImplTest {
    @Mock IncomingDocumentRepository docRepository;
    @Mock TaskRepository taskRepository;
    @Mock UserRepository userRepository;
    @Mock DepartmentRepository departmentRepository;
    @Mock TaskGroupRepository taskGroupRepository;
    @Mock IncomingDocumentService incomingDocumentService;
    @Spy ObjectMapper objectMapper = new ObjectMapper();
    @Mock ApplicationEventPublisher publisher;
    @InjectMocks IncomingWorkflowService service;

    private final User clerk = user(1L, "vt@x.test", "Văn thư");
    private final User chief = user(2L, "cvp@x.test", "Chánh VP");
    private final User director = user(3L, "gd@x.test", "Giám đốc");
    private IncomingDocument doc;

    private static User user(Long id, String email, String name) {
        User u = new User();
        u.setId(id);
        u.setEmail(email);
        u.setFullName(name);
        u.setStatus(UserStatus.ACTIVE);
        return u;
    }

    @BeforeEach void setUp() {
        doc = new IncomingDocument();
        doc.setId(5L);
        doc.setArrivalNumber(12L);
        doc.setSubject("Hồ sơ A");
    }

    private void found(User actor) {
        when(docRepository.findByIdAndDeletedFalse(5L)).thenReturn(Optional.of(doc));
        when(userRepository.findByEmail(actor.getEmail())).thenReturn(Optional.of(actor));
    }

    private IncomingWorkflowRequest request(Long receiver, String note) {
        IncomingWorkflowRequest req = new IncomingWorkflowRequest();
        req.setReceiverId(receiver);
        req.setDirectiveNote(note);
        return req;
    }

    private static void expect(int status, Runnable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(status, ex.getStatusCode().value());
    }

    @Test void clerkSubmitsToChosenChief() {
        found(clerk);
        when(userRepository.findById(2L)).thenReturn(Optional.of(chief));
        service.submitToOfficeChief(5L, clerk.getEmail(), request(2L, null));
        assertEquals(IncomingDocumentStatus.WAITING_OFFICE_CHIEF, doc.getStatus());
        assertSame(chief, doc.getCurrentHandler());
        assertTrue(doc.getParticipants().containsAll(List.of(clerk, chief)));
        assertTrue(doc.getTraceHeaderList().contains("Kính trình Chánh văn phòng"));
    }

    @Test void submitNeedsReceiver() {
        found(clerk);
        expect(400, () -> service.submitToOfficeChief(5L, clerk.getEmail(), request(null, "x")));
        verify(docRepository, never()).save(any());
    }

    @Test void chiefForwardsToDirector() {
        doc.setCurrentHandler(chief);
        found(chief);
        when(userRepository.findById(3L)).thenReturn(Optional.of(director));
        service.forwardToDirector(5L, chief.getEmail(), request(3L, "Đề xuất giao phòng"));
        assertEquals(IncomingDocumentStatus.WAITING_DIRECTOR, doc.getStatus());
        assertSame(director, doc.getCurrentHandler());
    }

    @Test void onlyCurrentHandlerMayForward() {
        doc.setCurrentHandler(chief);
        found(clerk);
        expect(403, () -> service.forwardToDirector(5L, clerk.getEmail(), request(3L, "x")));
        verify(docRepository, never()).save(any());
    }

    @Test void forwardNeedsOpinion() {
        doc.setCurrentHandler(chief);
        found(chief);
        expect(400, () -> service.forwardToDirector(5L, chief.getEmail(), request(3L, " ")));
    }

    @Test void directorApprovesAndReturnsToClerk() {
        doc.setCurrentHandler(director);
        found(director);
        service.approveByDirector(5L, director.getEmail(), request(null, "Đồng ý"));
        assertEquals(IncomingDocumentStatus.APPROVED_WAITING_DISPATCH, doc.getStatus());
        assertNull(doc.getCurrentHandler());
    }

    @Test void approvalNeedsDirectorNote() {
        doc.setCurrentHandler(director);
        found(director);
        expect(400, () -> service.approveByDirector(5L, director.getEmail(), request(null, null)));
    }

    @Test void dispatchCreatesOneTaskForDepartmentHead() {
        found(clerk);
        Department dept = new Department();
        dept.setId(4L);
        dept.setName("Phòng Kế toán");
        dept.setHead(chief);
        when(departmentRepository.findAllById(List.of(4L))).thenReturn(List.of(dept));
        IncomingWorkflowRequest req = request(null, "Xử lý gấp");
        req.setDepartmentIds(List.of(4L));

        service.dispatchToHandlers(5L, clerk.getEmail(), req);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Task>> saved = ArgumentCaptor.forClass(List.class);
        verify(taskRepository).saveAll(saved.capture());
        assertEquals(1, saved.getValue().size());
        assertSame(chief, saved.getValue().get(0).getAssignee());
        assertEquals(IncomingDocumentStatus.DISPATCHED, doc.getStatus());
        assertEquals("Phòng Kế toán", doc.getToPlaces());
    }

    @Test void dispatchNeedsARecipient() {
        found(clerk);
        expect(400, () -> service.dispatchToHandlers(5L, clerk.getEmail(), request(null, null)));
        verifyNoInteractions(taskRepository);
    }

    @Test void dispatchDocumentNeedsLead() {
        found(clerk);
        expect(400, () -> service.dispatchDocument(5L, clerk.getEmail(), new IncomingDispatchRequest()));
    }

    @Test void dispatchDocumentAssignsLeadAndGrantsAccess() {
        found(clerk);
        when(userRepository.findById(2L)).thenReturn(Optional.of(chief));
        when(taskRepository.findFirstByIncomingDocumentIdAndParentTaskIsNullOrderByIdDesc(5L))
                .thenReturn(Optional.empty());
        IncomingDispatchRequest req = new IncomingDispatchRequest();
        req.setMainAssigneeId(2L);

        service.dispatchDocument(5L, clerk.getEmail(), req);

        ArgumentCaptor<Task> saved = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(saved.capture());
        assertEquals("Xử lý VB đến số 12: Hồ sơ A", saved.getValue().getTitle());
        assertEquals(TaskStatus.NEW, saved.getValue().getStatus());
        assertTrue(doc.getParticipants().contains(chief));
        assertEquals("Chánh VP", doc.getToPlaces());
    }

    @Test void dispatchStateIsEmptyBeforeDispatch() {
        when(taskRepository.findFirstByIncomingDocumentIdAndParentTaskIsNullOrderByIdDesc(5L))
                .thenReturn(Optional.empty());
        assertNull(service.getDispatchState(5L));
    }

    @Test void dispatchStateRebuiltForOldTask() {
        Task task = new Task();
        task.setAssignee(chief);
        when(taskRepository.findFirstByIncomingDocumentIdAndParentTaskIsNullOrderByIdDesc(5L))
                .thenReturn(Optional.of(task));
        assertEquals(2L, service.getDispatchState(5L).getMainAssigneeId());
    }

    @Test void dispatchOptionsListActiveChiefsAndDepartments() {
        when(userRepository.findByRoleNameAndStatus("OFFICE_CHIEF", UserStatus.ACTIVE)).thenReturn(List.of(chief));
        when(userRepository.findByRoleNameAndStatus("DIRECTOR", UserStatus.ACTIVE)).thenReturn(List.of(director));
        when(userRepository.findAllByStatusOrderByFullNameAsc(UserStatus.ACTIVE)).thenReturn(List.of(chief, director));
        Department dept = new Department();
        dept.setId(4L);
        dept.setName("Phòng Kế toán");
        dept.setHead(chief);
        when(departmentRepository.findAllByOrderByIdAsc()).thenReturn(List.of(dept));
        TaskGroup group = new TaskGroup();
        group.setId(8L);
        group.setName("Nhóm A");
        when(taskGroupRepository.findAllByOrderByIdAsc()).thenReturn(List.of(group));

        DispatchOptionsResponse result = service.getDispatchOptions();

        assertEquals(1, result.getOfficeChiefs().size());
        assertEquals(1, result.getDirectors().size());
        assertEquals(1, result.getDepartments().size());
        assertEquals(1, result.getTaskGroups().size());
    }
}
