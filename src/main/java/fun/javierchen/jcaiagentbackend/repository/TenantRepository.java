package fun.javierchen.jcaiagentbackend.repository;

import fun.javierchen.jcaiagentbackend.model.entity.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TenantRepository extends JpaRepository<Tenant, Long> {

    /**
     * Get the personal tenant for a user.
     */
    Optional<Tenant> findFirstByOwnerUserIdAndTenantType(Long ownerUserId, String tenantType);

    /**
     * Count teams created by a user.
     */
    long countByOwnerUserIdAndTenantType(Long ownerUserId, String tenantType);

    /**
     * Fetch tenants by ids and delete flag.
     */
    List<Tenant> findByIdIn(List<Long> ids);
}
