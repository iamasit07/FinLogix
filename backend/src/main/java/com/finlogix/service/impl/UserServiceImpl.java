package com.finlogix.service.impl;

import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.RoleDao;
import com.finlogix.dao.UserDao;
import com.finlogix.dto.CreateUserRequest;
import com.finlogix.dto.UpdateUserRequest;
import com.finlogix.dto.UserResponse;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.UserService;
import com.finlogix.util.PasswordHashUtils;
import com.finlogix.util.ValidationUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Constructor-injected staff and role management service.
 * Enforces Level 1 (Shop Owner) authority on staff mutations, email and phone uniqueness,
 * valid {@link UserStatus} transitions, and protection of the last active Shop Owner.
 */
public class UserServiceImpl implements UserService {

    private final UserDao userDao;
    private final RoleDao roleDao;
    private final TransactionManager transactionManager;

    public UserServiceImpl(UserDao userDao, RoleDao roleDao, TransactionManager transactionManager) {
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.roleDao = Objects.requireNonNull(roleDao, "roleDao must not be null");
        this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager must not be null");
    }

    @Override
    public UserResponse createUser(CreateUserRequest request, UUID actingUserId) {
        ValidationUtils.requireNonNull(request, "createUserRequest");
        ValidationUtils.requireNonNull(actingUserId, "actingUserId");

        String fullName = ValidationUtils.requireNonBlank(request.getFullName(), "fullName");
        String email = ValidationUtils.requireValidEmail(request.getEmail(), "email").toLowerCase(Locale.ROOT);
        String phone = ValidationUtils.requireValidIndianPhone(request.getPhone(), "phone");
        String passwordHash = PasswordHashUtils.hashSha256(request.getRawPassword());
        List<RoleCode> requestedRoles = requireNonEmptyRoleCodes(request.getRoleCodes());

        return transactionManager.executeInTransaction(() -> {
            requireActiveShopOwner(actingUserId);

            if (userDao.findByEmail(email).isPresent()) {
                throw new DuplicateResourceException("A staff account already exists with email: " + email);
            }
            if (userDao.findByPhone(phone).isPresent()) {
                throw new DuplicateResourceException("A staff account already exists with phone: " + phone);
            }

            List<UUID> roleIds = resolveRoleIds(requestedRoles);

            User newUser = new User();
            newUser.setFullName(fullName);
            newUser.setEmail(email);
            newUser.setPhone(phone);
            newUser.setPasswordHash(passwordHash);
            newUser.setStatus(UserStatus.ACTIVE);
            newUser.setCreatedBy(actingUserId);

            return UserResponse.from(userDao.create(newUser, roleIds));
        });
    }

    @Override
    public UserResponse updateUser(UUID userId, UpdateUserRequest request, UUID actingUserId) {
        ValidationUtils.requireNonNull(userId, "userId");
        ValidationUtils.requireNonNull(request, "updateUserRequest");
        ValidationUtils.requireNonNull(actingUserId, "actingUserId");

        String fullName = ValidationUtils.requireNonBlank(request.getFullName(), "fullName");
        String email = ValidationUtils.requireValidEmail(request.getEmail(), "email").toLowerCase(Locale.ROOT);
        String phone = ValidationUtils.requireValidIndianPhone(request.getPhone(), "phone");
        UserStatus status = ValidationUtils.requireNonNull(request.getStatus(), "status");
        List<RoleCode> requestedRoles = requireNonEmptyRoleCodes(request.getRoleCodes());

        return transactionManager.executeInTransaction(() -> {
            requireActiveShopOwner(actingUserId);

            User existing = userDao.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

            validateStatusTransition(existing.getStatus(), status);
            ensureNotRemovingLastActiveShopOwner(existing, status, requestedRoles);

            Optional<User> duplicateEmailOwner = userDao.findByEmail(email);
            if (duplicateEmailOwner.isPresent() && !duplicateEmailOwner.get().getUserId().equals(userId)) {
                throw new DuplicateResourceException("A staff account already exists with email: " + email);
            }

            Optional<User> duplicatePhoneOwner = userDao.findByPhone(phone);
            if (duplicatePhoneOwner.isPresent() && !duplicatePhoneOwner.get().getUserId().equals(userId)) {
                throw new DuplicateResourceException("A staff account already exists with phone: " + phone);
            }

            String passwordHash = request.getRawPassword() == null
                    ? existing.getPasswordHash()
                    : PasswordHashUtils.hashSha256(request.getRawPassword());

            List<UUID> roleIds = resolveRoleIds(requestedRoles);

            existing.setFullName(fullName);
            existing.setEmail(email);
            existing.setPhone(phone);
            existing.setPasswordHash(passwordHash);
            existing.setStatus(status);

            return UserResponse.from(userDao.update(existing, roleIds));
        });
    }

    @Override
    public UserResponse updateUserStatus(UUID userId, UserStatus newStatus, UUID actingUserId) {
        ValidationUtils.requireNonNull(userId, "userId");
        ValidationUtils.requireNonNull(newStatus, "newStatus");
        ValidationUtils.requireNonNull(actingUserId, "actingUserId");

        return transactionManager.executeInTransaction(() -> {
            requireActiveShopOwner(actingUserId);
            User existing = userDao.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

            validateStatusTransition(existing.getStatus(), newStatus);
            List<RoleCode> currentRoles = existing.getRoles().stream().map(Role::getRoleCode).toList();
            ensureNotRemovingLastActiveShopOwner(existing, newStatus, currentRoles);

            existing.setStatus(newStatus);
            return UserResponse.from(userDao.update(existing, null));
        });
    }

