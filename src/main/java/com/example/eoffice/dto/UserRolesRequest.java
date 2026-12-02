package com.example.eoffice.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class UserRolesRequest {
    @NotEmpty(message = "Vui lòng chọn ít nhất một vai trò")
    private List<String> roles;
}
