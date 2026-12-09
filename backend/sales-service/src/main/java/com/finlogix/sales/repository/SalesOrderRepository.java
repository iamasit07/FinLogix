package com.finlogix.sales.repository;

import com.finlogix.common.enums.SalesOrderStatus;
import com.finlogix.sales.entity.SalesOrderEntity;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link SalesOrderEntity}.
 */
public interface SalesOrderRepository extends JpaRepository<SalesOrderEntity, UUID> {

    boolean existsByOrderNumber(String orderNumber);

    @EntityGraph(attributePaths = "items")
    Optional<SalesOrderEntity> findWithItemsByOrderId(UUID orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "items")
    @Query("SELECT o FROM SalesOrderEntity o WHERE o.orderId = :orderId")
    Optional<SalesOrderEntity> findByIdForUpdate(@Param("orderId") UUID orderId);

    @EntityGraph(attributePaths = "items")
    List<SalesOrderEntity> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "items")
    List<SalesOrderEntity> findAllByStatusOrderByCreatedAtDesc(SalesOrderStatus status);

    @Query(value = """
            SELECT COALESCE(SUM(net_payable), 0.00)
            FROM sales_orders
            WHERE customer_id = :customerId
              AND status NOT IN ('COMPLETED', 'CANCELLED', 'REJECTED')
            """, nativeQuery = true)
    BigDecimal calculateOpenCustomerExposure(@Param("customerId") UUID customerId);
}
