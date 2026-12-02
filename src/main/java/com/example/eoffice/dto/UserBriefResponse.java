package com.example.eoffice.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** Thông tin rút gọn của một người dùng, dùng để hiển thị trong phòng ban. */
@Getter
@AllArgsConstructor
public class UserBriefResponse {
    private Long id;
    private String fullName;
    private String email;
}
