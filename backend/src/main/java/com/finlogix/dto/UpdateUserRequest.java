package com.finlogix.dto;

import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;

import java.util.List;

/**
 * Request DTO for updating an existing staff account and its role assignments.
 */
public class UpdateUserRequest {

    private String fullName;
    private String email;
    private String phone;
    private String rawPassword;
    private UserStatus status;
    private List<RoleCode> roleCodes;

    public UpdateUserRequest() {
    }

    public UpdateUserRequest(String fullName,
                             String email,
                             String phone,
                             String rawPassword,
                             UserStatus status,
                             List<RoleCode> roleCodes) {
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.rawPassword = rawPassword;
        this.status = status;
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

    public UserStatus getStatus() {
        return status;
    }

    public void setStatus(UserStatus status) {
        this.status = status;
    }

    public List<RoleCode> getRoleCodes() {
        return roleCodes;
    }

    public void setRoleCodes(List<RoleCode> roleCodes) {
        this.roleCodes = roleCodes;
    }
}
