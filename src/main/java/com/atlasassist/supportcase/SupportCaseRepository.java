package com.atlasassist.supportcase;

import com.atlasassist.shared.security.TenantId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.ListCrudRepository;

public interface SupportCaseRepository extends ListCrudRepository<SupportCase, UUID> {

    Optional<SupportCase> findByIdAndTenantId(UUID id, TenantId tenantId);

    Optional<SupportCase> findByTenantIdAndIdempotencyKey(TenantId tenantId, String idempotencyKey);

    Page<SupportCase> findByTenantId(TenantId tenantId, Pageable pageable);
}
