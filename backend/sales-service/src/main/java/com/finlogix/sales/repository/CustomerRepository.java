package com.finlogix.sales.repository;

import com.finlogix.common.enums.CustomerStatus;
import com.finlogix.common.enums.CustomerType;
import com.finlogix.sales.entity.CustomerEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link CustomerEntity}.
 */
public interface CustomerRepository extends JpaRepository<CustomerEntity, UUID> {

    Optional<CustomerEntity> findByGstin(String gstin);

    Optional<CustomerEntity> findByPhone(String phone);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CustomerEntity c WHERE c.customerId = :customerId")
    Optional<CustomerEntity> findByIdForUpdate(@Param("customerId") UUID customerId);

    List<CustomerEntity> findAllByOrderByCompanyNameAsc();

    List<CustomerEntity> findAllByStatusOrderByCompanyNameAsc(CustomerStatus status);

    List<CustomerEntity> findAllByCustomerTypeOrderByCompanyNameAsc(CustomerType customerType);

    List<CustomerEntity> findAllByStatusAndCustomerTypeOrderByCompanyNameAsc(CustomerStatus status,
            CustomerType customerType);
}
