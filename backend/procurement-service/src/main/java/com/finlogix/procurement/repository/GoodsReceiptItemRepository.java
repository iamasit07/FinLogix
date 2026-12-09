package com.finlogix.procurement.repository;

import com.finlogix.procurement.entity.GoodsReceiptItemEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link GoodsReceiptItemEntity}.
 */
public interface GoodsReceiptItemRepository extends JpaRepository<GoodsReceiptItemEntity, UUID> {

    List<GoodsReceiptItemEntity> findByGoodsReceipt_ReceiptIdOrderByReceiptItemIdAsc(UUID receiptId);
}
