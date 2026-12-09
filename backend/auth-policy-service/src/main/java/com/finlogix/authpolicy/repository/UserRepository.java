package com.finlogix.authpolicy.repository;

import com.finlogix.authpolicy.entity.UserEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link UserEntity} with eager role fetching
 * via entity graphs to prevent N+1 queries.
 */
public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    @EntityGraph(attributePaths = "roles")
    Optional<UserEntity> findByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = "roles")
    Optional<UserEntity> findByPhone(String phone);

    @EntityGraph(attributePaths = "roles")
    Optional<UserEntity> findWithRolesByUserId(UUID userId);

    @EntityGraph(attributePaths = "roles")
    @Query("SELECT DISTINCT u FROM UserEntity u ORDER BY u.createdAt ASC, u.fullName ASC")
    List<UserEntity> findAllWithRolesOrderByCreatedAtAscFullNameAsc();

    @Query("""
            SELECT COUNT(DISTINCT u.userId) > 0
            FROM UserEntity u
            JOIN u.roles r
            WHERE u.userId <> :excludedUserId
              AND u.status = com.finlogix.common.enums.UserStatus.ACTIVE
              AND r.roleCode = com.finlogix.common.enums.RoleCode.ROLE_SHOP_OWNER
            """)
    boolean existsAnotherActiveShopOwner(@Param("excludedUserId") UUID excludedUserId);
}
