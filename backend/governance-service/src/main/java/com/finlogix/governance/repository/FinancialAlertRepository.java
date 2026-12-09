package com.finlogix.governance.repository;

import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import com.finlogix.governance.entity.FinancialAlertEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link FinancialAlertEntity}.
 */
public interface FinancialAlertRepository
        extends JpaRepository<FinancialAlertEntity, UUID>, JpaSpecificationExecutor<FinancialAlertEntity> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM FinancialAlertEntity f WHERE f.alertId = :alertId")
    Optional<FinancialAlertEntity> findByIdForUpdate(@Param("alertId") UUID alertId);

    List<FinancialAlertEntity> findByStatusOrderByCreatedAtDesc(AlertStatus status);

    boolean existsByProductIdAndAlertTypeAndStatus(UUID productId, AlertType alertType, AlertStatus status);

    Optional<FinancialAlertEntity> findFirstByProductIdAndAlertTypeAndStatusOrderByCreatedAtDesc(UUID productId,
            AlertType alertType, AlertStatus status);

    List<FinancialAlertEntity> findByProductIdAndAlertTypeAndStatus(UUID productId, AlertType alertType,
            AlertStatus status);
}
