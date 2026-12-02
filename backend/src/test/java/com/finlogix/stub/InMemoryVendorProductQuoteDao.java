package com.finlogix.stub;

import com.finlogix.beans.VendorProductQuote;
import com.finlogix.dao.ProductDao;
import com.finlogix.dao.VendorDao;
import com.finlogix.dao.VendorProductQuoteDao;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ValidationException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory fake implementation of {@link VendorProductQuoteDao}.
 */
public class InMemoryVendorProductQuoteDao implements VendorProductQuoteDao {

    private final Map<UUID, VendorProductQuote> quotesById = new LinkedHashMap<>();
    private final VendorDao vendorDao;
    private final ProductDao productDao;

    public InMemoryVendorProductQuoteDao(VendorDao vendorDao, ProductDao productDao) {
        this.vendorDao = vendorDao;
        this.productDao = productDao;
    }

    public void clear() {
        quotesById.clear();
    }

    @Override
    public VendorProductQuote create(VendorProductQuote quote) {
        validateReferencesAndConstraints(quote);
        if (findByVendorAndProduct(quote.getVendorId(), quote.getProductId()).isPresent()) {
            throw new DuplicateResourceException("Duplicate quote for vendor " + quote.getVendorId()
                    + " and product " + quote.getProductId());
        }
        UUID id = quote.getQuoteId() != null ? quote.getQuoteId() : UUID.randomUUID();
        VendorProductQuote stored = new VendorProductQuote(
                id,
                quote.getVendorId(),
                quote.getProductId(),
                quote.getQuotedUnitPrice(),
                quote.getLeadTimeDays(),
                OffsetDateTime.now()
        );
        quotesById.put(id, stored);
        return copy(stored);
    }

    @Override
    public VendorProductQuote upsert(VendorProductQuote quote) {
        validateReferencesAndConstraints(quote);
        Optional<VendorProductQuote> existing = findByVendorAndProduct(quote.getVendorId(), quote.getProductId());
        UUID id = existing.map(VendorProductQuote::getQuoteId)
                .orElseGet(() -> quote.getQuoteId() != null ? quote.getQuoteId() : UUID.randomUUID());
        VendorProductQuote stored = new VendorProductQuote(
                id,
                quote.getVendorId(),
                quote.getProductId(),
                quote.getQuotedUnitPrice(),
                quote.getLeadTimeDays(),
                OffsetDateTime.now()
        );
        quotesById.put(id, stored);
        return copy(stored);
    }

    @Override
    public Optional<VendorProductQuote> findById(UUID quoteId) {
        VendorProductQuote q = quotesById.get(quoteId);
        return q == null ? Optional.empty() : Optional.of(copy(q));
    }

    @Override
    public Optional<VendorProductQuote> findByVendorAndProduct(UUID vendorId, UUID productId) {
        return quotesById.values().stream()
                .filter(q -> q.getVendorId().equals(vendorId) && q.getProductId().equals(productId))
                .findFirst()
                .map(InMemoryVendorProductQuoteDao::copy);
    }

    @Override
    public List<VendorProductQuote> findByProductId(UUID productId) {
        return quotesById.values().stream()
                .filter(q -> q.getProductId().equals(productId))
                .sorted(Comparator.comparing(VendorProductQuote::getQuotedUnitPrice)
                        .thenComparingInt(VendorProductQuote::getLeadTimeDays))
                .map(InMemoryVendorProductQuoteDao::copy)
                .toList();
    }

    @Override
    public List<VendorProductQuote> findByVendorId(UUID vendorId) {
        return quotesById.values().stream()
                .filter(q -> q.getVendorId().equals(vendorId))
                .sorted(Comparator.comparing(VendorProductQuote::getUpdatedAt).reversed())
                .map(InMemoryVendorProductQuoteDao::copy)
                .toList();
    }

    private void validateReferencesAndConstraints(VendorProductQuote quote) {
        if (quote.getVendorId() == null || !vendorDao.existsById(quote.getVendorId())) {
            throw new ValidationException("Referenced vendor does not exist: " + quote.getVendorId());
        }
        if (quote.getProductId() == null || !productDao.existsById(quote.getProductId())) {
            throw new ValidationException("Referenced product does not exist: " + quote.getProductId());
        }
        if (quote.getQuotedUnitPrice() == null || quote.getQuotedUnitPrice().compareTo(BigDecimal.ZERO) <= 0
                || quote.getLeadTimeDays() < 0) {
            throw new BusinessRuleException("Quote violates CHECK constraints.");
        }
    }

    private static VendorProductQuote copy(VendorProductQuote q) {
        return new VendorProductQuote(
                q.getQuoteId(),
                q.getVendorId(),
                q.getProductId(),
                q.getQuotedUnitPrice(),
                q.getLeadTimeDays(),
                q.getUpdatedAt()
        );
    }
}
