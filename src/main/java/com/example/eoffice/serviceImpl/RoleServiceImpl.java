package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.RoleResponse;
import com.example.eoffice.entity.Role;
import com.example.eoffice.repository.RoleRepository;
import com.example.eoffice.service.RoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    /** Tên hiển thị và mô tả của từng vai trò, theo thứ tự hiển thị. */
    private static final Map<String, String[]> INFO = new LinkedHashMap<>();

    static {
        INFO.put("ADMIN", new String[]{"Quản trị viên",
                "Quản trị người dùng, phòng ban, phân quyền; quản lý mọi danh mục; xem tất cả văn bản."});
        INFO.put("DIRECTOR", new String[]{"Giám đốc",
                "Bút phê, duyệt văn bản đến được trình; xem và quản lý mọi nhóm công việc."});
        INFO.put("DEPUTY_DIRECTOR", new String[]{"Phó giám đốc",
                "Lãnh đạo cấp phó; xem và quản lý mọi nhóm công việc."});
        INFO.put("OFFICE_CHIEF", new String[]{"Chánh văn phòng",
                "Cho ý kiến và trình Giám đốc đối với văn bản đến được giao."});
        INFO.put("CLERK", new String[]{"Văn thư toàn cơ quan",
                "Đăng ký, cấp số văn bản đến; trình lãnh đạo, phân phát; "
                        + "phát hành, ban hành, lưu trữ văn bản đi và nội bộ; quản lý sổ văn bản, "
                        + "loại văn bản, cơ quan."});
        INFO.put("HEAD", new String[]{"Trưởng phòng",
                "Nhận và chủ trì công việc của phòng; tạo, quản lý nhóm công việc do mình tạo."});
        INFO.put("DEPUTY", new String[]{"Phó phòng",
                "Hỗ trợ trưởng phòng xử lý công việc."});
        INFO.put("STAFF", new String[]{"Chuyên viên",
                "Xử lý công việc và văn bản được giao."});
    }

    private final RoleRepository roleRepository;

    @Override
    @Transactional(readOnly = true)
    public List<RoleResponse> findAll() {
        Map<String, Role> byName = new LinkedHashMap<>();
        for (Role r : roleRepository.findAll()) {
            byName.put(r.getName(), r);
        }
        List<RoleResponse> result = new ArrayList<>();
        // Vai trò đã biết: theo thứ tự cố định
        for (Map.Entry<String, String[]> e : INFO.entrySet()) {
            Role r = byName.remove(e.getKey());
            if (r != null) {
                if (!com.example.eoffice.entity.User.isDepartmentRole(r.getName())) {
                    result.add(new RoleResponse(r.getId(), r.getName(), e.getValue()[0], e.getValue()[1]));
                }
            }
        }
        // Vai trò lạ (thêm tay trong DB): vẫn hiển thị để không bị mất
        for (Role r : byName.values()) {
            result.add(new RoleResponse(r.getId(), r.getName(), r.getName(), ""));
        }
        return result;
    }
}
