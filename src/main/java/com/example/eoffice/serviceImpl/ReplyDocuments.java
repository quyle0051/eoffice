package com.example.eoffice.serviceImpl;

import com.example.eoffice.entity.ReplyReference;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReplyDocuments {
    private final EntityManager entityManager;

    public record Option(Long id, String codeNumber, String codeNotation, String subject,
                         LocalDate issuedDate, String organName) { }

    static String resolveRestrictedViewerEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        boolean isAdminOrClerk = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_CLERK"));
        return isAdminOrClerk ? null : auth.getName();
    }

    public void validate(ReplyReference target, String sourceKind, Long sourceId) {
        if (target.id() == null || target.id() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mã văn bản gốc không hợp lệ");
        }
        if (sourceKind.equals(target.kind()) && target.id().equals(sourceId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Văn bản không thể tự trả lời chính nó");
        }
        if (find(target.kind(), target.id(), null, "", "", 0).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Văn bản gốc không tồn tại hoặc bạn không có quyền xem");
        }
    }

    public List<Option> find(String kind, Long id, Long excludeId, String code, String subject, int page) {
        boolean incoming = "incoming".equals(kind);
        if ((!incoming && !"outgoing".equals(kind)) || page < 0 || page > Integer.MAX_VALUE / 10) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loại văn bản hoặc trang không hợp lệ");
        }
        String viewer = incoming ? resolveRestrictedViewerEmail() : null;
        String entity = incoming ? "IncomingDocument" : "OutgoingDocument";
        String hql = """
                select d.id, d.codeNumber, d.codeNotation, d.subject, d.issuedDate, d.organName
                from %s d %s
                where d.deleted = false
                """.formatted(entity, viewer == null ? "" : "left join d.currentHandler ch");
        if (viewer != null) {
            hql += """
                    and (ch.email = :viewer or exists (select 1 from d.participants p where p.email = :viewer))
                    """;
        }
        if (id != null) {
            hql += " and d.id = :id";
        }
        if (excludeId != null) {
            hql += " and d.id <> :excludeId";
        }
        if (!code.isBlank()) {
            hql += """
                     and locate(lower(:code), lower(replace(concat(coalesce(d.codeNumber, ''),
                         coalesce(d.codeNotation, '')), ' ', ''))) > 0
                    """;
        }
        if (!subject.isBlank()) {
            hql += " and locate(lower(:subject), lower(d.subject)) > 0";
        }
        var query = entityManager.createQuery(hql + " order by d.id desc", Option.class);
        if (viewer != null) {
            query.setParameter("viewer", viewer);
        }
        if (id != null) {
            query.setParameter("id", id);
        }
        if (excludeId != null) {
            query.setParameter("excludeId", excludeId);
        }
        if (!code.isBlank()) {
            query.setParameter("code", code.replace(" ", ""));
        }
        if (!subject.isBlank()) {
            query.setParameter("subject", subject.strip());
        }
        return query.setFirstResult(page * 10).setMaxResults(11).getResultList();
    }
}
