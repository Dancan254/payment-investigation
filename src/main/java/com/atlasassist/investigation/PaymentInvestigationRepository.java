package com.atlasassist.investigation;

import com.atlasassist.shared.security.TenantId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface PaymentInvestigationRepository extends ListCrudRepository<PaymentInvestigation, UUID> {

    Optional<PaymentInvestigation> findByIdAndTenantId(UUID id, TenantId tenantId);
}
