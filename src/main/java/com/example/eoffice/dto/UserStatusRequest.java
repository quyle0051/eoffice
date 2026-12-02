package com.example.eoffice.dto;

import com.example.eoffice.entity.UserStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserStatusRequest {
    @NotNull(message = "Vui lòng chọn trạng thái")
    private UserStatus status;
}
