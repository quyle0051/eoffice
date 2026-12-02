package com.example.eoffice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DocumentTypeRequest {

    @NotBlank(message = "Tên loại văn bản không được để trống")
    @Size(max = 100, message = "Tên loại văn bản tối đa 100 ký tự")
    private String name;

    @Size(max = 10, message = "Ký hiệu tối đa 10 ký tự")
    private String abbreviation;

    @NotBlank(message = "Nhóm văn bản không được để trống")
    @Size(max = 20, message = "Nhóm văn bản tối đa 20 ký tự")
    private String category;
}
