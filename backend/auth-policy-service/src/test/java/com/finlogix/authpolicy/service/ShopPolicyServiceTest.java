package com.finlogix.authpolicy.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.finlogix.authpolicy.dto.ShopPolicyResponse;
import com.finlogix.authpolicy.dto.UpdateShopPolicyRequest;
import com.finlogix.authpolicy.entity.RoleEntity;
import com.finlogix.authpolicy.entity.ShopPolicyEntity;
import com.finlogix.authpolicy.entity.UserEntity;
import com.finlogix.authpolicy.repository.ShopPolicyRepository;
import com.finlogix.authpolicy.repository.UserRepository;
import com.finlogix.authpolicy.service.impl.ShopPolicyServiceImpl;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.UserStatus;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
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
class ShopPolicyServiceTest {

    @Mock
    private ShopPolicyRepository shopPolicyRepository;

    @Mock
    private UserRepository userRepository;

    private ShopPolicyServiceImpl policyService;
    private UUID accountantId;
    private ActorContext accountantActor;
    private UserEntity accountantEntity;
    private ShopPolicyEntity singletonPolicy;

    @BeforeEach
    void setUp() {
        policyService = new ShopPolicyServiceImpl(shopPolicyRepository, userRepository);
        accountantId = UUID.randomUUID();
        accountantActor = new ActorContext(accountantId, "sunita@victorysports.in", Set.of(RoleCode.ROLE_ACCOUNTANT));

        accountantEntity = new UserEntity();
        accountantEntity.setUserId(accountantId);
        accountantEntity.setStatus(UserStatus.ACTIVE);
        accountantEntity.setRoles(
                Set.of(new RoleEntity(UUID.randomUUID(), RoleCode.ROLE_ACCOUNTANT, "Accountant", (short) 2)));

        singletonPolicy = new ShopPolicyEntity();
        singletonPolicy.setPolicyId(UUID.fromString("30000000-0000-4000-8000-000000000001"));
        singletonPolicy.setSingleton(true);
        singletonPolicy.setShopName("Victory Sports Emporium");
        singletonPolicy.setShopGstin("09AABCV4821M1Z5");
        singletonPolicy.setShopAddress("Meerut, UP");
        singletonPolicy.setCurrency("INR");
        singletonPolicy.setPoApprovalLimit(new BigDecimal("50000.00"));
        singletonPolicy.setMaxDiscountPct(new BigDecimal("5.00"));
        singletonPolicy.setPriceSpikeAlertPct(new BigDecimal("10.00"));
        singletonPolicy.setMinAcceptableMarginPct(new BigDecimal("15.00"));
        singletonPolicy.setMaxVendorDefectPct(new BigDecimal("5.00"));
        singletonPolicy.setMinVendorOntimePct(new BigDecimal("80.00"));
        singletonPolicy.setUpdatedAt(OffsetDateTime.now());
    }

    @Test
    @DisplayName("Reads and updates singleton policy with HALF_UP rounding and exact 0.00 / 100.00 bounds")
    void readsAndUpdatesWithExactZeroAndRounding() {
        when(shopPolicyRepository.findByIsSingletonTrue()).thenReturn(Optional.of(singletonPolicy));
        when(userRepository.findWithRolesByUserId(accountantId)).thenReturn(Optional.of(accountantEntity));
        when(shopPolicyRepository.saveAndFlush(any(ShopPolicyEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ShopPolicyResponse updated = policyService.updatePolicy(new UpdateShopPolicyRequest(
                "  Victory Sports Emporium ", "09AABCV4821M1Z5", "   ", "INR",
                BigDecimal.ZERO, new BigDecimal("0.00"), new BigDecimal("12.345"),
                new BigDecimal("100"), BigDecimal.ZERO, new BigDecimal("100.00")), accountantActor);

        assertNull(updated.shopAddress());
        assertEquals(new BigDecimal("0.00"), updated.poApprovalLimit());
        assertEquals(new BigDecimal("0.00"), updated.maxDiscountPct());
        assertEquals(new BigDecimal("12.35"), updated.priceSpikeAlertPct());
        assertEquals(new BigDecimal("100.00"), updated.minAcceptableMarginPct());
        assertEquals(new BigDecimal("0.00"), updated.maxVendorDefectPct());
        assertEquals(new BigDecimal("100.00"), updated.minVendorOntimePct());
        assertEquals(accountantId, updated.updatedBy());

        InternalPolicySnapshotDto snapshot = policyService.getInternalPolicySnapshot();
        assertEquals(new BigDecimal("0.00"), snapshot.poApprovalLimit());
        assertEquals(accountantId, snapshot.updatedBy());
    }

    @Test
    @DisplayName("Rejects out-of-range bounds, invalid GSTIN, unauthorized roles, and missing singleton")
    void rejectsInvalidBoundsAndUnauthorizedActors() {
        ActorContext salesActor = new ActorContext(UUID.randomUUID(), "sales@victorysports.in",
                Set.of(RoleCode.ROLE_SALES_OFFICER));
        assertThrows(ForbiddenException.class, () -> policyService.updatePolicy(validRequest(), salesActor));

        assertThrows(ValidationException.class, () -> policyService.updatePolicy(
                new UpdateShopPolicyRequest("Victory", "INVALID", null, "INR", BigDecimal.TEN, BigDecimal.ONE,
                        BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ONE, BigDecimal.TEN),
                accountantActor));

        assertThrows(ValidationException.class, () -> policyService.updatePolicy(
                new UpdateShopPolicyRequest("Victory", "09AABCV4821M1Z5", null, "INR", new BigDecimal("-0.01"),
                        BigDecimal.ONE, BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ONE, BigDecimal.TEN),
                accountantActor));

        assertThrows(ValidationException.class, () -> policyService.updatePolicy(
                new UpdateShopPolicyRequest("Victory", "09AABCV4821M1Z5", null, "INR", BigDecimal.TEN,
                        new BigDecimal("100.01"), BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ONE, BigDecimal.TEN),
                accountantActor));

        when(shopPolicyRepository.findByIsSingletonTrue()).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> policyService.getPolicy());
    }

    private static UpdateShopPolicyRequest validRequest() {
        return new UpdateShopPolicyRequest("Victory Sports Emporium", "09AABCV4821M1Z5", "Meerut, UP", "INR",
                new BigDecimal("50000.00"), new BigDecimal("5.00"), new BigDecimal("10.00"), new BigDecimal("15.00"),
                new BigDecimal("5.00"), new BigDecimal("80.00"));
    }
}
