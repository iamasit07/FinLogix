package com.finlogix.procurement.repository.impl;

import com.finlogix.procurement.entity.VendorProductQuoteEntity;
import com.finlogix.procurement.repository.VendorProductQuoteRepositoryCustom;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * JPA implementation of {@link VendorProductQuoteRepositoryCustom} executing
 * PostgreSQL {@code ON CONFLICT ... RETURNING} and refreshing any L1-cached
 * instance.
 */
public class VendorProductQuoteRepositoryImpl implements VendorProductQuoteRepositoryCustom {

    private static final String UPSERT_SQL = """
            INSERT INTO vendor_product_quotes (
                quote_id, vendor_id, product_id, quoted_unit_price, lead_time_days, updated_at
            )
            VALUES (
                gen_random_uuid(), :vendorId, :productId, :quotedUnitPrice, :leadTimeDays, CURRENT_TIMESTAMP
            )
            ON CONFLICT (vendor_id, product_id)
            DO UPDATE SET
                quoted_unit_price = EXCLUDED.quoted_unit_price,
                lead_time_days    = EXCLUDED.lead_time_days,
                updated_at        = CURRENT_TIMESTAMP
            RETURNING quote_id, vendor_id, product_id, quoted_unit_price, lead_time_days, updated_at
            """;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public VendorProductQuoteEntity upsertQuote(UUID vendorId, UUID productId, BigDecimal quotedUnitPrice,
            int leadTimeDays) {
        entityManager.flush();
        VendorProductQuoteEntity entity = (VendorProductQuoteEntity) entityManager
                .createNativeQuery(UPSERT_SQL, VendorProductQuoteEntity.class)
                .setParameter("vendorId", vendorId)
                .setParameter("productId", productId)
                .setParameter("quotedUnitPrice", quotedUnitPrice)
                .setParameter("leadTimeDays", leadTimeDays)
                .getSingleResult();
        entityManager.refresh(entity);
        return entity;
    }
}
