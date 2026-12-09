package com.finlogix.procurement.repository;

import com.finlogix.procurement.entity.VendorEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link VendorEntity}.
 */
public interface VendorRepository extends JpaRepository<VendorEntity, UUID> {

    Optional<VendorEntity> findByGstin(String gstin);

    Optional<VendorEntity> findByPhone(String phone);

    List<VendorEntity> findAllByOrderByLegalNameAsc();

    List<VendorEntity> findAllByActiveTrueOrderByLegalNameAsc();
}
