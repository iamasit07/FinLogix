package com.finlogix.procurement.repository;

import com.finlogix.procurement.entity.PurchaseOrderItemEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link PurchaseOrderItemEntity}.
 */
public interface PurchaseOrderItemRepository extends JpaRepository<PurchaseOrderItemEntity, UUID> {

    List<PurchaseOrderItemEntity> findByPurchaseOrder_PoIdOrderByPoItemIdAsc(UUID poId);
}
