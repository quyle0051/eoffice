package com.example.eoffice.controller;

import com.example.eoffice.dto.PasswordResetRequest;
import com.example.eoffice.dto.UserRequest;
import com.example.eoffice.dto.UserResponse;
import com.example.eoffice.dto.UserRolesRequest;
import com.example.eoffice.dto.UserStatusRequest;
import com.example.eoffice.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService service;

    @GetMapping
    public List<UserResponse> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id:\\d+}")
    public UserResponse findById(@PathVariable("id") Long id) {
        return service.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody UserRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id:\\d+}")
    public UserResponse update(@PathVariable("id") Long id,
                               @Valid @RequestBody UserRequest request,
                               Authentication auth) {
        return service.update(id, request, auth.getName());
    }

    @PutMapping("/{id:\\d+}/roles")
    public UserResponse updateRoles(@PathVariable("id") Long id,
                                    @Valid @RequestBody UserRolesRequest request,
                                    Authentication auth) {
        return service.updateRoles(id, request.getRoles(), auth.getName());
    }

    @PutMapping("/{id:\\d+}/status")
    public UserResponse updateStatus(@PathVariable("id") Long id,
                                     @Valid @RequestBody UserStatusRequest request,
                                     Authentication auth) {
        return service.updateStatus(id, request.getStatus(), auth.getName());
    }

    @PutMapping("/{id:\\d+}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@PathVariable("id") Long id,
                              @Valid @RequestBody PasswordResetRequest request) {
        service.resetPassword(id, request.getNewPassword());
    }
}
