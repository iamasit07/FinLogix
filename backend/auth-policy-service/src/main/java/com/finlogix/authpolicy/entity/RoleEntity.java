package com.finlogix.authpolicy.entity;

import com.finlogix.common.enums.RoleCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

/**
 * JPA entity mapped to the {@code roles} table.
 */
@Entity
@Table(name = "roles")
public class RoleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "role_id", nullable = false, updatable = false)
    private UUID roleId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role_code", nullable = false, unique = true, length = 50)
    private RoleCode roleCode;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(name = "authority_level", nullable = false)
    private short authorityLevel;

    public RoleEntity() {
    }

    public RoleEntity(UUID roleId, RoleCode roleCode, String displayName, short authorityLevel) {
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

    public short getAuthorityLevel() {
        return authorityLevel;
    }

    public void setAuthorityLevel(short authorityLevel) {
        this.authorityLevel = authorityLevel;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RoleEntity that)) {
            return false;
        }
        return roleId != null && Objects.equals(roleId, that.roleId);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "RoleEntity{roleId=" + roleId + ", roleCode=" + roleCode + ", authorityLevel=" + authorityLevel + '}';
    }
}
