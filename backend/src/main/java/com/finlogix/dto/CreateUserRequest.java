package com.finlogix.dto;

import com.finlogix.enums.RoleCode;

import java.util.List;

/**
 * Request DTO for creating a new single-shop staff account.
 */
public class CreateUserRequest {

    private String fullName;
    private String email;
    private String phone;
    private String rawPassword;
    private List<RoleCode> roleCodes;

    public CreateUserRequest() {
    }

    public CreateUserRequest(String fullName,
                             String email,
                             String phone,
                             String rawPassword,
                             List<RoleCode> roleCodes) {
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.rawPassword = rawPassword;
        this.roleCodes = roleCodes;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getRawPassword() {
        return rawPassword;
    }

    public void setRawPassword(String rawPassword) {
        this.rawPassword = rawPassword;
    }

    public List<RoleCode> getRoleCodes() {
        return roleCodes;
    }

    public void setRoleCodes(List<RoleCode> roleCodes) {
        this.roleCodes = roleCodes;
    }
}
