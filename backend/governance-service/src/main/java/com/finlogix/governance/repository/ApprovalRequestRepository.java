package com.finlogix.governance.repository;

import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.governance.entity.ApprovalRequestEntity;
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
 * Spring Data JPA repository for {@link ApprovalRequestEntity}.
 */
public interface ApprovalRequestRepository
        extends JpaRepository<ApprovalRequestEntity, UUID>, JpaSpecificationExecutor<ApprovalRequestEntity> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM ApprovalRequestEntity a WHERE a.approvalId = :approvalId")
    Optional<ApprovalRequestEntity> findByIdForUpdate(@Param("approvalId") UUID approvalId);

    List<ApprovalRequestEntity> findByStatusOrderByCreatedAtAsc(ApprovalStatus status);

    List<ApprovalRequestEntity> findByEntityTypeAndEntityIdAndStatus(ApprovalEntityType entityType, UUID entityId,
            ApprovalStatus status);
}
