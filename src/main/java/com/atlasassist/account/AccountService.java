package com.atlasassist.account;

import com.atlasassist.shared.error.ResourceNotFoundException;
import com.atlasassist.shared.security.TenantId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository accountRepository;

    public AccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(String accountNumber, TenantId tenantId) {
        return accountRepository.findByAccountNumberAndTenantId(accountNumber, tenantId)
                .map(AccountResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Account", accountNumber));
    }
}
