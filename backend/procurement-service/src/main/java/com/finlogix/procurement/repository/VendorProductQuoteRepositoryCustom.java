package com.finlogix.procurement.repository;

import com.finlogix.procurement.entity.VendorProductQuoteEntity;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Custom repository fragment for atomic PostgreSQL
 * {@code ON CONFLICT (vendor_id, product_id) DO UPDATE ... RETURNING} upserts
 * synchronized with the JPA persistence context.
 */
public interface VendorProductQuoteRepositoryCustom {

    VendorProductQuoteEntity upsertQuote(UUID vendorId, UUID productId, BigDecimal quotedUnitPrice, int leadTimeDays);
}
