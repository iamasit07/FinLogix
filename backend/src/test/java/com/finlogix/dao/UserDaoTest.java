package com.finlogix.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.dao.impl.JdbcRoleDao;
import com.finlogix.dao.impl.JdbcUserDao;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.support.TestDbSupport;
import com.finlogix.util.PasswordHashUtils;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class UserDaoTest extends TestDbSupport {

    private Role ensureRole(RoleDao roleDao, RoleCode code, String displayName, int level) {
        return roleDao.findByCode(code).orElseGet(() -> roleDao.save(new Role(null, code, displayName, level)));
    }

    private User newUser(String email, UUID createdBy) {
        User u = new User();
        u.setFullName("Test Staff");
        u.setEmail(email);
        u.setPhone("9876543210");
        u.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        u.setStatus(UserStatus.ACTIVE);
        u.setCreatedBy(createdBy);
        return u;
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void createsFindsAndUpdatesUserWithMultipleRoles() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());
            UserDao userDao = new JdbcUserDao(transactionManager());

            Role ownerRole = ensureRole(roleDao, RoleCode.ROLE_SHOP_OWNER, "Shop Owner", 1);
            Role accountantRole = ensureRole(roleDao, RoleCode.ROLE_ACCOUNTANT, "Accountant", 2);
            Role salesRole = ensureRole(roleDao, RoleCode.ROLE_SALES_OFFICER, "Sales Officer", 3);

            User creator = userDao.create(newUser("creator-" + UUID.randomUUID() + "@victorysports.in", null),
                    List.of(ownerRole.getRoleId()));

            String staffEmail = "staff-" + UUID.randomUUID() + "@victorysports.in";
            User created = userDao.create(newUser(staffEmail, creator.getUserId()),
                    List.of(accountantRole.getRoleId(), salesRole.getRoleId()));

            assertNotNull(created.getUserId());
            assertNotNull(created.getCreatedAt());
            assertEquals(creator.getUserId(), created.getCreatedBy());
            assertEquals(2, created.getRoles().size());
            assertTrue(userDao.existsById(created.getUserId()));

            Optional<User> byEmail = userDao.findByEmail(staffEmail.toUpperCase());
            assertTrue(byEmail.isPresent());
            assertEquals(created.getUserId(), byEmail.get().getUserId());

            created.setFullName("Updated Staff");
            created.setStatus(UserStatus.SUSPENDED);
            User updated = userDao.update(created, List.of(salesRole.getRoleId()));

            assertEquals("Updated Staff", updated.getFullName());
            assertEquals(UserStatus.SUSPENDED, updated.getStatus());
            assertEquals(1, updated.getRoles().size());
            assertEquals(RoleCode.ROLE_SALES_OFFICER, updated.getRoles().get(0).getRoleCode());
        }

        @Test
        void listsAllRolesAndUsersAndSupportsPhoneAndAtomicRoleAssignRevoke() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());
            UserDao userDao = new JdbcUserDao(transactionManager());

            Role salesRole = ensureRole(roleDao, RoleCode.ROLE_SALES_OFFICER, "Sales Officer", 3);
            Role accountantRole = ensureRole(roleDao, RoleCode.ROLE_ACCOUNTANT, "Accountant", 2);

            User created = userDao.create(newUser("list-" + UUID.randomUUID() + "@victorysports.in", null),
                    List.of(salesRole.getRoleId()));

            assertFalse(roleDao.findAll().isEmpty());
            assertTrue(userDao.findAll().stream().anyMatch(u -> u.getUserId().equals(created.getUserId())));
            assertTrue(userDao.findByPhone("9876543210").isPresent());

            // Atomic role assignment (including idempotent repeat) & revocation
            userDao.assignRole(created.getUserId(), accountantRole.getRoleId());
            userDao.assignRole(created.getUserId(), accountantRole.getRoleId());
            User withTwoRoles = userDao.findById(created.getUserId()).orElseThrow();
            assertEquals(2, withTwoRoles.getRoles().size());

            userDao.revokeRole(created.getUserId(), salesRole.getRoleId());
            User withOneRole = userDao.findById(created.getUserId()).orElseThrow();
            assertEquals(1, withOneRole.getRoles().size());
            assertEquals(RoleCode.ROLE_ACCOUNTANT, withOneRole.getRoles().get(0).getRoleCode());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsDuplicateEmailWithDuplicateResourceException() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());
            UserDao userDao = new JdbcUserDao(transactionManager());
            Role salesRole = ensureRole(roleDao, RoleCode.ROLE_SALES_OFFICER, "Sales Officer", 3);

            String email = "dup-" + UUID.randomUUID() + "@victorysports.in";
            userDao.create(newUser(email, null), List.of(salesRole.getRoleId()));

            assertThrows(DuplicateResourceException.class,
                    () -> userDao.create(newUser(email, null), List.of(salesRole.getRoleId())));
        }

        @Test
        void rejectsMissingCreatedByForeignKeyWithValidationException() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());
            UserDao userDao = new JdbcUserDao(transactionManager());
            Role salesRole = ensureRole(roleDao, RoleCode.ROLE_SALES_OFFICER, "Sales Officer", 3);

            assertThrows(ValidationException.class,
                    () -> userDao.create(
                            newUser("fk-user-" + UUID.randomUUID() + "@victorysports.in", UUID.randomUUID()),
                            List.of(salesRole.getRoleId())));
        }

        @Test
        void rejectsMissingRoleForeignKeyWithValidationException() {
            UserDao userDao = new JdbcUserDao(transactionManager());

            assertThrows(ValidationException.class,
                    () -> userDao.create(newUser("fk-role-" + UUID.randomUUID() + "@victorysports.in", null),
                            List.of(UUID.randomUUID())));
        }

        @Test
        void rejectsUpdatingNonExistentUser() {
            UserDao userDao = new JdbcUserDao(transactionManager());
            User missing = newUser("missing-" + UUID.randomUUID() + "@victorysports.in", null);
            missing.setUserId(UUID.randomUUID());

            assertThrows(ResourceNotFoundException.class, () -> userDao.update(missing, List.of()));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void supportsCreatingUserWithEmptyRoleListAndMissingLookups() {
            UserDao userDao = new JdbcUserDao(transactionManager());
            User noRoles = userDao.create(newUser("noroles-" + UUID.randomUUID() + "@victorysports.in", null),
                    List.of());

            assertTrue(noRoles.getRoles().isEmpty());
            assertTrue(userDao.findById(UUID.randomUUID()).isEmpty());
            assertFalse(userDao.existsById(UUID.randomUUID()));
        }
    }
}
