package com.northstarcoders.finlogix.model;

import com.northstarcoders.finlogix.model.enums.Role;
import com.northstarcoders.finlogix.model.enums.UserStatus;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

public class User {
    private long userId;
    private String fullName;

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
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

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public UserStatus getStatus() {
        return status;
    }

    public void setStatus(UserStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public Set<Role> getRoles() {
        return roles;
    }

    public void setRoles(Set<Role> roles) {
        this.roles = (roles == null || roles.isEmpty())
                ? EnumSet.noneOf(Role.class)
                : EnumSet.copyOf(roles);
    }

    public boolean hasRole(Role role) {
        return roles.contains(role);
    }

    public int getMaxAuthorityLevel() {
        return roles.stream()
                .mapToInt(Role::getAuthorityLevel)
                .max()
                .orElse(0);
    }

    private String email;
    private String phone;
    private String passwordHash;
    private UserStatus status = UserStatus.ACTIVE;
    private LocalDateTime createdAt;
    private Set<Role> roles = EnumSet.noneOf(Role.class);
}
