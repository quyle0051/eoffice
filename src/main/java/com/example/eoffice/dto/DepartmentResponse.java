package com.example.eoffice.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
public class DepartmentResponse {
    private Long id;
    private String name;
    private String shortName;
    private Long parentId;
    private String parentName;
    private UserBriefResponse head;
    private List<UserBriefResponse> deputies;
    private List<UserBriefResponse> clerks;
}
