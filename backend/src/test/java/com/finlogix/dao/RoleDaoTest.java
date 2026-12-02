package com.finlogix.dao;

import com.finlogix.beans.Role;
import com.finlogix.dao.impl.JdbcRoleDao;
import com.finlogix.enums.RoleCode;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.support.TestDbSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoleDaoTest extends TestDbSupport {

    private Role ensureRole(RoleDao roleDao, RoleCode code, String displayName, int level) {
        return roleDao.findByCode(code)
                .orElseGet(() -> roleDao.save(new Role(null, code, displayName, level)));
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void savesAndQueriesRolesOrderedByAuthorityLevel() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());

            Role sales = ensureRole(roleDao, RoleCode.ROLE_SALES_OFFICER, "Sales Officer", 3);
            Role owner = ensureRole(roleDao, RoleCode.ROLE_SHOP_OWNER, "Shop Owner", 1);
            Role accountant = ensureRole(roleDao, RoleCode.ROLE_ACCOUNTANT, "Accountant", 2);

            assertNotNull(owner.getRoleId());
            Optional<Role> byId = roleDao.findById(owner.getRoleId());
            assertTrue(byId.isPresent());
            assertEquals(RoleCode.ROLE_SHOP_OWNER, byId.get().getRoleCode());

            Optional<Role> byCode = roleDao.findByCode(RoleCode.ROLE_ACCOUNTANT);
            assertTrue(byCode.isPresent());
            assertEquals(accountant.getRoleId(), byCode.get().getRoleId());

            List<Role> all = roleDao.findAll();
            assertTrue(all.size() >= 3);
            assertTrue(all.indexOf(owner) < all.indexOf(accountant));
            assertTrue(all.indexOf(accountant) < all.indexOf(sales));
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsDuplicateRoleCodeWithDuplicateResourceException() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());
            ensureRole(roleDao, RoleCode.ROLE_STOREKEEPER, "Storekeeper", 3);

            assertThrows(DuplicateResourceException.class, () ->
                    roleDao.save(new Role(null, RoleCode.ROLE_STOREKEEPER, "Duplicate Storekeeper", 3)));
        }

        @Test
        void rejectsOutOfRangeAuthorityLevelCheckConstraint() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());

            assertThrows(BusinessRuleException.class, () ->
                    roleDao.save(new Role(null, RoleCode.ROLE_PROCUREMENT_CLERK, "Invalid Level", 4)));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void returnsEmptyOptionalWhenRoleDoesNotExist() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());
            assertFalse(roleDao.findById(UUID.randomUUID()).isPresent());
        }
    }
}
