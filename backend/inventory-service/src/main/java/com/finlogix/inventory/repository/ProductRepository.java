package com.finlogix.inventory.repository;

import com.finlogix.inventory.entity.ProductEntity;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link ProductEntity} supporting pessimistic
 * write locking ordered by {@code product_id ASC} for deadlock-free stock
 * mutations.
 */
public interface ProductRepository extends JpaRepository<ProductEntity, UUID> {

    Optional<ProductEntity> findBySkuCode(String skuCode);

    List<ProductEntity> findAllByOrderBySkuCodeAsc();

    List<ProductEntity> findAllByActiveTrueOrderBySkuCodeAsc();

    List<ProductEntity> findAllBySportCategoryIgnoreCaseOrderBySkuCodeAsc(String sportCategory);

    List<ProductEntity> findAllByActiveTrueAndSportCategoryIgnoreCaseOrderBySkuCodeAsc(String sportCategory);

    @Query("""
            SELECT p FROM ProductEntity p
            WHERE p.active = true AND p.availableQty < p.reorderPoint
            ORDER BY p.availableQty ASC, p.skuCode ASC
            """)
    List<ProductEntity> findShortfalls();

    List<ProductEntity> findAllByProductIdIn(Collection<UUID> productIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ProductEntity p WHERE p.productId = :productId")
    Optional<ProductEntity> findByIdForUpdate(@Param("productId") UUID productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ProductEntity p WHERE p.productId IN :productIds ORDER BY p.productId ASC")
    List<ProductEntity> findAllByIdInForUpdate(@Param("productIds") Collection<UUID> productIds);
}
