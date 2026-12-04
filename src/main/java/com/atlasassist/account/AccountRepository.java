package com.atlasassist.account;

import com.atlasassist.shared.security.TenantId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface AccountRepository extends ListCrudRepository<Account, UUID> {

    Optional<Account> findByAccountNumberAndTenantId(String accountNumber, TenantId tenantId);
}
