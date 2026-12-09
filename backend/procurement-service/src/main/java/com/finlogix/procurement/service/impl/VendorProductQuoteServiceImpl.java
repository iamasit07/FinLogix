package com.finlogix.procurement.service.impl;

import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.util.MoneyUtils;
import com.finlogix.common.util.ValidationUtils;
import com.finlogix.procurement.client.InventoryClient;
import com.finlogix.procurement.dto.UpsertVendorQuoteRequest;
import com.finlogix.procurement.dto.VendorProductQuoteResponse;
import com.finlogix.procurement.entity.VendorEntity;
import com.finlogix.procurement.entity.VendorProductQuoteEntity;
import com.finlogix.procurement.repository.VendorProductQuoteRepository;
import com.finlogix.procurement.repository.VendorRepository;
import com.finlogix.procurement.service.VendorProductQuoteService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vendor-product quotation service delegating product validation to
 * {@link InventoryClient} and executing atomic PostgreSQL upserts on
 * {@code (vendor_id, product_id)}.
 */
@Service
public class VendorProductQuoteServiceImpl implements VendorProductQuoteService {

    private final VendorProductQuoteRepository quoteRepository;
    private final VendorRepository vendorRepository;
    private final InventoryClient inventoryClient;

    public VendorProductQuoteServiceImpl(VendorProductQuoteRepository quoteRepository,
            VendorRepository vendorRepository, InventoryClient inventoryClient) {
        this.quoteRepository = Objects.requireNonNull(quoteRepository, "quoteRepository must not be null");
        this.vendorRepository = Objects.requireNonNull(vendorRepository, "vendorRepository must not be null");
        this.inventoryClient = Objects.requireNonNull(inventoryClient, "inventoryClient must not be null");
    }

    @Override
    @Transactional
    public VendorProductQuoteResponse createQuote(UpsertVendorQuoteRequest request, ActorContext actor) {
        return saveQuote(null, request, actor, false);
    }

    @Override
    @Transactional
    public VendorProductQuoteResponse upsertQuote(UUID vendorId, UpsertVendorQuoteRequest request,
            ActorContext actor) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        return saveQuote(vendorId, request, actor, true);
    }

    @Override
    @Transactional
    public VendorProductQuoteResponse upsertQuote(UpsertVendorQuoteRequest request, ActorContext actor) {
        return saveQuote(null, request, actor, true);
    }

    private VendorProductQuoteResponse saveQuote(UUID pathVendorId, UpsertVendorQuoteRequest request,
            ActorContext actor, boolean allowUpsert) {
        ValidationUtils.requireNonNull(request, "quoteRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_PROCUREMENT_CLERK);

        UUID vendorId = resolveVendorId(pathVendorId, request.vendorId());
        UUID productId = ValidationUtils.requireNonNull(request.productId(), "productId");
        BigDecimal quotedUnitPrice = MoneyUtils
                .scale(ValidationUtils.requirePositive(request.quotedUnitPrice(), "quotedUnitPrice"));
        int leadTimeDays = ValidationUtils.requireNonNegative(request.leadTimeDays(), "leadTimeDays");

        VendorEntity vendor = vendorRepository.findById(vendorId)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + vendorId));
        if (!vendor.isActive()) {
            throw new BusinessRuleException("Cannot maintain quote for inactive vendor: " + vendorId);
        }

        InternalProductSummaryDto product = inventoryClient.getProduct(productId);
        if (!product.active()) {
            throw new BusinessRuleException("Cannot maintain quote for inactive product: " + productId);
        }

        if (!allowUpsert && quoteRepository.findByVendorIdAndProductId(vendorId, productId).isPresent()) {
            throw new DuplicateResourceException(
                    "Quote already exists for vendor " + vendorId + " and product " + productId);
        }

        VendorProductQuoteEntity saved = quoteRepository.upsertQuote(vendorId, productId, quotedUnitPrice,
                leadTimeDays);
        return VendorProductQuoteResponse.from(saved);
    }

    private static UUID resolveVendorId(UUID pathVendorId, UUID bodyVendorId) {
        if (pathVendorId != null) {
            if (bodyVendorId != null && !pathVendorId.equals(bodyVendorId)) {
                throw new ValidationException("vendorId in path does not match vendorId in request body.");
            }
            return pathVendorId;
        }
        return ValidationUtils.requireNonNull(bodyVendorId, "vendorId");
    }

    @Override
    @Transactional(readOnly = true)
    public VendorProductQuoteResponse getQuoteById(UUID quoteId) {
        ValidationUtils.requireNonNull(quoteId, "quoteId");
        return quoteRepository.findById(quoteId)
                .map(VendorProductQuoteResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found: " + quoteId));
    }

    @Override
    @Transactional(readOnly = true)
    public VendorProductQuoteResponse getQuote(UUID vendorId, UUID productId) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        ValidationUtils.requireNonNull(productId, "productId");
        return quoteRepository.findByVendorIdAndProductId(vendorId, productId)
                .map(VendorProductQuoteResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Quote not found for vendor " + vendorId + " and product " + productId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VendorProductQuoteResponse> getQuotesByProduct(UUID productId) {
        ValidationUtils.requireNonNull(productId, "productId");
        return quoteRepository.findByProductIdOrderByQuotedUnitPriceAscLeadTimeDaysAsc(productId).stream()
                .map(VendorProductQuoteResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<VendorProductQuoteResponse> getQuotesByVendor(UUID vendorId) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        return quoteRepository.findByVendorIdOrderByUpdatedAtDesc(vendorId).stream()
                .map(VendorProductQuoteResponse::from)
                .toList();
    }
}
