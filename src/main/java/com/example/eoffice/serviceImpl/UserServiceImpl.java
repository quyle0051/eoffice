package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.UserRequest;
import com.example.eoffice.dto.UserResponse;
import com.example.eoffice.entity.Department;
import com.example.eoffice.entity.Role;
import com.example.eoffice.entity.User;
import com.example.eoffice.entity.UserStatus;
import com.example.eoffice.repository.DepartmentRepository;
import com.example.eoffice.repository.RoleRepository;
import com.example.eoffice.repository.UserRepository;
import com.example.eoffice.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final String ADMIN = "ADMIN";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;


    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return userRepository.findAllByOrderByFullNameAsc().stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return toResponse(findOrThrow(id));
    }


    @Override
    @Transactional
    @CacheEvict(value = "dispatchOptions", allEntries = true)
    public UserResponse create(UserRequest req) {
        String email = normalizeEmail(req.getEmail());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw badRequest("Email đã được sử dụng");
        }
        if (req.getPassword() == null || req.getPassword().isBlank()) {
            throw badRequest("Vui lòng nhập mật khẩu cho tài khoản mới");
        }

        User user = new User();
        user.setFullName(req.getFullName().trim());
        user.setEmail(email);
        user.setPhone(blankToNull(req.getPhone()));
        user.setPassword(passwordEncoder.encode(req.getPassword()));   // chỉ lưu mã BCrypt
        updateDepartments(user, req);
        user.setStatus(req.getStatus() != null ? req.getStatus() : UserStatus.ACTIVE);
        user.setRoles(resolveRoles(req.getRoles()));
        return toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    @CacheEvict(value = "dispatchOptions", allEntries = true)
    public UserResponse update(Long id, UserRequest req, String currentEmail) {
        User user = findOrThrow(id);
        boolean isSelf = isSelf(user, currentEmail);

        String email = normalizeEmail(req.getEmail());
        if (!email.equalsIgnoreCase(user.getEmail())) {
            if (isSelf) {
                throw badRequest("Không thể đổi email của chính bạn khi đang đăng nhập");
            }
            if (userRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
                throw badRequest("Email đã được sử dụng");
            }
            user.setEmail(email);
        }

        Set<Role> newRoles = req.getRoles() == null ? user.getRoles() : resolveRoles(req.getRoles());
        UserStatus newStatus = req.getStatus() != null ? req.getStatus() : user.getStatus();
        guardAdminChange(user, isSelf, newRoles, newStatus);

        user.setFullName(req.getFullName().trim());
        user.setPhone(blankToNull(req.getPhone()));
        updateDepartments(user, req);
        user.setStatus(newStatus);
        if (req.getRoles() != null) {
            user.getRoles().clear();
            user.getRoles().addAll(newRoles);
        }
        return toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    @CacheEvict(value = "dispatchOptions", allEntries = true)
    public UserResponse updateRoles(Long id, List<String> roles, String currentEmail) {
        User user = findOrThrow(id);
        Set<Role> newRoles = resolveRoles(roles);
        guardAdminChange(user, isSelf(user, currentEmail), newRoles, user.getStatus());

        user.getRoles().clear();
        user.getRoles().addAll(newRoles);
        return toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    @CacheEvict(value = "dispatchOptions", allEntries = true)
    public UserResponse updateStatus(Long id, UserStatus status, String currentEmail) {
        User user = findOrThrow(id);
        guardAdminChange(user, isSelf(user, currentEmail), user.getRoles(), status);

        user.setStatus(status);
        return toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public void resetPassword(Long id, String newPassword) {
        User user = findOrThrow(id);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }


    private void guardAdminChange(User target, boolean isSelf, Set<Role> newRoles, UserStatus newStatus) {
        boolean wasActiveAdmin = target.getStatus() == UserStatus.ACTIVE && hasAdminRole(target.getRoles());
        boolean willBeActiveAdmin = newStatus == UserStatus.ACTIVE && hasAdminRole(newRoles);
        if (!wasActiveAdmin || willBeActiveAdmin) {
            return;
        }
        if (isSelf) {
            throw badRequest("Bạn không thể tự khóa tài khoản hoặc tự gỡ vai trò quản trị của chính mình");
        }
        if (userRepository.countByRoleNameAndStatus(ADMIN, UserStatus.ACTIVE) <= 1) {
            throw badRequest("Hệ thống phải còn ít nhất một quản trị viên đang hoạt động");
        }
    }

    private boolean hasAdminRole(Set<Role> roles) {
        return roles != null && roles.stream().anyMatch(r -> ADMIN.equals(r.getName()));
    }

    private boolean isSelf(User user, String currentEmail) {
        return currentEmail != null && currentEmail.equalsIgnoreCase(user.getEmail());
    }

    private Set<Role> resolveRoles(List<String> names) {
        if (names == null || names.isEmpty()) {
            throw badRequest("Vui lòng chọn ít nhất một vai trò");
        }
        Set<Role> result = new HashSet<>();
        for (String raw : names) {
            String name = raw == null ? "" : raw.trim().toUpperCase();
            if (name.startsWith("ROLE_")) {
                name = name.substring(5);
            }
            if (User.isDepartmentRole(name)) {
                throw badRequest("Trưởng phòng và phó phòng được bổ nhiệm tại trang Phòng ban");
            }
            final String roleName = name;
            Role role = roleRepository.findByName(roleName)
                    .orElseThrow(() -> badRequest("Vai trò không tồn tại: " + roleName));
            result.add(role);
        }
        return result;
    }

    private void updateDepartments(User user, UserRequest req) {
        user.setDepartment(findDepartment(req.getDepartmentId()));
        if (req.getAdditionalDepartmentIds() == null) {
            return;
        }
        Set<Long> ids = new HashSet<>(req.getAdditionalDepartmentIds());
        ids.remove(req.getDepartmentId());
        List<Department> departments = departmentRepository.findAllById(ids);
        if (departments.size() != ids.size()) {
            throw badRequest("Có đơn vị kiêm nhiệm không tồn tại");
        }
        user.getAdditionalDepartments().clear();
        user.getAdditionalDepartments().addAll(departments);
    }

    private Department findDepartment(Long departmentId) {
        if (departmentId == null) {
            return null;
        }
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> badRequest("Phòng ban không tồn tại"));
    }

    private User findOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));
    }

    private UserResponse toResponse(User u) {
        Department d = u.getDepartment();
        List<String> roleNames = u.systemRoles().sorted().toList();
        var assignments = u.assignedDepartments().stream()
                .sorted(java.util.Comparator.comparing(Department::getName).thenComparing(Department::getId))
                .map(unit -> {
                    List<String> positions = u.positionsAt(unit);
                    return new UserResponse.Assignment(unit.getId(), unit.getName(),
                            d != null && d.getId().equals(unit.getId()), u.getAdditionalDepartments().contains(unit),
                                    positions);
                }).toList();
        return new UserResponse(
                u.getId(),
                u.getFullName(),
                u.getEmail(),
                u.getPhone(),
                d != null ? d.getId() : null,
                d != null ? d.getName() : null,
                assignments, u.getStatus().name(),
                roleNames);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
