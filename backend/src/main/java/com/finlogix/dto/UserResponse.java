package com.finlogix.dto;

import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Safe staff response DTO omitting {@code password_hash}.
 */
public class UserResponse {

    private final UUID userId;
    private final String fullName;
    private final String email;
    private final String phone;
    private final UserStatus status;
    private final UUID createdBy;
    private final OffsetDateTime createdAt;
    private final List<RoleCode> roleCodes;
    private final List<String> roleDisplayNames;
    private final Integer authorityLevel;

    public UserResponse(UUID userId,
                        String fullName,
                        String email,
                        String phone,
                        UserStatus status,
                        UUID createdBy,
                        OffsetDateTime createdAt,
                        List<RoleCode> roleCodes,
                        List<String> roleDisplayNames,
                        Integer authorityLevel) {
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.status = status;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.roleCodes = List.copyOf(roleCodes);
        this.roleDisplayNames = List.copyOf(roleDisplayNames);
        this.authorityLevel = authorityLevel;
    }

    public static UserResponse from(User user) {
        List<Role> roles = user.getRoles() == null ? List.of() : user.getRoles();
        List<RoleCode> codes = roles.stream().map(Role::getRoleCode).toList();
        List<String> names = roles.stream().map(Role::getDisplayName).toList();
        Integer minLevel = roles.stream()
                .map(Role::getAuthorityLevel)
                .min(Integer::compareTo)
                .orElse(null);

        return new UserResponse(
                user.getUserId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getStatus(),
                user.getCreatedBy(),
                user.getCreatedAt(),
                codes,
                names,
                minLevel
        );
    }

    public UUID getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public UserStatus getStatus() {
        return status;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public List<RoleCode> getRoleCodes() {
        return roleCodes;
    }

    public List<String> getRoleDisplayNames() {
        return roleDisplayNames;
    }

    public Integer getAuthorityLevel() {
        return authorityLevel;
    }

    @Override
    public String toString() {
        return "UserResponse{" +
                "userId=" + userId +
                ", fullName='" + fullName + '\'' +
                ", email='" + email + '\'' +
                ", phone='" + phone + '\'' +
                ", status=" + status +
                ", createdBy=" + createdBy +
                ", createdAt=" + createdAt +
                ", roleCodes=" + roleCodes +
                ", authorityLevel=" + authorityLevel +
                '}';
    }
}
