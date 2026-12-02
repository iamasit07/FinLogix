package com.finlogix.stub;

import com.finlogix.beans.ShopPolicy;
import com.finlogix.dao.ShopPolicyDao;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory fake implementation of {@link ShopPolicyDao}.
 */
public class InMemoryShopPolicyDao implements ShopPolicyDao {

    private ShopPolicy singleton;

    public InMemoryShopPolicyDao() {
    }

    public InMemoryShopPolicyDao(ShopPolicy initialPolicy) {
        if (initialPolicy != null) {
            this.singleton = copy(initialPolicy);
        }
    }

    public void clear() {
        this.singleton = null;
    }

    @Override
    public Optional<ShopPolicy> findSingleton() {
        return singleton == null ? Optional.empty() : Optional.of(copy(singleton));
    }

    @Override
    public ShopPolicy save(ShopPolicy policy) {
        if (!policy.isSingleton()) {
            throw new BusinessRuleException("is_singleton must be TRUE.");
        }
        if (singleton != null) {
            throw new DuplicateResourceException("Singleton shop_policies row already exists.");
        }
        validateCheckConstraints(policy);
        UUID id = policy.getPolicyId() != null ? policy.getPolicyId() : UUID.randomUUID();
        OffsetDateTime updatedAt = policy.getUpdatedAt() != null ? policy.getUpdatedAt() : OffsetDateTime.now();
        singleton = new ShopPolicy(
                id,
                true,
                policy.getShopName(),
                policy.getShopGstin(),
                policy.getShopAddress(),
                policy.getCurrency(),
                policy.getPoApprovalLimit(),
                policy.getMaxDiscountPct(),
                policy.getPriceSpikeAlertPct(),
                policy.getMinAcceptableMarginPct(),
                policy.getMaxVendorDefectPct(),
                policy.getMinVendorOntimePct(),
                policy.getUpdatedBy(),
                updatedAt
        );
        return copy(singleton);
    }

    @Override
    public ShopPolicy updateSingleton(ShopPolicy policy) {
        if (singleton == null) {
            throw new ResourceNotFoundException("Singleton shop_policies row does not exist.");
        }
        validateCheckConstraints(policy);
        OffsetDateTime updatedAt = policy.getUpdatedAt() != null ? policy.getUpdatedAt() : OffsetDateTime.now();
        singleton = new ShopPolicy(
                singleton.getPolicyId(),
                true,
                policy.getShopName(),
                policy.getShopGstin(),
                policy.getShopAddress(),
                policy.getCurrency(),
                policy.getPoApprovalLimit(),
                policy.getMaxDiscountPct(),
                policy.getPriceSpikeAlertPct(),
                policy.getMinAcceptableMarginPct(),
                policy.getMaxVendorDefectPct(),
                policy.getMinVendorOntimePct(),
                policy.getUpdatedBy(),
                updatedAt
        );
        return copy(singleton);
    }

    private static void validateCheckConstraints(ShopPolicy policy) {
        BigDecimal hundred = new BigDecimal("100");
        if (policy.getPoApprovalLimit().compareTo(BigDecimal.ZERO) < 0
                || policy.getPriceSpikeAlertPct().compareTo(BigDecimal.ZERO) < 0
                || policy.getMaxDiscountPct().compareTo(BigDecimal.ZERO) < 0
                || policy.getMaxDiscountPct().compareTo(hundred) > 0
                || policy.getMinAcceptableMarginPct().compareTo(BigDecimal.ZERO) < 0
                || policy.getMinAcceptableMarginPct().compareTo(hundred) > 0
                || policy.getMaxVendorDefectPct().compareTo(BigDecimal.ZERO) < 0
                || policy.getMaxVendorDefectPct().compareTo(hundred) > 0
                || policy.getMinVendorOntimePct().compareTo(BigDecimal.ZERO) < 0
                || policy.getMinVendorOntimePct().compareTo(hundred) > 0) {
            throw new BusinessRuleException("Shop policy threshold violates CHECK constraints.");
        }
    }

    private static ShopPolicy copy(ShopPolicy p) {
        return new ShopPolicy(
                p.getPolicyId(),
                p.isSingleton(),
                p.getShopName(),
                p.getShopGstin(),
                p.getShopAddress(),
                p.getCurrency(),
                p.getPoApprovalLimit(),
                p.getMaxDiscountPct(),
                p.getPriceSpikeAlertPct(),
                p.getMinAcceptableMarginPct(),
                p.getMaxVendorDefectPct(),
                p.getMinVendorOntimePct(),
                p.getUpdatedBy(),
                p.getUpdatedAt()
        );
    }
}
