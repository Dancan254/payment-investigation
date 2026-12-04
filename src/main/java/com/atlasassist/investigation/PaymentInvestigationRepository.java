package com.atlasassist.investigation;

import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface PaymentInvestigationRepository extends ListCrudRepository<PaymentInvestigation, UUID> {
}
