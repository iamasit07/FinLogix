package com.finlogix.procurement.repository;

import com.finlogix.common.enums.PurchaseOrderStatus;
import com.finlogix.procurement.entity.PurchaseOrderEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link PurchaseOrderEntity} with pessimistic
 * locking for state transitions and GRN receipts.
 */
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrderEntity, UUID> {

    @EntityGraph(attributePaths = "items")
    Optional<PurchaseOrderEntity> findWithItemsByPoId(UUID poId);

    @EntityGraph(attributePaths = "items")
    Optional<PurchaseOrderEntity> findByPoNumber(String poNumber);

    @EntityGraph(attributePaths = "items")
    List<PurchaseOrderEntity> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "items")
    List<PurchaseOrderEntity> findAllByStatusOrderByCreatedAtDesc(PurchaseOrderStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT po FROM PurchaseOrderEntity po WHERE po.poId = :poId")
    Optional<PurchaseOrderEntity> findByIdForUpdate(@Param("poId") UUID poId);
}
