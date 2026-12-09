package com.finlogix.authpolicy.service;

import com.finlogix.authpolicy.dto.CreateUserRequest;
import com.finlogix.authpolicy.dto.UpdateUserRequest;
import com.finlogix.authpolicy.dto.UserResponse;
import com.finlogix.common.dto.internal.InternalUserSummaryDto;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.UserStatus;
import com.finlogix.common.security.ActorContext;
import java.util.List;
import java.util.UUID;

/**
 * Staff account lifecycle and RBAC role assignment operations.
 */
public interface UserService {

    UserResponse createUser(CreateUserRequest request, ActorContext actor);

    UserResponse updateUser(UUID userId, UpdateUserRequest request, ActorContext actor);

    UserResponse updateUserStatus(UUID userId, UserStatus newStatus, ActorContext actor);

    UserResponse assignRole(UUID userId, RoleCode roleCode, ActorContext actor);

    UserResponse revokeRole(UUID userId, RoleCode roleCode, ActorContext actor);

    UserResponse getUserById(UUID userId);

    List<UserResponse> getAllUsers();

    InternalUserSummaryDto getInternalUserSummary(UUID userId);
}
