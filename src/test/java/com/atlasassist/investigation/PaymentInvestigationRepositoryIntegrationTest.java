package com.atlasassist.investigation;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.atlasassist.BaseIntegrationTest;
import com.atlasassist.account.Account;
import com.atlasassist.account.AccountRepository;
import com.atlasassist.shared.security.TenantId;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class PaymentInvestigationRepositoryIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PaymentInvestigationRepository investigationRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void should_reject_an_investigation_linked_to_another_tenants_account() {
        Account tenantAAccount = accountRepository
                .findByAccountNumberAndTenantId("ACC-1001", TenantId.TENANT_A)
                .orElseThrow();
        PaymentInvestigation investigation = new PaymentInvestigation(
                TenantId.TENANT_B,
                tenantAAccount,
                "PAY-APPLIED-TOKEN",
                PaymentOutcome.APPLIED,
                "mock-payment-token");
        investigationRepository.save(investigation);

        assertThatThrownBy(() -> entityManager.flush())
                .isInstanceOf(PersistenceException.class);
    }
}
