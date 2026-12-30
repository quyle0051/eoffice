package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.*;
import com.example.eoffice.entity.*;
import com.example.eoffice.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceImplTest {
    @Mock TaskRepository taskRepository;
    @Mock TaskPostRepository taskPostRepository;
    @Mock TaskPostAttachmentRepository attachmentRepository;
    @Mock TaskPostCommentRepository commentRepository;
    @Mock UserRepository userRepository;
    @Mock TaskGroupRepository taskGroupRepository;
    @Mock IncomingDocumentRepository incomingDocumentRepository;
    @Mock DepartmentRepository departmentRepository;
    @Mock IncomingWorkflowService incomingWorkflowService;
    @Mock ApplicationEventPublisher publisher;
    @InjectMocks TaskServiceImpl service;

    private final User lead = user(1L, "lead@x.test", "Chủ trì A");
    private final User member = user(2L, "member@x.test", "Thành viên M");
    private final User outsider = user(3L, "out@x.test", "Người ngoài");
    private Task task;

    private static User user(Long id, String email, String name) {
        User u = new User();
        u.setId(id);
        u.setEmail(email);
        u.setFullName(name);
        u.setStatus(UserStatus.ACTIVE);
        return u;
    }

    @BeforeEach void setUp() {
        SecurityContextHolder.clearContext();
        task = new Task();
        task.setId(10L);
        task.setTitle("Việc cha");
        task.setAssignee(lead);
        task.setCreator(lead);
        task.setStatus(TaskStatus.NEW);
    }

    @AfterEach void tearDown() { SecurityContextHolder.clearContext(); }

    private void found() { when(taskRepository.findWithDetailsById(10L)).thenReturn(Optional.of(task)); }

    private void loginAs(String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "x", "n/a", List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private static void expect(int status, Runnable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(status, ex.getStatusCode().value());
    }

    @Test void outsiderCannotViewTask() {
        found();
        expect(403, () -> service.getDetail(10L, outsider.getEmail()));
    }

    @Test void assigneeSeesDetail() {
        found();
        TaskDetailResponse result = service.getDetail(10L, lead.getEmail());
        assertEquals("Việc cha", result.getTitle());
        assertEquals(0, result.getProgressPercent());
    }

    @Test void missingTaskIsNotFound() {
        when(taskRepository.findWithDetailsById(10L)).thenReturn(Optional.empty());
        expect(404, () -> service.getDetail(10L, lead.getEmail()));
    }

    @Test void statusChangeIsSaved() {
        found();
        service.updateStatus(10L, "in_progress", lead.getEmail());
        assertEquals(TaskStatus.IN_PROGRESS, task.getStatus());
        verify(taskRepository).save(task);
    }

    @Test void statusChangeRejectsOutsider() {
        found();
        expect(403, () -> service.updateStatus(10L, "IN_PROGRESS", outsider.getEmail()));
        verify(taskRepository, never()).save(any());
    }

    @Test void statusChangeCannotCompleteTask() {
        found();
        expect(400, () -> service.updateStatus(10L, "COMPLETED", lead.getEmail()));
        assertEquals(TaskStatus.NEW, task.getStatus());
    }

    @Test void statusChangeRejectsUnknownValue() {
        found();
        expect(400, () -> service.updateStatus(10L, "ABC", lead.getEmail()));
    }

    @Test void completedTaskKeepsStatus() {
        task.setStatus(TaskStatus.COMPLETED);
        found();
        expect(409, () -> service.updateStatus(10L, "IN_PROGRESS", lead.getEmail()));
    }

    private SubTaskCreateRequest subTask() {
        SubTaskCreateRequest req = new SubTaskCreateRequest();
        req.setTitle(" Việc con ");
        req.setMainAssigneeId(2L);
        return req;
    }

    @Test void onlyLeadMaySplitTask() {
        found();
        when(userRepository.findByEmail(member.getEmail())).thenReturn(Optional.of(member));
        expect(403, () -> service.createSubTask(10L, subTask(), member.getEmail()));
    }

    @Test void subTaskRejectsLockedAssignee() {
        found();
        member.setStatus(UserStatus.LOCKED);
        when(userRepository.findByEmail(lead.getEmail())).thenReturn(Optional.of(lead));
        when(userRepository.findById(2L)).thenReturn(Optional.of(member));
        expect(400, () -> service.createSubTask(10L, subTask(), lead.getEmail()));
    }

    @Test void leadCannotAssignOutsideScope() {
        found();
        when(userRepository.findByEmail(lead.getEmail())).thenReturn(Optional.of(lead));
        when(userRepository.findById(2L)).thenReturn(Optional.of(member));
        expect(403, () -> service.createSubTask(10L, subTask(), lead.getEmail()));
        verify(taskRepository, never()).save(any());
    }

    @Test void adminSplitsTaskAndGrantsDocumentAccess() {
        loginAs("ADMIN");
        IncomingDocument doc = new IncomingDocument();
        doc.setId(5L);
        task.setIncomingDocument(doc);
        found();
        when(userRepository.findByEmail(lead.getEmail())).thenReturn(Optional.of(lead));
        when(userRepository.findById(2L)).thenReturn(Optional.of(member));
        when(taskRepository.save(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        when(incomingDocumentRepository.findByIdAndDeletedFalse(5L)).thenReturn(Optional.of(doc));

        TaskResponse result = service.createSubTask(10L, subTask(), lead.getEmail());

        assertEquals("Việc con", result.getTitle());
        assertEquals(10L, result.getParentTaskId());
        assertTrue(doc.getParticipants().contains(member));
        assertEquals(TaskStatus.IN_PROGRESS, task.getStatus());
    }

    @Test void emptyReportIsRejected() {
        expect(400, () -> service.createPost(10L, null, null, 10, "  ", null, lead.getEmail()));
    }

    @Test void progressReportStartsTaskAndCapsPercent() {
        found();
        when(userRepository.findByEmail(lead.getEmail())).thenReturn(Optional.of(lead));
        when(taskPostRepository.save(any(TaskPost.class))).thenAnswer(i -> i.getArgument(0));

        TaskPostResponse result = service.createPost(10L, " Tuần 1 ", null, 140, " Đã kiểm kê ", null, lead.getEmail());

        assertEquals(100, result.getProgressPercent());
        assertEquals("Chủ trì", result.getAuthorRoleLabel());
        assertEquals("Tuần 1", result.getWeekLabel());
        assertEquals("PROGRESS_REPORT", result.getPostType());
        assertEquals(TaskStatus.IN_PROGRESS, task.getStatus());
    }

    @Test void outsiderCannotReport() {
        found();
        expect(403, () -> service.createPost(10L, null, null, 10, "x", null, outsider.getEmail()));
        verify(taskPostRepository, never()).save(any());
    }

    private TaskPost post(Task owner) {
        TaskPost post = new TaskPost();
        post.setId(7L);
        post.setTask(owner);
        post.setAuthor(lead);
        return post;
    }

    @Test void commentIsSaved() {
        found();
        when(taskPostRepository.findById(7L)).thenReturn(Optional.of(post(task)));
        when(userRepository.findByEmail(lead.getEmail())).thenReturn(Optional.of(lead));
        when(commentRepository.save(any(TaskPostComment.class))).thenAnswer(i -> i.getArgument(0));
        assertEquals("Đồng ý", service.addComment(10L, 7L, " Đồng ý ", lead.getEmail()).getContent());
    }

    @Test void commentOnPostOfOtherTaskIsRejected() {
        found();
        Task other = new Task();
        other.setId(99L);
        when(taskPostRepository.findById(7L)).thenReturn(Optional.of(post(other)));
        expect(400, () -> service.addComment(10L, 7L, "x", lead.getEmail()));
        verifyNoInteractions(commentRepository);
    }

    @Test void attachmentDownloadChecksTaskAccess() {
        TaskPostAttachment attachment = new TaskPostAttachment();
        attachment.setPost(post(task));
        when(attachmentRepository.findById(3L)).thenReturn(Optional.of(attachment));
        found();
        assertSame(attachment, service.getAttachmentForDownload(3L, lead.getEmail()));
        expect(403, () -> service.getAttachmentForDownload(3L, outsider.getEmail()));
    }

    @Test void nonLeadGetsNoAssignmentOptions() {
        task.setSupporters(new LinkedHashSet<>(List.of(member)));
        found();
        DispatchOptionsResponse result = service.getAssignableOptions(10L, member.getEmail());
        assertTrue(result.getAllUsers().isEmpty());
        verifyNoInteractions(incomingWorkflowService);
    }

    @Test void onlyLeadMayFinish() {
        found();
        expect(403, () -> service.finishTask(10L, member.getEmail()));
    }

    @Test void finishingLastRootTaskCompletesDocument() {
        IncomingDocument doc = new IncomingDocument();
        doc.setId(5L);
        doc.setStatus(IncomingDocumentStatus.DISPATCHED);
        task.setIncomingDocument(doc);
        found();
        when(taskRepository.findByIncomingDocumentIdOrderByIdDesc(5L)).thenReturn(List.of(task));
        when(userRepository.findByEmail(lead.getEmail())).thenReturn(Optional.of(lead));

        service.finishTask(10L, lead.getEmail());

        assertEquals(TaskStatus.COMPLETED, task.getStatus());
        assertEquals(IncomingDocumentStatus.COMPLETED, doc.getStatus());
        assertTrue(doc.getTraceHeaderList().contains("Hoàn thành xử lý văn bản"));
        verify(incomingDocumentRepository).save(doc);
    }

    @Test void documentStaysOpenWhileAnotherRootTaskRuns() {
        IncomingDocument doc = new IncomingDocument();
        doc.setId(5L);
        doc.setStatus(IncomingDocumentStatus.DISPATCHED);
        task.setIncomingDocument(doc);
        Task other = new Task();
        other.setStatus(TaskStatus.IN_PROGRESS);
        found();
        when(taskRepository.findByIncomingDocumentIdOrderByIdDesc(5L)).thenReturn(List.of(task, other));

        service.finishTask(10L, lead.getEmail());

        assertEquals(IncomingDocumentStatus.DISPATCHED, doc.getStatus());
        verify(incomingDocumentRepository, never()).save(any());
    }

    @Test void finishedTaskCannotFinishAgain() {
        task.setStatus(TaskStatus.COMPLETED);
        found();
        expect(409, () -> service.finishTask(10L, lead.getEmail()));
    }
}
