package com.finlogix.service;

import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.config.DatabaseConfig;
import com.finlogix.config.TransactionManager;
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
import com.finlogix.service.impl.UserServiceImpl;
import com.finlogix.stub.InMemoryRoleDao;
import com.finlogix.stub.InMemoryUserDao;
import com.finlogix.stub.NoOpTransactionManager;
import com.finlogix.util.PasswordHashUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserServiceTest {

    private InMemoryRoleDao roleDao;
    private InMemoryUserDao userDao;
    private UserService userService;
    private UUID ownerId;

    @BeforeEach
    void setUp() {
        roleDao = new InMemoryRoleDao();
        userDao = new InMemoryUserDao(roleDao);
        userService = new UserServiceImpl(userDao, roleDao, new NoOpTransactionManager());

        Role ownerRole = roleDao.findByCode(RoleCode.ROLE_SHOP_OWNER).orElseThrow();
        User owner = new User();
        owner.setUserId(UUID.fromString("20000000-0000-4000-8000-000000000001"));
        owner.setFullName("Vikram Malhotra");
        owner.setEmail("vikram@victorysports.in");
        owner.setPhone("9811045201");
        owner.setPasswordHash(PasswordHashUtils.hashSha256("Owner@123"));
        owner.setStatus(UserStatus.ACTIVE);
        ownerId = userDao.create(owner, List.of(ownerRole.getRoleId())).getUserId();
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void createsStaffWithHashedPasswordAndMultipleRoles() {
            CreateUserRequest request = new CreateUserRequest(
                    "  Sunita Rao  ",
                    "Sunita@VictorySports.in",
                    "9811045202",
                    "Finance@2026",
                    List.of(RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER)
            );

            UserResponse response = userService.createUser(request, ownerId);

            assertNotNull(response.getUserId());
            assertEquals("Sunita Rao", response.getFullName());
            assertEquals("sunita@victorysports.in", response.getEmail());
            assertEquals(UserStatus.ACTIVE, response.getStatus());
            assertEquals(ownerId, response.getCreatedBy());
            assertEquals(List.of(RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER), response.getRoleCodes());
            assertEquals(2, response.getAuthorityLevel());

            User persisted = userDao.findById(response.getUserId()).orElseThrow();
            assertTrue(PasswordHashUtils.matches("Finance@2026", persisted.getPasswordHash()));
        }

        @Test
        void updatesUserProfileRolesAndOptionalPassword() {
            UserResponse created = userService.createUser(new CreateUserRequest(
                    "Priya Sharma",
                    "priya@victorysports.in",
                    "9811045205",
                    "Sales@2026",
                    List.of(RoleCode.ROLE_SALES_OFFICER)
            ), ownerId);

            String originalHash = userDao.findById(created.getUserId()).orElseThrow().getPasswordHash();

            // Null rawPassword keeps existing password hash
            UserResponse updatedKeepPw = userService.updateUser(created.getUserId(), new UpdateUserRequest(
                    "Priya Verma",
                    "priya.verma@victorysports.in",
                    "9811045299",
                    null,
                    UserStatus.ACTIVE,
                    List.of(RoleCode.ROLE_SALES_OFFICER, RoleCode.ROLE_PROCUREMENT_CLERK)
            ), ownerId);

            assertEquals("Priya Verma", updatedKeepPw.getFullName());
            assertEquals(originalHash, userDao.findById(created.getUserId()).orElseThrow().getPasswordHash());
            assertEquals(2, updatedKeepPw.getRoleCodes().size());

            // Non-null rawPassword updates hash
            userService.updateUser(created.getUserId(), new UpdateUserRequest(
                    "Priya Verma",
                    "priya.verma@victorysports.in",
                    "9811045299",
                    "NewPass@2026",
                    UserStatus.SUSPENDED,
                    List.of(RoleCode.ROLE_SALES_OFFICER)
            ), ownerId);

            User reloaded = userDao.findById(created.getUserId()).orElseThrow();
            assertEquals(UserStatus.SUSPENDED, reloaded.getStatus());
            assertTrue(PasswordHashUtils.matches("NewPass@2026", reloaded.getPasswordHash()));
            assertFalse(reloaded.toString().contains(reloaded.getPasswordHash()));
            assertFalse(reloaded.toString().contains("passwordHash"));
        }

        @Test
        void assignsAndRevokesIndividualRolesAndRecoversSuspendedUser() {
            UserResponse created = userService.createUser(new CreateUserRequest(
                    "Kiran Patel",
                    "kiran@victorysports.in",
                    "9811045208",
                    "Kiran@2026",
                    List.of(RoleCode.ROLE_STOREKEEPER)
            ), ownerId);

            UserResponse assigned = userService.assignRole(created.getUserId(), RoleCode.ROLE_ACCOUNTANT, ownerId);
            assertEquals(List.of(RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER), assigned.getRoleCodes());

            UserResponse revokedRole = userService.revokeRole(created.getUserId(), RoleCode.ROLE_STOREKEEPER, ownerId);
            assertEquals(List.of(RoleCode.ROLE_ACCOUNTANT), revokedRole.getRoleCodes());

            userService.updateUserStatus(created.getUserId(), UserStatus.SUSPENDED, ownerId);
            UserResponse reactivated = userService.updateUserStatus(created.getUserId(), UserStatus.ACTIVE, ownerId);
            assertEquals(UserStatus.ACTIVE, reactivated.getStatus());
        }

        @Test
        void updatesStatusAndReadsByIdEmailAndAll() {
            UserResponse created = userService.createUser(new CreateUserRequest(
                    "Arjun Mehta",
                    "arjun@victorysports.in",
                    "9811045203",
                    "Store@2026",
                    List.of(RoleCode.ROLE_STOREKEEPER)
            ), ownerId);

            UserResponse revoked = userService.updateUserStatus(created.getUserId(), UserStatus.REVOKED, ownerId);
            assertEquals(UserStatus.REVOKED, revoked.getStatus());
            assertEquals(created.getUserId(), userService.getUserById(created.getUserId()).getUserId());
            assertEquals(created.getUserId(), userService.getUserByEmail("ARJUN@VICTORYSPORTS.IN").getUserId());
            assertEquals(2, userService.getAllUsers().size());
            assertEquals(5, userService.getAllRoles().size());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsInvalidInputsAndMissingActingUser() {
            assertThrows(ValidationException.class, () -> userService.createUser(null, ownerId));
            assertThrows(ValidationException.class, () -> userService.createUser(
                    new CreateUserRequest("A", "a@b.com", "9876543210", "pw", List.of(RoleCode.ROLE_SALES_OFFICER)),
                    null
            ));
            assertThrows(ResourceNotFoundException.class, () -> userService.createUser(
                    new CreateUserRequest("A", "a@b.com", "9876543210", "pw", List.of(RoleCode.ROLE_SALES_OFFICER)),
                    UUID.randomUUID()
            ));
            assertThrows(ValidationException.class, () -> userService.createUser(
                    new CreateUserRequest("   ", "a@b.com", "9876543210", "pw", List.of(RoleCode.ROLE_SALES_OFFICER)),
                    ownerId
            ));
            assertThrows(ValidationException.class, () -> userService.createUser(
                    new CreateUserRequest("Test", "bad-email", "9876543210", "pw", List.of(RoleCode.ROLE_SALES_OFFICER)),
                    ownerId
            ));
            assertThrows(ValidationException.class, () -> userService.createUser(
                    new CreateUserRequest("Test", "a@b.com", "5123456789", "pw", List.of(RoleCode.ROLE_SALES_OFFICER)),
                    ownerId
            ));
            assertThrows(ValidationException.class, () -> userService.createUser(
                    new CreateUserRequest("Test", "a@b.com", "9876543210", "   ", List.of(RoleCode.ROLE_SALES_OFFICER)),
                    ownerId
            ));
            assertThrows(ValidationException.class, () -> userService.createUser(
                    new CreateUserRequest("Test", "a@b.com", "9876543210", "pw", List.of()),
                    ownerId
            ));
            assertThrows(ValidationException.class, () -> userService.createUser(
                    new CreateUserRequest("Test", "a@b.com", "9876543210", "pw", Arrays.asList((RoleCode) null)),
                    ownerId
            ));
        }

        @Test
        void rejectsDuplicateEmailOnCreateAndUpdate() {
            UserResponse first = userService.createUser(new CreateUserRequest(
                    "First Staff", "first@victorysports.in", "9876543211", "pw1", List.of(RoleCode.ROLE_SALES_OFFICER)
            ), ownerId);

            assertThrows(DuplicateResourceException.class, () -> userService.createUser(new CreateUserRequest(
                    "Dup Staff", "FIRST@victorysports.in", "9876543212", "pw2", List.of(RoleCode.ROLE_SALES_OFFICER)
            ), ownerId));

            assertThrows(DuplicateResourceException.class, () -> userService.updateUser(first.getUserId(), new UpdateUserRequest(
                    "First Staff", "vikram@victorysports.in", "9876543211", null, UserStatus.ACTIVE,
                    List.of(RoleCode.ROLE_SALES_OFFICER)
            ), ownerId));
        }

        @Test
        void rejectsBlankPasswordOnUpdateAndMissingUsers() {
            UserResponse created = userService.createUser(new CreateUserRequest(
                    "Staff", "staff@victorysports.in", "9876543215", "pw1", List.of(RoleCode.ROLE_SALES_OFFICER)
            ), ownerId);

            assertThrows(ValidationException.class, () -> userService.updateUser(created.getUserId(), new UpdateUserRequest(
                    "Staff", "staff@victorysports.in", "9876543215", "   ", UserStatus.ACTIVE,
                    List.of(RoleCode.ROLE_SALES_OFFICER)
            ), ownerId));

            assertThrows(ResourceNotFoundException.class, () -> userService.getUserById(UUID.randomUUID()));
            assertThrows(ResourceNotFoundException.class, () -> userService.getUserByEmail("none@victorysports.in"));
            assertThrows(ResourceNotFoundException.class,
                    () -> userService.updateUserStatus(UUID.randomUUID(), UserStatus.SUSPENDED, ownerId));
        }

        @Test
        void rejectsDuplicatePhoneOnCreateAndUpdate() {
            UserResponse first = userService.createUser(new CreateUserRequest(
                    "First Staff", "phone1@victorysports.in", "9876543221", "pw1", List.of(RoleCode.ROLE_SALES_OFFICER)
            ), ownerId);

            assertThrows(DuplicateResourceException.class, () -> userService.createUser(new CreateUserRequest(
                    "Second Staff", "phone2@victorysports.in", "9876543221", "pw2", List.of(RoleCode.ROLE_SALES_OFFICER)
            ), ownerId));

            assertThrows(DuplicateResourceException.class, () -> userService.updateUser(first.getUserId(), new UpdateUserRequest(
                    "First Staff", "phone1@victorysports.in", "9811045201", null, UserStatus.ACTIVE,
                    List.of(RoleCode.ROLE_SALES_OFFICER)
            ), ownerId));
        }

        @Test
        void rejectsL2AccountantL3StaffAndInactiveOwnerMutations() {
            UserResponse accountant = userService.createUser(new CreateUserRequest(
                    "Sunita Rao", "sunita@victorysports.in", "9811045202", "Acct@123", List.of(RoleCode.ROLE_ACCOUNTANT)
            ), ownerId);
            UserResponse sales = userService.createUser(new CreateUserRequest(
                    "Priya Sharma", "priya@victorysports.in", "9811045205", "Sales@123", List.of(RoleCode.ROLE_SALES_OFFICER)
            ), ownerId);
            UserResponse suspendedOwner = userService.createUser(new CreateUserRequest(
                    "Second Owner", "owner2@victorysports.in", "9811045210", "Owner@123", List.of(RoleCode.ROLE_SHOP_OWNER)
            ), ownerId);
            userService.updateUserStatus(suspendedOwner.getUserId(), UserStatus.SUSPENDED, ownerId);

            CreateUserRequest attempt = new CreateUserRequest(
                    "Blocked", "blocked@victorysports.in", "9811045299", "Pw@123", List.of(RoleCode.ROLE_SALES_OFFICER));

            assertThrows(BusinessRuleException.class, () -> userService.createUser(attempt, accountant.getUserId()));
            assertThrows(BusinessRuleException.class, () -> userService.createUser(attempt, sales.getUserId()));
            assertThrows(BusinessRuleException.class, () -> userService.createUser(attempt, suspendedOwner.getUserId()));
            assertThrows(BusinessRuleException.class,
                    () -> userService.updateUserStatus(sales.getUserId(), UserStatus.SUSPENDED, accountant.getUserId()));
            assertThrows(BusinessRuleException.class,
                    () -> userService.assignRole(sales.getUserId(), RoleCode.ROLE_STOREKEEPER, sales.getUserId()));
        }

        @Test
        void rejectsTransitionOutOfRevokedAndRevokingOnlyRole() {
            UserResponse created = userService.createUser(new CreateUserRequest(
                    "Revoked Staff", "revoked@victorysports.in", "9811045215", "Pw@123", List.of(RoleCode.ROLE_SALES_OFFICER)
            ), ownerId);

            assertThrows(ValidationException.class,
                    () -> userService.revokeRole(created.getUserId(), RoleCode.ROLE_SALES_OFFICER, ownerId));

            userService.updateUserStatus(created.getUserId(), UserStatus.REVOKED, ownerId);

            assertThrows(InvalidStateTransitionException.class,
                    () -> userService.updateUserStatus(created.getUserId(), UserStatus.ACTIVE, ownerId));
            assertThrows(InvalidStateTransitionException.class,
                    () -> userService.updateUser(created.getUserId(), new UpdateUserRequest(
                            "Revoked Staff", "revoked@victorysports.in", "9811045215", null,
                            UserStatus.SUSPENDED, List.of(RoleCode.ROLE_SALES_OFFICER)
                    ), ownerId));
        }

        @Test
        void protectsLastActiveShopOwnerFromDeactivationOrRoleRemoval() {
            assertThrows(BusinessRuleException.class,
                    () -> userService.updateUserStatus(ownerId, UserStatus.SUSPENDED, ownerId));
            assertThrows(BusinessRuleException.class, () -> userService.updateUser(ownerId, new UpdateUserRequest(
                    "Vikram Malhotra", "vikram@victorysports.in", "9811045201", null,
                    UserStatus.ACTIVE, List.of(RoleCode.ROLE_ACCOUNTANT)
            ), ownerId));

            // Multi-role owner retains Shop Owner + Accountant, then removing Shop Owner still fails while sole owner
            userService.assignRole(ownerId, RoleCode.ROLE_ACCOUNTANT, ownerId);
            assertThrows(BusinessRuleException.class,
                    () -> userService.revokeRole(ownerId, RoleCode.ROLE_SHOP_OWNER, ownerId));

            // Once a second active Shop Owner exists, the first owner may be demoted
            userService.createUser(new CreateUserRequest(
                    "Co-Owner", "coowner@victorysports.in", "9811045219", "Owner@123", List.of(RoleCode.ROLE_SHOP_OWNER)
            ), ownerId);
            UserResponse demoted = userService.revokeRole(ownerId, RoleCode.ROLE_SHOP_OWNER, ownerId);
            assertEquals(List.of(RoleCode.ROLE_ACCOUNTANT), demoted.getRoleCodes());
        }

        @Test
        void rollsBackTransactionWhenMultiStepCreateFailsMidway() {
            AtomicInteger commitCount = new AtomicInteger();
            AtomicInteger rollbackCount = new AtomicInteger();
            AtomicBoolean autoCommit = new AtomicBoolean(true);

            DatabaseConfig recordingConfig = new DatabaseConfig("jdbc:postgresql://localhost:5432/unused", "u", "p") {
                @Override
                public Connection openConnection() {
                    return (Connection) Proxy.newProxyInstance(
                            Connection.class.getClassLoader(),
                            new Class<?>[]{Connection.class},
                            (proxy, method, args) -> switch (method.getName()) {
                                case "getAutoCommit" -> autoCommit.get();
                                case "setAutoCommit" -> {
                                    autoCommit.set((Boolean) args[0]);
                                    yield null;
                                }
                                case "commit" -> {
                                    commitCount.incrementAndGet();
                                    yield null;
                                }
                                case "rollback" -> {
                                    rollbackCount.incrementAndGet();
                                    yield null;
                                }
                                case "isClosed" -> false;
                                default -> null;
                            }
                    );
                }
            };

            TransactionManager recordingTx = new TransactionManager(recordingConfig);
            UserService txUserService = new UserServiceImpl(userDao, roleDao, recordingTx);

            // Remove ROLE_STOREKEEPER so role resolution fails inside the active transaction
            roleDao.clear();
            roleDao.save(new Role(UUID.fromString("10000000-0000-4000-8000-000000000001"),
                    RoleCode.ROLE_SHOP_OWNER, "Shop Owner", 1));

            int initialUserCount = userDao.findAll().size();
            assertThrows(ResourceNotFoundException.class, () -> txUserService.createUser(new CreateUserRequest(
                    "Partial Fail", "partial@victorysports.in", "9811045290", "Pw@123", List.of(RoleCode.ROLE_STOREKEEPER)
            ), ownerId));

            assertEquals(0, commitCount.get());
            assertEquals(1, rollbackCount.get());
            assertEquals(initialUserCount, userDao.findAll().size());
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void deduplicatesDuplicateRoleCodesAndPreservesSameEmailOnUpdate() {
            UserResponse created = userService.createUser(new CreateUserRequest(
                    "Rohit Verma",
                    "rohit@victorysports.in",
                    "9811045204",
                    "Proc@2026",
                    List.of(RoleCode.ROLE_PROCUREMENT_CLERK, RoleCode.ROLE_PROCUREMENT_CLERK, RoleCode.ROLE_SHOP_OWNER)
            ), ownerId);

            assertEquals(2, created.getRoleCodes().size());
            assertEquals(1, created.getAuthorityLevel());

            UserResponse updated = userService.updateUser(created.getUserId(), new UpdateUserRequest(
                    "Rohit Verma",
                    "ROHIT@victorysports.in",
                    "9811045204",
                    null,
                    UserStatus.ACTIVE,
                    List.of(RoleCode.ROLE_PROCUREMENT_CLERK)
            ), ownerId);

            assertEquals("rohit@victorysports.in", updated.getEmail());
            assertEquals(3, updated.getAuthorityLevel());
        }
    }
}
