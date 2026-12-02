package com.finlogix.service.impl;

import com.finlogix.beans.User;
import com.finlogix.dao.UserDao;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.util.ValidationUtils;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * Shared package-private RBAC and active-actor verification helper for service implementations.
 */
final class AuthorizationSupport {

    private AuthorizationSupport() {
    }

    static User requireActiveActorWithAnyRole(UserDao userDao, UUID actingUserId, RoleCode... allowedRoles) {
        ValidationUtils.requireNonNull(actingUserId, "actingUserId");
        User actor = userDao.findById(actingUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Acting user not found: " + actingUserId));
        if (actor.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessRuleException("Acting user must be ACTIVE: " + actingUserId);
        }

        Set<RoleCode> allowed = EnumSet.noneOf(RoleCode.class);
        for (RoleCode role : allowedRoles) {
            allowed.add(role);
        }
        boolean authorized = actor.getRoles().stream()
                .anyMatch(role -> allowed.contains(role.getRoleCode()));
        if (!authorized) {
            throw new BusinessRuleException("User " + actingUserId + " lacks required authority for this operation.");
        }
        return actor;
    }
}
