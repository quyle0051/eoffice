package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.DepartmentRequest;
import com.example.eoffice.dto.DepartmentResponse;
import com.example.eoffice.dto.UserBriefResponse;
import com.example.eoffice.entity.Department;
import com.example.eoffice.entity.User;
import com.example.eoffice.repository.DepartmentRepository;
import com.example.eoffice.repository.UserRepository;
import com.example.eoffice.service.DepartmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DepartmentServiceImpl implements DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public List<DepartmentResponse> findAll() {
        return departmentRepository.findAllByOrderByIdAsc().stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DepartmentResponse findById(Long id) {
        return toResponse(findOrThrow(id));
    }

    @Override
    @Transactional
    @CacheEvict(value = "dispatchOptions", allEntries = true)
    public DepartmentResponse create(DepartmentRequest req) {
        Department department = new Department();
        copyFromRequest(department, req);
        return toResponse(departmentRepository.save(department));
    }

    @Override
    @Transactional
    @CacheEvict(value = "dispatchOptions", allEntries = true)
    public DepartmentResponse update(Long id, DepartmentRequest req) {
        Department department = findOrThrow(id);
        copyFromRequest(department, req);
        return toResponse(departmentRepository.save(department));
    }

    @Override
    @Transactional
    @CacheEvict(value = "dispatchOptions", allEntries = true)
    public void delete(Long id) {
        Department department = findOrThrow(id);
        if (departmentRepository.existsByParentId(id)) {
            throw badRequest("Không thể xóa: phòng ban này còn phòng ban con");
        }
        if (userRepository.existsByDepartmentId(id) || userRepository.existsByAdditionalDepartments_Id(id)
                || department.getHead() != null || !department.getDeputies().isEmpty() || !department.getClerks()
                        .isEmpty()) {
            throw badRequest("Không thể xóa: phòng ban này còn người dùng");
        }
        try {
            departmentRepository.delete(department);
            departmentRepository.flush();   // ép chạy ngay để bắt lỗi khóa ngoại tại đây
        } catch (DataIntegrityViolationException e) {
            throw badRequest("Không thể xóa: phòng ban đang được sử dụng ở nơi khác");
        }
    }

    // ===================== HỖ TRỢ =====================

    private void copyFromRequest(Department d, DepartmentRequest req) {
        d.setName(req.getName().trim());
        d.setShortName(blankToNull(req.getShortName()));
        d.setParent(resolveParent(d, req.getParentId()));
        if (req.getHeadId() != null && req.getDeputyIds() != null && req.getDeputyIds().contains(req.getHeadId())) {
            throw badRequest("Một người không thể vừa là trưởng phòng vừa là phó phòng của cùng đơn vị");
        }
        User head = req.getHeadId() == null ? null : findUser(req.getHeadId(), "Trưởng phòng đã chọn không tồn tại");
        var deputies = findUsers(req.getDeputyIds(), "Có phó phòng đã chọn không tồn tại");
        var clerks = findUsers(req.getClerkIds(), "Có văn thư đã chọn không tồn tại");
        if (head != null && (d.getHead() == null || !head.getId().equals(d.getHead().getId()))) {
            requireActive(head);
        }
        deputies.stream().filter(user -> !d.getDeputies().contains(user)).forEach(this::requireActive);
        clerks.stream().filter(user -> !d.getClerks().contains(user)).forEach(this::requireActive);
        d.setHead(head);
        d.getDeputies().clear();
        d.getDeputies().addAll(deputies);
        d.getClerks().clear();
        d.getClerks().addAll(clerks);
    }

    /** Tìm phòng ban cha và chặn vòng lặp (cha không được là chính nó hoặc con cháu của nó). */
    private Department resolveParent(Department current, Long parentId) {
        if (parentId == null) {
            return null;
        }
        Department parent = departmentRepository.findById(parentId)
                .orElseThrow(() -> badRequest("Phòng ban cha không tồn tại"));
        if (current.getId() != null) {
            Department walker = parent;
            while (walker != null) {
                if (walker.getId().equals(current.getId())) {
                    throw badRequest("Phòng ban cha không được là chính nó hoặc phòng ban con của nó");
                }
                walker = walker.getParent();
            }
        }
        return parent;
    }

    private void requireActive(User user) {
        if (user.getStatus() != com.example.eoffice.entity.UserStatus.ACTIVE) {
            throw badRequest("Tài khoản được bổ nhiệm phải đang hoạt động: " + user.getFullName());
        }
    }

    private User findUser(Long id, String message) {
        return userRepository.findById(id).orElseThrow(() -> badRequest(message));
    }

    private Set<User> findUsers(List<Long> ids, String message) {
        if (ids == null || ids.isEmpty()) {
            return new HashSet<>();
        }
        Set<Long> distinct = new HashSet<>(ids);
        List<User> found = userRepository.findAllById(distinct);
        if (found.size() != distinct.size()) {
            throw badRequest(message);
        }
        return new HashSet<>(found);
    }

    private Department findOrThrow(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy phòng ban"));
    }

    private DepartmentResponse toResponse(Department d) {
        Department parent = d.getParent();
        return new DepartmentResponse(
                d.getId(),
                d.getName(),
                d.getShortName(),
                parent != null ? parent.getId() : null,
                parent != null ? parent.getName() : null,
                d.getHead() != null ? toBrief(d.getHead()) : null,
                toBriefList(d.getDeputies()),
                toBriefList(d.getClerks()));
    }

    private List<UserBriefResponse> toBriefList(Set<User> users) {
        return users.stream()
                .sorted(Comparator.comparing(User::getFullName, String.CASE_INSENSITIVE_ORDER))
                .map(this::toBrief)
                .toList();
    }

    private UserBriefResponse toBrief(User u) {
        return new UserBriefResponse(u.getId(), u.getFullName(), u.getEmail());
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
