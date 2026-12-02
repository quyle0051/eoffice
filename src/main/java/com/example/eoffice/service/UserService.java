package com.example.eoffice.service;

import com.example.eoffice.dto.UserRequest;
import com.example.eoffice.dto.UserResponse;
import com.example.eoffice.entity.UserStatus;

import java.util.List;

public interface UserService {
    List<UserResponse> findAll();

    UserResponse findById(Long id);

    UserResponse create(UserRequest request);

    UserResponse update(Long id, UserRequest request, String currentEmail);

    UserResponse updateRoles(Long id, List<String> roles, String currentEmail);

    UserResponse updateStatus(Long id, UserStatus status, String currentEmail);

    void resetPassword(Long id, String newPassword);
}
