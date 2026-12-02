package com.finlogix.service;

import com.finlogix.beans.Role;
import com.finlogix.dto.CreateUserRequest;
import com.finlogix.dto.UpdateUserRequest;
import com.finlogix.dto.UserResponse;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;

import java.util.List;
import java.util.UUID;

/**
 * Service contract for single-shop staff and role management.
 */
public interface UserService {

    UserResponse createUser(CreateUserRequest request, UUID actingUserId);

    UserResponse updateUser(UUID userId, UpdateUserRequest request, UUID actingUserId);

    UserResponse updateUserStatus(UUID userId, UserStatus newStatus, UUID actingUserId);

    UserResponse assignRole(UUID userId, RoleCode roleCode, UUID actingUserId);

    UserResponse revokeRole(UUID userId, RoleCode roleCode, UUID actingUserId);

    UserResponse getUserById(UUID userId);

    UserResponse getUserByEmail(String email);

    List<UserResponse> getAllUsers();

    List<Role> getAllRoles();
}
