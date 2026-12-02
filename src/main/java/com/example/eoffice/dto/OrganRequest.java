package com.example.eoffice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OrganRequest {

    @NotBlank(message = "Mã định danh không được để trống")
    @Size(max = 13, message = "Mã định danh tối đa 13 ký tự")
    @Pattern(regexp = "^[A-Za-z0-9._-]*$", message = "Mã định danh chỉ gồm chữ, số và các ký tự . _ -")
    private String organId;

    @NotBlank(message = "Tên cơ quan, tổ chức không được để trống")
    @Size(max = 200, message = "Tên cơ quan, tổ chức tối đa 200 ký tự")
    private String organName;

    @Size(max = 300, message = "Địa chỉ tối đa 300 ký tự")
    private String address;

    @Email(message = "Email không đúng định dạng")
    @Size(max = 150, message = "Email tối đa 150 ký tự")
    private String email;

    @Size(max = 30, message = "Số điện thoại tối đa 30 ký tự")
    private String phone;
}
