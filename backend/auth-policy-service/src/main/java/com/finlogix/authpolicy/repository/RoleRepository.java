package com.finlogix.authpolicy.repository;

import com.finlogix.authpolicy.entity.RoleEntity;
import com.finlogix.common.enums.RoleCode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link RoleEntity}.
 */
public interface RoleRepository extends JpaRepository<RoleEntity, UUID> {

    Optional<RoleEntity> findByRoleCode(RoleCode roleCode);

    List<RoleEntity> findAllByOrderByAuthorityLevelAscRoleCodeAsc();
}
