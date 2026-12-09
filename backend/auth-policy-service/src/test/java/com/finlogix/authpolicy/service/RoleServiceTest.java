package com.finlogix.authpolicy.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.finlogix.authpolicy.dto.RoleResponse;
import com.finlogix.authpolicy.entity.RoleEntity;
import com.finlogix.authpolicy.repository.RoleRepository;
import com.finlogix.authpolicy.service.impl.RoleServiceImpl;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RoleServiceTest {

    @Mock
    private RoleRepository roleRepository;

    private RoleServiceImpl roleService;

    @BeforeEach
    void setUp() {
        roleService = new RoleServiceImpl(roleRepository);
    }

    @Test
    @DisplayName("Lists ordered roles and looks up by ID and RoleCode")
    void readsRolesByAllAndKeys() {
        UUID ownerRoleId = UUID.randomUUID();
        RoleEntity owner = new RoleEntity(ownerRoleId, RoleCode.ROLE_SHOP_OWNER, "Shop Owner", (short) 1);
        RoleEntity acct = new RoleEntity(UUID.randomUUID(), RoleCode.ROLE_ACCOUNTANT, "Accountant", (short) 2);

        when(roleRepository.findAllByOrderByAuthorityLevelAscRoleCodeAsc()).thenReturn(List.of(owner, acct));
        when(roleRepository.findById(ownerRoleId)).thenReturn(Optional.of(owner));
        when(roleRepository.findByRoleCode(RoleCode.ROLE_ACCOUNTANT)).thenReturn(Optional.of(acct));

        List<RoleResponse> all = roleService.getAllRoles();
        assertEquals(2, all.size());
        assertEquals(RoleCode.ROLE_SHOP_OWNER, all.get(0).roleCode());
        assertEquals(ownerRoleId, roleService.getRoleById(ownerRoleId).roleId());
        assertEquals(2, roleService.getRoleByCode(RoleCode.ROLE_ACCOUNTANT).authorityLevel());
    }

    @Test
    @DisplayName("Rejects null keys and missing role records")
    void rejectsNullAndMissingRoles() {
        assertThrows(ValidationException.class, () -> roleService.getRoleById(null));
        assertThrows(ValidationException.class, () -> roleService.getRoleByCode(null));

        UUID missingId = UUID.randomUUID();
        when(roleRepository.findById(missingId)).thenReturn(Optional.empty());
        when(roleRepository.findByRoleCode(RoleCode.ROLE_STOREKEEPER)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> roleService.getRoleById(missingId));
        assertThrows(ResourceNotFoundException.class, () -> roleService.getRoleByCode(RoleCode.ROLE_STOREKEEPER));
    }
}
