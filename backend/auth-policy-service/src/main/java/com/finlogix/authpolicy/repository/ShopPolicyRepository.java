package com.finlogix.authpolicy.repository;

import com.finlogix.authpolicy.entity.ShopPolicyEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for the singleton {@code shop_policies} row.
 */
public interface ShopPolicyRepository extends JpaRepository<ShopPolicyEntity, UUID> {

    Optional<ShopPolicyEntity> findByIsSingletonTrue();
}
