package com.atlasassist.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.atlasassist.BaseIntegrationTest;
import com.atlasassist.shared.security.TenantId;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class AccountRepositoryIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void should_allow_the_same_account_number_for_different_tenants() {
        accountRepository.save(new Account(TenantId.TENANT_A, "SHARED-100", "Tenant A Customer"));
        accountRepository.save(new Account(TenantId.TENANT_B, "SHARED-100", "Tenant B Customer"));
        entityManager.flush();

        assertThat(accountRepository.findByAccountNumberAndTenantId("SHARED-100", TenantId.TENANT_A))
                .get()
                .extracting(Account::getCustomerName)
                .isEqualTo("Tenant A Customer");
        assertThat(accountRepository.findByAccountNumberAndTenantId("SHARED-100", TenantId.TENANT_B))
                .get()
                .extracting(Account::getCustomerName)
                .isEqualTo("Tenant B Customer");
    }

    @Test
    void should_reject_duplicate_account_number_within_one_tenant() {
        accountRepository.save(new Account(TenantId.TENANT_A, "ACC-1001", "Duplicate Customer"));

        assertThatThrownBy(() -> entityManager.flush())
                .isInstanceOf(PersistenceException.class);
    }
}
