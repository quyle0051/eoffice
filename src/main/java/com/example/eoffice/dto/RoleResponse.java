package com.example.eoffice.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class RoleResponse {
    private Long id;
    private String name;
    private String label;
    private String description;
}
