package com.finlogix.authpolicy.service.impl;

import com.finlogix.authpolicy.dto.ShopPolicyResponse;
import com.finlogix.authpolicy.dto.UpdateShopPolicyRequest;
import com.finlogix.authpolicy.entity.ShopPolicyEntity;
import com.finlogix.authpolicy.entity.UserEntity;
import com.finlogix.authpolicy.repository.ShopPolicyRepository;
import com.finlogix.authpolicy.repository.UserRepository;
import com.finlogix.authpolicy.service.ShopPolicyService;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.UserStatus;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.util.MoneyUtils;
import com.finlogix.common.util.ValidationUtils;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Singleton {@code shop_policies} service enforcing RBAC authority
 * ({@code ROLE_SHOP_OWNER}, {@code ROLE_ACCOUNTANT}), strict threshold bounds
 * with exact {@code 0.00} values permitted, and actor audit attribution.
 */
@Service
public class ShopPolicyServiceImpl implements ShopPolicyService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");

    private final ShopPolicyRepository shopPolicyRepository;
    private final UserRepository userRepository;

    public ShopPolicyServiceImpl(ShopPolicyRepository shopPolicyRepository, UserRepository userRepository) {
        this.shopPolicyRepository = Objects.requireNonNull(shopPolicyRepository,
                "shopPolicyRepository must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
    }

    @Override
    @Transactional(readOnly = true)
    public ShopPolicyResponse getPolicy() {
        ShopPolicyEntity policy = shopPolicyRepository.findByIsSingletonTrue()
                .orElseThrow(() -> new ResourceNotFoundException("Singleton shop policy is not initialized."));
        return ShopPolicyResponse.from(policy);
    }

    @Override
    @Transactional
    public ShopPolicyResponse updatePolicy(UpdateShopPolicyRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(request, "updateShopPolicyRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

        String shopName = ValidationUtils.requireNonBlank(request.shopName(), "shopName");
        String shopGstin = ValidationUtils.requireValidGstin(request.shopGstin(), "shopGstin");
        String shopAddress = request.shopAddress() == null ? null : request.shopAddress().trim();
        if (shopAddress != null && shopAddress.isEmpty()) {
            shopAddress = null;
        }
        String currency = ValidationUtils.requireNonBlank(request.currency(), "currency");

        BigDecimal poApprovalLimit = MoneyUtils
                .scale(ValidationUtils.requireNonNegative(request.poApprovalLimit(), "poApprovalLimit"));
        BigDecimal maxDiscountPct = MoneyUtils.scale(ValidationUtils.requireRange(request.maxDiscountPct(),
                BigDecimal.ZERO, ONE_HUNDRED, "maxDiscountPct"));
        BigDecimal priceSpikeAlertPct = MoneyUtils
                .scale(ValidationUtils.requireNonNegative(request.priceSpikeAlertPct(), "priceSpikeAlertPct"));
        BigDecimal minAcceptableMarginPct = MoneyUtils.scale(ValidationUtils.requireRange(
                request.minAcceptableMarginPct(), BigDecimal.ZERO, ONE_HUNDRED, "minAcceptableMarginPct"));
        BigDecimal maxVendorDefectPct = MoneyUtils.scale(ValidationUtils.requireRange(request.maxVendorDefectPct(),
                BigDecimal.ZERO, ONE_HUNDRED, "maxVendorDefectPct"));
        BigDecimal minVendorOntimePct = MoneyUtils.scale(ValidationUtils.requireRange(request.minVendorOntimePct(),
                BigDecimal.ZERO, ONE_HUNDRED, "minVendorOntimePct"));

        UserEntity actorEntity = userRepository.findWithRolesByUserId(actor.getActorId())
                .orElseThrow(() -> new ResourceNotFoundException("Acting user not found: " + actor.getActorId()));
        if (actorEntity.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("Acting user must be ACTIVE to update shop policy.");
        }
        boolean authorizedInDb = actorEntity.getRoles().stream()
                .anyMatch(r -> r.getRoleCode() == RoleCode.ROLE_SHOP_OWNER || r.getRoleCode() == RoleCode.ROLE_ACCOUNTANT);
        if (!authorizedInDb) {
            throw new ForbiddenException("Only Shop Owner or Accountant may update shop policies.");
        }

        ShopPolicyEntity existing = shopPolicyRepository.findByIsSingletonTrue()
                .orElseThrow(() -> new ResourceNotFoundException("Singleton shop policy is not initialized."));

        existing.setShopName(shopName);
        existing.setShopGstin(shopGstin);
        existing.setShopAddress(shopAddress);
        existing.setCurrency(currency);
        existing.setPoApprovalLimit(poApprovalLimit);
        existing.setMaxDiscountPct(maxDiscountPct);
        existing.setPriceSpikeAlertPct(priceSpikeAlertPct);
        existing.setMinAcceptableMarginPct(minAcceptableMarginPct);
        existing.setMaxVendorDefectPct(maxVendorDefectPct);
        existing.setMinVendorOntimePct(minVendorOntimePct);
        existing.setUpdatedBy(actor.getActorId());
        existing.setUpdatedAt(OffsetDateTime.now());

        return ShopPolicyResponse.from(shopPolicyRepository.saveAndFlush(existing));
    }

    @Override
    @Transactional(readOnly = true)
    public InternalPolicySnapshotDto getInternalPolicySnapshot() {
        ShopPolicyEntity policy = shopPolicyRepository.findByIsSingletonTrue()
                .orElseThrow(() -> new ResourceNotFoundException("Singleton shop policy is not initialized."));
        return new InternalPolicySnapshotDto(policy.getPolicyId(), policy.getShopName(), policy.getShopGstin(),
                policy.getCurrency(), policy.getPoApprovalLimit(), policy.getMaxDiscountPct(),
                policy.getPriceSpikeAlertPct(), policy.getMinAcceptableMarginPct(), policy.getMaxVendorDefectPct(),
                policy.getMinVendorOntimePct(), policy.getUpdatedBy(), policy.getUpdatedAt());
    }
}
