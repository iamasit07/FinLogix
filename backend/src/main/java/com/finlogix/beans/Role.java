package com.finlogix.beans;

import com.finlogix.enums.RoleCode;

import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to the {@code roles} table.
 */
public class Role {

    private UUID roleId;
    private RoleCode roleCode;
    private String displayName;
    private int authorityLevel;

    public Role() {
    }

    public Role(UUID roleId, RoleCode roleCode, String displayName, int authorityLevel) {
        this.roleId = roleId;
        this.roleCode = roleCode;
        this.displayName = displayName;
        this.authorityLevel = authorityLevel;
    }

    public UUID getRoleId() {
        return roleId;
    }

    public void setRoleId(UUID roleId) {
        this.roleId = roleId;
    }

    public RoleCode getRoleCode() {
        return roleCode;
    }

    public void setRoleCode(RoleCode roleCode) {
        this.roleCode = roleCode;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public int getAuthorityLevel() {
        return authorityLevel;
    }

    public void setAuthorityLevel(int authorityLevel) {
        this.authorityLevel = authorityLevel;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Role role)) {
            return false;
        }
        return Objects.equals(roleId, role.roleId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(roleId);
    }

    @Override
    public String toString() {
        return "Role{" +
                "roleId=" + roleId +
                ", roleCode=" + roleCode +
                ", displayName='" + displayName + '\'' +
                ", authorityLevel=" + authorityLevel +
                '}';
    }
}
