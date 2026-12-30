package com.example.eoffice.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
public class UserResponse {
    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private Long departmentId;
    private String departmentName;
    public record Assignment(Long departmentId, String departmentName, boolean primaryUnit,
                             boolean additional, List<String> positions) { }
    private List<Assignment> assignments;
    private String status;
    private List<String> roles;
}
