package com.example.eoffice.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class OrganResponse {
    private Long id;
    private String organId;
    private String organName;
    private String address;
    private String email;
    private String phone;
}
