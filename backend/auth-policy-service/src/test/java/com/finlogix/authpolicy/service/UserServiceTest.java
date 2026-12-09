package com.finlogix.authpolicy.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.finlogix.authpolicy.dto.CreateUserRequest;
import com.finlogix.authpolicy.dto.UpdateUserRequest;
import com.finlogix.authpolicy.dto.UserResponse;
import com.finlogix.authpolicy.entity.RoleEntity;
import com.finlogix.authpolicy.entity.UserEntity;
import com.finlogix.authpolicy.repository.RoleRepository;
import com.finlogix.authpolicy.repository.UserRepository;
import com.finlogix.authpolicy.service.impl.UserServiceImpl;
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
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    private UserServiceImpl userService;
    private UUID ownerId;
    private ActorContext ownerActor;
    private RoleEntity ownerRole;
    private RoleEntity accountantRole;
    private RoleEntity salesRole;
    private UserEntity ownerEntity;

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl(userRepository, roleRepository);
        ownerId = UUID.fromString("20000000-0000-4000-8000-000000000001");
        ownerActor = new ActorContext(ownerId, "vikram@victorysports.in", Set.of(RoleCode.ROLE_SHOP_OWNER));

        ownerRole = new RoleEntity(UUID.randomUUID(), RoleCode.ROLE_SHOP_OWNER, "Shop Owner", (short) 1);
        accountantRole = new RoleEntity(UUID.randomUUID(), RoleCode.ROLE_ACCOUNTANT, "Accountant", (short) 2);
        salesRole = new RoleEntity(UUID.randomUUID(), RoleCode.ROLE_SALES_OFFICER, "Sales Officer", (short) 3);

        ownerEntity = new UserEntity();
        ownerEntity.setUserId(ownerId);
        ownerEntity.setFullName("Vikram Malhotra");
        ownerEntity.setEmail("vikram@victorysports.in");
        ownerEntity.setPhone("9811045201");
        ownerEntity.setPasswordHash(PasswordHashUtils.hashSha256("Owner@123"));
        ownerEntity.setStatus(UserStatus.ACTIVE);
        ownerEntity.setCreatedAt(OffsetDateTime.now());
        ownerEntity.setRoles(new LinkedHashSet<>(Set.of(ownerRole)));
    }

    @Test
    @DisplayName("Creates staff with hashed password, deduplicated roles, and ActorContext createdBy")
    void createsUserWithHashedPasswordAndAudit() {
        when(userRepository.findWithRolesByUserId(ownerId)).thenReturn(Optional.of(ownerEntity));
        when(userRepository.findByEmailIgnoreCase("sunita@victorysports.in")).thenReturn(Optional.empty());
        when(userRepository.findByPhone("9811045202")).thenReturn(Optional.empty());
        when(roleRepository.findByRoleCode(RoleCode.ROLE_ACCOUNTANT)).thenReturn(Optional.of(accountantRole));
        when(roleRepository.findByRoleCode(RoleCode.ROLE_SALES_OFFICER)).thenReturn(Optional.of(salesRole));
        when(userRepository.saveAndFlush(any(UserEntity.class))).thenAnswer(inv -> {
            UserEntity saved = inv.getArgument(0);
            saved.setUserId(UUID.randomUUID());
            saved.setCreatedAt(OffsetDateTime.now());
            return saved;
        });

        UserResponse created = userService.createUser(new CreateUserRequest("  Sunita Rao ",
                "SUNITA@VictorySports.in", "9811045202", "Acct@2026",
                List.of(RoleCode.ROLE_SALES_OFFICER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER)),
                ownerActor);

        assertNotNull(created.userId());
        assertEquals("Sunita Rao", created.fullName());
        assertEquals("sunita@victorysports.in", created.email());
        assertEquals(ownerId, created.createdBy());
        assertEquals(List.of(RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER), created.roleCodes());
        assertEquals(2, created.authorityLevel());
    }

    @Test
    @DisplayName("Updates profile preserving existing password when rawPassword is null and omitting hash in toString")
    void updatesUserPreservingNullPasswordAndMaskingToString() {
        UUID staffId = UUID.randomUUID();
        String originalHash = PasswordHashUtils.hashSha256("Initial@123");
        UserEntity staff = new UserEntity();
        staff.setUserId(staffId);
        staff.setFullName("Priya Sharma");
        staff.setEmail("priya@victorysports.in");
        staff.setPhone("9811045205");
        staff.setPasswordHash(originalHash);
        staff.setStatus(UserStatus.ACTIVE);
        staff.setCreatedBy(ownerId);
        staff.setCreatedAt(OffsetDateTime.now());
        staff.setRoles(new LinkedHashSet<>(Set.of(salesRole)));

        assertFalse(staff.toString().contains(originalHash));
        assertFalse(staff.toString().contains("passwordHash"));

        when(userRepository.findWithRolesByUserId(ownerId)).thenReturn(Optional.of(ownerEntity));
        when(userRepository.findWithRolesByUserId(staffId)).thenReturn(Optional.of(staff));
        when(userRepository.findByEmailIgnoreCase("priya.verma@victorysports.in")).thenReturn(Optional.empty());
        when(userRepository.findByPhone("9811045299")).thenReturn(Optional.empty());
        when(roleRepository.findByRoleCode(RoleCode.ROLE_ACCOUNTANT)).thenReturn(Optional.of(accountantRole));
        when(userRepository.saveAndFlush(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse updated = userService.updateUser(staffId,
                new UpdateUserRequest("Priya Verma", "priya.verma@victorysports.in", "9811045299", null,
                        UserStatus.SUSPENDED, List.of(RoleCode.ROLE_ACCOUNTANT)),
                ownerActor);

        assertEquals("Priya Verma", updated.fullName());
        assertEquals(UserStatus.SUSPENDED, updated.status());
        assertEquals(originalHash, staff.getPasswordHash());
        assertEquals(List.of(RoleCode.ROLE_ACCOUNTANT), updated.roleCodes());
    }

    @Test
    @DisplayName("Rejects invalid inputs, non-owner actors, duplicates, REVOKED reactivation, and last-owner removal")
    void enforcesAllUserBusinessRules() {
        ActorContext salesActor = new ActorContext(UUID.randomUUID(), "sales@victorysports.in",
                Set.of(RoleCode.ROLE_SALES_OFFICER));
        CreateUserRequest validReq = new CreateUserRequest("Staff", "staff@victorysports.in", "9876543210", "Pw@123",
                List.of(RoleCode.ROLE_SALES_OFFICER));

        assertThrows(ForbiddenException.class, () -> userService.createUser(validReq, salesActor));
        assertThrows(ValidationException.class,
                () -> userService.createUser(new CreateUserRequest(" ", "a@b.com", "9876543210", "pw",
                        List.of(RoleCode.ROLE_SALES_OFFICER)), ownerActor));
        assertThrows(ValidationException.class,
                () -> userService.createUser(new CreateUserRequest("A", "bad-email", "9876543210", "pw",
                        List.of(RoleCode.ROLE_SALES_OFFICER)), ownerActor));
        assertThrows(ValidationException.class,
                () -> userService.createUser(new CreateUserRequest("A", "a@b.com", "5123456789", "pw",
                        List.of(RoleCode.ROLE_SALES_OFFICER)), ownerActor));
        assertThrows(ValidationException.class,
                () -> userService.createUser(new CreateUserRequest("A", "a@b.com", "9876543210", "pw",
                        Arrays.asList((RoleCode) null)), ownerActor));

        when(userRepository.findWithRolesByUserId(ownerId)).thenReturn(Optional.of(ownerEntity));
        when(userRepository.findByEmailIgnoreCase("dup@victorysports.in")).thenReturn(Optional.of(ownerEntity));
        assertThrows(DuplicateResourceException.class,
                () -> userService.createUser(new CreateUserRequest("Dup", "dup@victorysports.in", "9876543211", "pw",
                        List.of(RoleCode.ROLE_SALES_OFFICER)), ownerActor));

        when(userRepository.existsAnotherActiveShopOwner(ownerId)).thenReturn(false);
        assertThrows(BusinessRuleException.class,
                () -> userService.updateUserStatus(ownerId, UserStatus.SUSPENDED, ownerActor));
        ownerEntity.setRoles(new LinkedHashSet<>(Set.of(ownerRole, accountantRole)));
        when(roleRepository.findByRoleCode(RoleCode.ROLE_SHOP_OWNER)).thenReturn(Optional.of(ownerRole));
        assertThrows(BusinessRuleException.class,
                () -> userService.revokeRole(ownerId, RoleCode.ROLE_SHOP_OWNER, ownerActor));

        UUID revokedId = UUID.randomUUID();
        UserEntity revoked = new UserEntity();
        revoked.setUserId(revokedId);
        revoked.setStatus(UserStatus.REVOKED);
        revoked.setRoles(new LinkedHashSet<>(Set.of(salesRole)));
        when(userRepository.findWithRolesByUserId(revokedId)).thenReturn(Optional.of(revoked));
        when(roleRepository.findByRoleCode(RoleCode.ROLE_SALES_OFFICER)).thenReturn(Optional.of(salesRole));

        assertThrows(InvalidStateTransitionException.class,
                () -> userService.updateUserStatus(revokedId, UserStatus.ACTIVE, ownerActor));
        assertThrows(ValidationException.class,
                () -> userService.revokeRole(revokedId, RoleCode.ROLE_SALES_OFFICER, ownerActor));
    }

    @Test
    @DisplayName("Returns internal user summary and throws ResourceNotFoundException when missing")
    void returnsInternalUserSummary() {
        when(userRepository.findWithRolesByUserId(ownerId)).thenReturn(Optional.of(ownerEntity));
        InternalUserSummaryDto summary = userService.getInternalUserSummary(ownerId);
        assertEquals(ownerId, summary.userId());
        assertEquals(UserStatus.ACTIVE, summary.status());
        assertTrue(summary.roles().contains(RoleCode.ROLE_SHOP_OWNER));

        UUID missingId = UUID.randomUUID();
        when(userRepository.findWithRolesByUserId(missingId)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> userService.getInternalUserSummary(missingId));
    }
}
