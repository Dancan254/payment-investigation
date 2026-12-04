package com.atlasassist.supportcase;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.atlasassist.BaseIntegrationTest;
import com.atlasassist.account.Account;
import com.atlasassist.account.AccountRepository;
import com.atlasassist.investigation.CaseType;
import com.atlasassist.investigation.PaymentInvestigation;
import com.atlasassist.investigation.PaymentInvestigationRepository;
import com.atlasassist.investigation.PaymentOutcome;
import com.atlasassist.shared.security.TenantId;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class SupportCaseRepositoryIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PaymentInvestigationRepository investigationRepository;

    @Autowired
    private SupportCaseRepository supportCaseRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void should_reject_a_case_linked_to_another_tenants_investigation() {
        Account account = accountRepository
                .findByAccountNumberAndTenantId("ACC-1001", TenantId.TENANT_A)
                .orElseThrow();
        PaymentInvestigation investigation = investigationRepository.save(new PaymentInvestigation(
                TenantId.TENANT_A,
                account,
                "PAY-REVERSED",
                PaymentOutcome.REVERSED,
                null));
        supportCaseRepository.save(new SupportCase(
                TenantId.TENANT_B,
                investigation.getId(),
                "cross-tenant-test-key",
                "0".repeat(64),
                CaseType.REVIEW,
                "Payment help",
                "Investigate this payment"));

        assertThatThrownBy(() -> entityManager.flush())
                .isInstanceOf(PersistenceException.class);
    }
}
