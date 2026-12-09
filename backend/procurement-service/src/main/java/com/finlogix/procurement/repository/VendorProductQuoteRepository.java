package com.finlogix.procurement.repository;

import com.finlogix.procurement.entity.VendorProductQuoteEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link VendorProductQuoteEntity} with atomic
 * PostgreSQL {@code ON CONFLICT (vendor_id, product_id) DO UPDATE} upsert via
 * {@link VendorProductQuoteRepositoryCustom}.
 */
public interface VendorProductQuoteRepository
        extends JpaRepository<VendorProductQuoteEntity, UUID>, VendorProductQuoteRepositoryCustom {

    Optional<VendorProductQuoteEntity> findByVendorIdAndProductId(UUID vendorId, UUID productId);

    List<VendorProductQuoteEntity> findByProductIdOrderByQuotedUnitPriceAscLeadTimeDaysAsc(UUID productId);

    List<VendorProductQuoteEntity> findByVendorIdOrderByUpdatedAtDesc(UUID vendorId);
}
