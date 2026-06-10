package fun.javierchen.jcaiagentbackend.repository;

import fun.javierchen.jcaiagentbackend.model.entity.TenantUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface TenantUserRepository extends JpaRepository<TenantUser, Long> {

    Optional<TenantUser> findByTenantIdAndUserId(Long tenantId, Long userId);

    /**
     * Find membership by tenant and user (including history).
     */
    @Query(value = """
            SELECT *
            FROM tenant_user
            WHERE tenant_id = :tenantId AND user_id = :userId
            LIMIT 1
            """, nativeQuery = true)
    Optional<TenantUser> findIncludingDeletedByTenantIdAndUserId(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId);

    @Modifying
    @Transactional
    @Query(value = """
            UPDATE tenant_user
            SET is_delete = 0,
                role = :role,
                update_time = CURRENT_TIMESTAMP
            WHERE tenant_id = :tenantId AND user_id = :userId
            """, nativeQuery = true)
    int restoreByTenantIdAndUserId(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("role") String role);

    List<TenantUser> findByUserId(Long userId);

    Optional<TenantUser> findFirstByTenantIdAndUserIdNotOrderByCreateTimeAscIdAsc(Long tenantId, Long userId);

    List<TenantUser> findByTenantIdOrderByCreateTimeAscIdAsc(Long tenantId);
}
