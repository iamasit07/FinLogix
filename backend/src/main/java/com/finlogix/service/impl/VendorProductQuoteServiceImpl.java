package com.finlogix.service.impl;

import com.finlogix.beans.Product;
import com.finlogix.beans.Vendor;
import com.finlogix.beans.VendorProductQuote;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.ProductDao;
import com.finlogix.dao.UserDao;
import com.finlogix.dao.VendorDao;
import com.finlogix.dao.VendorProductQuoteDao;
import com.finlogix.dto.UpsertVendorQuoteRequest;
import com.finlogix.dto.VendorProductQuoteResponse;
import com.finlogix.enums.RoleCode;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.service.VendorProductQuoteService;
import com.finlogix.util.MoneyUtils;
import com.finlogix.util.ValidationUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Constructor-injected service managing vendor-product quotes.
 */
public class VendorProductQuoteServiceImpl implements VendorProductQuoteService {

    private final VendorProductQuoteDao quoteDao;
    private final VendorDao vendorDao;
    private final ProductDao productDao;
    private final UserDao userDao;
    private final TransactionManager transactionManager;

    public VendorProductQuoteServiceImpl(VendorProductQuoteDao quoteDao,
                                         VendorDao vendorDao,
                                         ProductDao productDao,
                                         UserDao userDao,
                                         TransactionManager transactionManager) {
        this.quoteDao = Objects.requireNonNull(quoteDao, "quoteDao must not be null");
        this.vendorDao = Objects.requireNonNull(vendorDao, "vendorDao must not be null");
        this.productDao = Objects.requireNonNull(productDao, "productDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager must not be null");
    }

    @Override
    public VendorProductQuoteResponse createQuote(UpsertVendorQuoteRequest request, UUID actingUserId) {
        return saveQuote(request, actingUserId, false);
    }

    @Override
    public VendorProductQuoteResponse upsertQuote(UpsertVendorQuoteRequest request, UUID actingUserId) {
        return saveQuote(request, actingUserId, true);
    }

    private VendorProductQuoteResponse saveQuote(UpsertVendorQuoteRequest request,
                                                 UUID actingUserId,
                                                 boolean allowUpsert) {
        ValidationUtils.requireNonNull(request, "quoteRequest");
        UUID vendorId = ValidationUtils.requireNonNull(request.getVendorId(), "vendorId");
        UUID productId = ValidationUtils.requireNonNull(request.getProductId(), "productId");
        BigDecimal quotedUnitPrice = MoneyUtils.scale(
                ValidationUtils.requirePositive(request.getQuotedUnitPrice(), "quotedUnitPrice"));
        int leadTimeDays = ValidationUtils.requireNonNegative(request.getLeadTimeDays(), "leadTimeDays");

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_PROCUREMENT_CLERK);

            Vendor vendor = vendorDao.findById(vendorId)
                    .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + vendorId));
            if (!vendor.isActive()) {
                throw new BusinessRuleException("Cannot maintain quote for inactive vendor: " + vendorId);
            }

            Product product = productDao.findById(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
            if (!product.isActive()) {
                throw new BusinessRuleException("Cannot maintain quote for inactive product: " + productId);
            }

            VendorProductQuote quote = new VendorProductQuote();
            quote.setVendorId(vendorId);
            quote.setProductId(productId);
            quote.setQuotedUnitPrice(quotedUnitPrice);
            quote.setLeadTimeDays(leadTimeDays);

            VendorProductQuote persisted = allowUpsert ? quoteDao.upsert(quote) : quoteDao.create(quote);
            return VendorProductQuoteResponse.from(persisted);
        });
    }

    @Override
    public VendorProductQuoteResponse getQuoteById(UUID quoteId) {
        ValidationUtils.requireNonNull(quoteId, "quoteId");
        return quoteDao.findById(quoteId)
                .map(VendorProductQuoteResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found: " + quoteId));
    }

    @Override
    public VendorProductQuoteResponse getQuote(UUID vendorId, UUID productId) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        ValidationUtils.requireNonNull(productId, "productId");
        return quoteDao.findByVendorAndProduct(vendorId, productId)
                .map(VendorProductQuoteResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Quote not found for vendor " + vendorId + " and product " + productId));
    }

    @Override
    public List<VendorProductQuoteResponse> getQuotesByProduct(UUID productId) {
        ValidationUtils.requireNonNull(productId, "productId");
        return quoteDao.findByProductId(productId).stream()
                .map(VendorProductQuoteResponse::from)
                .toList();
    }

    @Override
    public List<VendorProductQuoteResponse> getQuotesByVendor(UUID vendorId) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        return quoteDao.findByVendorId(vendorId).stream()
                .map(VendorProductQuoteResponse::from)
                .toList();
    }
}
