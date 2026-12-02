package com.finlogix.service.impl;

import com.finlogix.beans.ShopPolicy;
import com.finlogix.beans.User;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.ShopPolicyDao;
import com.finlogix.dao.UserDao;
import com.finlogix.dto.ShopPolicyResponse;
import com.finlogix.dto.UpdateShopPolicyRequest;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.service.ShopPolicyService;
import com.finlogix.util.MoneyUtils;
import com.finlogix.util.ValidationUtils;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Constructor-injected singleton shop policy service.
 * Enforces Level 1 (Shop Owner) authority, allows exact {@code 0.00} guardrail thresholds,
 * and records {@code updated_by = actingUserId}.
 */
public class ShopPolicyServiceImpl implements ShopPolicyService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");

    private final ShopPolicyDao shopPolicyDao;
    private final UserDao userDao;
    private final TransactionManager transactionManager;

    public ShopPolicyServiceImpl(ShopPolicyDao shopPolicyDao,
                                 UserDao userDao,
                                 TransactionManager transactionManager) {
        this.shopPolicyDao = Objects.requireNonNull(shopPolicyDao, "shopPolicyDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager must not be null");
    }

    @Override
    public ShopPolicyResponse getPolicy() {
        ShopPolicy policy = shopPolicyDao.findSingleton()
                .orElseThrow(() -> new ResourceNotFoundException("Singleton shop policy is not initialized."));
        return ShopPolicyResponse.from(policy);
    }

    @Override
    public ShopPolicyResponse updatePolicy(UpdateShopPolicyRequest request, UUID actingUserId) {
        ValidationUtils.requireNonNull(request, "updateShopPolicyRequest");
        ValidationUtils.requireNonNull(actingUserId, "actingUserId");

        String shopName = ValidationUtils.requireNonBlank(request.getShopName(), "shopName");
        String shopGstin = ValidationUtils.requireValidGstin(request.getShopGstin(), "shopGstin");
        String shopAddress = request.getShopAddress() == null ? null : request.getShopAddress().trim();
        String currency = ValidationUtils.requireNonBlank(request.getCurrency(), "currency");

        BigDecimal poApprovalLimit = MoneyUtils.scale(
                ValidationUtils.requireNonNegative(request.getPoApprovalLimit(), "poApprovalLimit"));
        BigDecimal maxDiscountPct = MoneyUtils.scale(
                ValidationUtils.requireRange(request.getMaxDiscountPct(), BigDecimal.ZERO, ONE_HUNDRED, "maxDiscountPct"));
        BigDecimal priceSpikeAlertPct = MoneyUtils.scale(
                ValidationUtils.requireNonNegative(request.getPriceSpikeAlertPct(), "priceSpikeAlertPct"));
        BigDecimal minAcceptableMarginPct = MoneyUtils.scale(
                ValidationUtils.requireRange(request.getMinAcceptableMarginPct(), BigDecimal.ZERO, ONE_HUNDRED, "minAcceptableMarginPct"));
        BigDecimal maxVendorDefectPct = MoneyUtils.scale(
                ValidationUtils.requireRange(request.getMaxVendorDefectPct(), BigDecimal.ZERO, ONE_HUNDRED, "maxVendorDefectPct"));
        BigDecimal minVendorOntimePct = MoneyUtils.scale(
                ValidationUtils.requireRange(request.getMinVendorOntimePct(), BigDecimal.ZERO, ONE_HUNDRED, "minVendorOntimePct"));

        return transactionManager.executeInTransaction(() -> {
            User actor = userDao.findById(actingUserId)
                    .orElseThrow(() -> new ResourceNotFoundException("Acting user not found: " + actingUserId));
            if (actor.getStatus() != UserStatus.ACTIVE) {
                throw new BusinessRuleException("Acting user must be ACTIVE to update shop policy.");
            }
            boolean isShopOwner = actor.getRoles().stream()
                    .anyMatch(role -> role.getRoleCode() == RoleCode.ROLE_SHOP_OWNER);
            if (!isShopOwner) {
                throw new BusinessRuleException("Only a Level 1 Shop Owner (ROLE_SHOP_OWNER) may update shop policies.");
            }

            ShopPolicy existing = shopPolicyDao.findSingleton()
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
            existing.setUpdatedBy(actingUserId);
            existing.setUpdatedAt(OffsetDateTime.now());

            return ShopPolicyResponse.from(shopPolicyDao.updateSingleton(existing));
        });
    }
}
