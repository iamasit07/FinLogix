package com.finlogix.authpolicy.service.impl;

import com.finlogix.authpolicy.dto.CreateUserRequest;
import com.finlogix.authpolicy.dto.UpdateUserRequest;
import com.finlogix.authpolicy.dto.UserResponse;
import com.finlogix.authpolicy.entity.RoleEntity;
import com.finlogix.authpolicy.entity.UserEntity;
import com.finlogix.authpolicy.repository.RoleRepository;
import com.finlogix.authpolicy.repository.UserRepository;
import com.finlogix.authpolicy.service.UserService;
import com.finlogix.common.dto.internal.InternalUserSummaryDto;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.UserStatus;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.util.PasswordHashUtils;
import com.finlogix.common.util.ValidationUtils;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Staff account management service enforcing Level 1 ({@code ROLE_SHOP_OWNER})
 * authority, email/phone uniqueness, valid {@link UserStatus} transitions, and
 * protection of the last active Shop Owner.
 */
@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public UserServiceImpl(UserRepository userRepository, RoleRepository roleRepository) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.roleRepository = Objects.requireNonNull(roleRepository, "roleRepository must not be null");
    }

    @Override
    @Transactional
    public UserResponse createUser(CreateUserRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(request, "createUserRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER);

        String fullName = ValidationUtils.requireNonBlank(request.fullName(), "fullName");
        String email = ValidationUtils.requireValidEmail(request.email(), "email").toLowerCase(Locale.ROOT);
        String phone = ValidationUtils.requireValidIndianPhone(request.phone(), "phone");
        String passwordHash = PasswordHashUtils.hashSha256(request.rawPassword());
        List<RoleCode> requestedRoles = requireNonEmptyRoleCodes(request.roleCodes());

        requireActiveShopOwnerInDb(actor.getActorId());

        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new DuplicateResourceException("A staff account already exists with email: " + email);
        }
        if (userRepository.findByPhone(phone).isPresent()) {
            throw new DuplicateResourceException("A staff account already exists with phone: " + phone);
        }

        Set<RoleEntity> roles = resolveRoles(requestedRoles);

        UserEntity newUser = new UserEntity();
        newUser.setFullName(fullName);
        newUser.setEmail(email);
        newUser.setPhone(phone);
        newUser.setPasswordHash(passwordHash);
        newUser.setStatus(UserStatus.ACTIVE);
        newUser.setCreatedBy(actor.getActorId());
        newUser.setRoles(roles);

        return UserResponse.from(userRepository.saveAndFlush(newUser));
    }

    @Override
    @Transactional
    public UserResponse updateUser(UUID userId, UpdateUserRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(userId, "userId");
        ValidationUtils.requireNonNull(request, "updateUserRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER);

        String fullName = ValidationUtils.requireNonBlank(request.fullName(), "fullName");
        String email = ValidationUtils.requireValidEmail(request.email(), "email").toLowerCase(Locale.ROOT);
        String phone = ValidationUtils.requireValidIndianPhone(request.phone(), "phone");
        UserStatus targetStatus = ValidationUtils.requireNonNull(request.status(), "status");
        List<RoleCode> requestedRoles = requireNonEmptyRoleCodes(request.roleCodes());

        requireActiveShopOwnerInDb(actor.getActorId());

        UserEntity existing = userRepository.findWithRolesByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        validateStatusTransition(existing.getStatus(), targetStatus);
        ensureNotRemovingLastActiveShopOwner(existing, targetStatus, requestedRoles);

        Optional<UserEntity> duplicateEmail = userRepository.findByEmailIgnoreCase(email);
        if (duplicateEmail.isPresent() && !duplicateEmail.get().getUserId().equals(userId)) {
            throw new DuplicateResourceException("A staff account already exists with email: " + email);
        }

        Optional<UserEntity> duplicatePhone = userRepository.findByPhone(phone);
        if (duplicatePhone.isPresent() && !duplicatePhone.get().getUserId().equals(userId)) {
            throw new DuplicateResourceException("A staff account already exists with phone: " + phone);
        }

        String passwordHash = request.rawPassword() == null
                ? existing.getPasswordHash()
                : PasswordHashUtils.hashSha256(request.rawPassword());

        Set<RoleEntity> roles = resolveRoles(requestedRoles);

        existing.setFullName(fullName);
        existing.setEmail(email);
        existing.setPhone(phone);
        existing.setPasswordHash(passwordHash);
        existing.setStatus(targetStatus);
        existing.setRoles(roles);

        return UserResponse.from(userRepository.saveAndFlush(existing));
    }

    @Override
    @Transactional
    public UserResponse updateUserStatus(UUID userId, UserStatus newStatus, ActorContext actor) {
        ValidationUtils.requireNonNull(userId, "userId");
        ValidationUtils.requireNonNull(newStatus, "newStatus");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER);

        requireActiveShopOwnerInDb(actor.getActorId());

        UserEntity existing = userRepository.findWithRolesByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        validateStatusTransition(existing.getStatus(), newStatus);
        List<RoleCode> currentRoles = existing.getRoles().stream().map(RoleEntity::getRoleCode).toList();
        ensureNotRemovingLastActiveShopOwner(existing, newStatus, currentRoles);

        existing.setStatus(newStatus);
        return UserResponse.from(userRepository.saveAndFlush(existing));
    }

    @Override
    @Transactional
    public UserResponse assignRole(UUID userId, RoleCode roleCode, ActorContext actor) {
        ValidationUtils.requireNonNull(userId, "userId");
        ValidationUtils.requireNonNull(roleCode, "roleCode");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER);

        requireActiveShopOwnerInDb(actor.getActorId());

        UserEntity existing = userRepository.findWithRolesByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        RoleEntity role = roleRepository.findByRoleCode(roleCode)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleCode));

        Set<RoleEntity> updatedRoles = new LinkedHashSet<>(existing.getRoles());
        updatedRoles.add(role);
        existing.setRoles(updatedRoles);

        return UserResponse.from(userRepository.saveAndFlush(existing));
    }

    @Override
    @Transactional
    public UserResponse revokeRole(UUID userId, RoleCode roleCode, ActorContext actor) {
        ValidationUtils.requireNonNull(userId, "userId");
        ValidationUtils.requireNonNull(roleCode, "roleCode");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER);

        requireActiveShopOwnerInDb(actor.getActorId());

        UserEntity existing = userRepository.findWithRolesByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        RoleEntity roleToRemove = roleRepository.findByRoleCode(roleCode)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleCode));

        List<RoleCode> remainingRoles = existing.getRoles().stream()
                .map(RoleEntity::getRoleCode)
                .filter(code -> code != roleCode)
                .toList();
        if (remainingRoles.isEmpty()) {
            throw new ValidationException("Cannot revoke the only remaining role from user: " + userId);
        }
        ensureNotRemovingLastActiveShopOwner(existing, existing.getStatus(), remainingRoles);

        Set<RoleEntity> updatedRoles = new LinkedHashSet<>(existing.getRoles());
        updatedRoles.removeIf(r -> r.getRoleId().equals(roleToRemove.getRoleId()) || r.getRoleCode() == roleCode);
        existing.setRoles(updatedRoles);

        return UserResponse.from(userRepository.saveAndFlush(existing));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(UUID userId) {
        ValidationUtils.requireNonNull(userId, "userId");
        return userRepository.findWithRolesByUserId(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAllWithRolesOrderByCreatedAtAscFullNameAsc().stream()
                .map(UserResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public InternalUserSummaryDto getInternalUserSummary(UUID userId) {
        ValidationUtils.requireNonNull(userId, "userId");
        UserEntity user = userRepository.findWithRolesByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        Set<RoleCode> roles = user.getRoles().stream()
                .map(RoleEntity::getRoleCode)
                .collect(Collectors.toUnmodifiableSet());
        return new InternalUserSummaryDto(user.getUserId(), user.getFullName(), user.getEmail(), user.getStatus(),
                roles);
    }

    private void requireActiveShopOwnerInDb(UUID actingUserId) {
        UserEntity actor = userRepository.findWithRolesByUserId(actingUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Acting user not found: " + actingUserId));
        if (actor.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("Acting user must be ACTIVE to manage staff.");
        }
        boolean isShopOwner = hasRole(actor, RoleCode.ROLE_SHOP_OWNER);
        if (!isShopOwner) {
            throw new ForbiddenException("Only a Level 1 Shop Owner (ROLE_SHOP_OWNER) may manage staff accounts.");
        }
    }

    private static void validateStatusTransition(UserStatus currentStatus, UserStatus targetStatus) {
        if (currentStatus == UserStatus.REVOKED && targetStatus != UserStatus.REVOKED) {
            throw new InvalidStateTransitionException("Cannot transition REVOKED user back to " + targetStatus + ".");
        }
    }

    private void ensureNotRemovingLastActiveShopOwner(UserEntity targetUser, UserStatus nextStatus,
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
        if (!userRepository.existsAnotherActiveShopOwner(targetUser.getUserId())) {
            throw new BusinessRuleException(
                    "Cannot deactivate or remove ROLE_SHOP_OWNER from the last active Shop Owner.");
        }
    }

    private static boolean hasRole(UserEntity user, RoleCode roleCode) {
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

    private Set<RoleEntity> resolveRoles(List<RoleCode> roleCodes) {
        Set<RoleEntity> resolved = new LinkedHashSet<>();
        for (RoleCode code : roleCodes) {
            RoleEntity role = roleRepository.findByRoleCode(code)
                    .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + code));
            resolved.add(role);
        }
        return resolved;
    }
}