    @Override
    public UserResponse assignRole(UUID userId, RoleCode roleCode, UUID actingUserId) {
        ValidationUtils.requireNonNull(userId, "userId");
        ValidationUtils.requireNonNull(roleCode, "roleCode");
        ValidationUtils.requireNonNull(actingUserId, "actingUserId");

        return transactionManager.executeInTransaction(() -> {
            requireActiveShopOwner(actingUserId);
            if (!userDao.existsById(userId)) {
                throw new ResourceNotFoundException("User not found: " + userId);
            }
            Role role = roleDao.findByCode(roleCode)
                    .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleCode));
            userDao.assignRole(userId, role.getRoleId());
            return userDao.findById(userId)
                    .map(UserResponse::from)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        });
    }

    @Override
    public UserResponse revokeRole(UUID userId, RoleCode roleCode, UUID actingUserId) {
        ValidationUtils.requireNonNull(userId, "userId");
        ValidationUtils.requireNonNull(roleCode, "roleCode");
        ValidationUtils.requireNonNull(actingUserId, "actingUserId");

        return transactionManager.executeInTransaction(() -> {
            requireActiveShopOwner(actingUserId);
            User existing = userDao.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
            Role role = roleDao.findByCode(roleCode)
                    .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleCode));

            List<RoleCode> remainingRoles = existing.getRoles().stream()
                    .map(Role::getRoleCode)
                    .filter(code -> code != roleCode)
                    .toList();
            if (remainingRoles.isEmpty()) {
                throw new ValidationException("Cannot revoke the only remaining role from user: " + userId);
            }
            ensureNotRemovingLastActiveShopOwner(existing, existing.getStatus(), remainingRoles);

            userDao.revokeRole(userId, role.getRoleId());
            return userDao.findById(userId)
                    .map(UserResponse::from)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        });
    }

    @Override
    public UserResponse getUserById(UUID userId) {
        ValidationUtils.requireNonNull(userId, "userId");
        return userDao.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }

    @Override
    public UserResponse getUserByEmail(String email) {
        String normalized = ValidationUtils.requireValidEmail(email, "email").toLowerCase(Locale.ROOT);
        return userDao.findByEmail(normalized)
                .map(UserResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User not found for email: " + normalized));
    }

    @Override
    public List<UserResponse> getAllUsers() {
        return userDao.findAll().stream()
                .map(UserResponse::from)
                .toList();
    }

    @Override
    public List<Role> getAllRoles() {
        return roleDao.findAll();
    }

    private void requireActiveShopOwner(UUID actingUserId) {
        User actor = userDao.findById(actingUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Acting user not found: " + actingUserId));
        if (actor.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessRuleException("Acting user must be ACTIVE to manage staff.");
        }
        boolean isShopOwner = actor.getRoles().stream()
                .anyMatch(role -> role.getRoleCode() == RoleCode.ROLE_SHOP_OWNER);
        if (!isShopOwner) {
            throw new BusinessRuleException("Only a Level 1 Shop Owner (ROLE_SHOP_OWNER) may manage staff accounts.");
        }
    }

    private static void validateStatusTransition(UserStatus currentStatus, UserStatus targetStatus) {
        if (currentStatus == UserStatus.REVOKED && targetStatus != UserStatus.REVOKED) {
            throw new InvalidStateTransitionException(
                    "Cannot transition REVOKED user back to " + targetStatus + ".");
        }
    }

    private void ensureNotRemovingLastActiveShopOwner(User targetUser,
                                                      UserStatus nextStatus,
                                                      List<RoleCode> nextRoleCodes) {
        boolean currentlyActiveOwner = targetUser.getStatus() == UserStatus.ACTIVE
                && hasRole(targetUser, RoleCode.ROLE_SHOP_OWNER);
        if (!currentlyActiveOwner) {
            return;
        }
        boolean remainsActiveOwner = nextStatus == UserStatus.ACTIVE
                && nextRoleCodes.contains(RoleCode.ROLE_SHOP_OWNER);
        if (remainsActiveOwner) {
            return;
        }

        boolean anotherActiveOwnerExists = userDao.findAll().stream()
                .anyMatch(u -> !u.getUserId().equals(targetUser.getUserId())
                        && u.getStatus() == UserStatus.ACTIVE
                        && hasRole(u, RoleCode.ROLE_SHOP_OWNER));
        if (!anotherActiveOwnerExists) {
            throw new BusinessRuleException(
                    "Cannot deactivate or remove ROLE_SHOP_OWNER from the last active Shop Owner.");
        }
    }

    private static boolean hasRole(User user, RoleCode roleCode) {
        return user.getRoles().stream().anyMatch(r -> r.getRoleCode() == roleCode);
    }

    private static List<RoleCode> requireNonEmptyRoleCodes(List<RoleCode> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            throw new ValidationException("At least one role must be assigned.");
        }
        List<RoleCode> deduplicated = new ArrayList<>();
        for (RoleCode code : roleCodes) {
            if (code == null) {
                throw new ValidationException("roleCodes must not contain null entries.");
            }
            if (!deduplicated.contains(code)) {
                deduplicated.add(code);
            }
        }
        return deduplicated;
    }

    private List<UUID> resolveRoleIds(List<RoleCode> roleCodes) {
        List<UUID> roleIds = new ArrayList<>(roleCodes.size());
        for (RoleCode code : roleCodes) {
            Role role = roleDao.findByCode(code)
                    .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + code));
            roleIds.add(role.getRoleId());
        }
        return roleIds;
    }
}
