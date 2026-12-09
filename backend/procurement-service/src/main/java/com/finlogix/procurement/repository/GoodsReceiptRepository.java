package com.finlogix.procurement.repository;

import com.finlogix.procurement.entity.GoodsReceiptEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link GoodsReceiptEntity}.
 */
public interface GoodsReceiptRepository extends JpaRepository<GoodsReceiptEntity, UUID> {

    boolean existsByPoId(UUID poId);

    @EntityGraph(attributePaths = "items")
    Optional<GoodsReceiptEntity> findWithItemsByReceiptId(UUID receiptId);

    @EntityGraph(attributePaths = "items")
    Optional<GoodsReceiptEntity> findWithItemsByPoId(UUID poId);

    @EntityGraph(attributePaths = "items")
    List<GoodsReceiptEntity> findAllByOrderByCreatedAtDesc();
}
