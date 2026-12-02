package com.example.eoffice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class DepartmentRequest {

    @NotBlank(message = "Tên phòng ban không được để trống")
    @Size(max = 255, message = "Tên phòng ban tối đa 255 ký tự")
    private String name;

    @Size(max = 50, message = "Tên viết tắt tối đa 50 ký tự")
    private String shortName;

    private Long parentId;
    private Long headId;
    private List<Long> deputyIds;
    private List<Long> clerkIds;
}
