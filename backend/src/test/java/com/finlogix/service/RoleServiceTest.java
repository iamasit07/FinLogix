package com.finlogix.service;

import com.finlogix.beans.Role;
import com.finlogix.enums.RoleCode;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.impl.RoleServiceImpl;
import com.finlogix.stub.InMemoryRoleDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RoleServiceTest {

    private InMemoryRoleDao roleDao;
    private RoleService roleService;

    @BeforeEach
    void setUp() {
        roleDao = new InMemoryRoleDao();
        roleService = new RoleServiceImpl(roleDao);
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void returnsAllFiveRolesAndFindsByIdAndCode() {
            List<Role> all = roleService.getAllRoles();
            assertEquals(5, all.size());
            assertEquals(RoleCode.ROLE_SHOP_OWNER, all.get(0).getRoleCode());

            Role accountant = roleService.getRoleByCode(RoleCode.ROLE_ACCOUNTANT);
            assertEquals(2, accountant.getAuthorityLevel());
            assertEquals(accountant.getRoleId(), roleService.getRoleById(accountant.getRoleId()).getRoleId());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsNullAndMissingRoleLookups() {
            assertThrows(ValidationException.class, () -> roleService.getRoleById(null));
            assertThrows(ValidationException.class, () -> roleService.getRoleByCode(null));
            assertThrows(ResourceNotFoundException.class, () -> roleService.getRoleById(UUID.randomUUID()));

            roleDao.clear();
            assertThrows(ResourceNotFoundException.class, () -> roleService.getRoleByCode(RoleCode.ROLE_SHOP_OWNER));
        }
    }
}
