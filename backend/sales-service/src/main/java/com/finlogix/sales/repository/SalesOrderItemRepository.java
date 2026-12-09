package com.finlogix.sales.repository;

import com.finlogix.sales.entity.SalesOrderItemEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link SalesOrderItemEntity}.
 */
public interface SalesOrderItemRepository extends JpaRepository<SalesOrderItemEntity, UUID> {
}
