package com.atlasassist.investigation;

import com.atlasassist.account.Account;
import com.atlasassist.account.AccountRepository;
import com.atlasassist.shared.error.ResourceNotFoundException;
import com.atlasassist.shared.security.TenantId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentInvestigationService {

    private final AccountRepository accountRepository;
    private final PaymentProvider paymentProvider;
    private final PaymentInvestigationRepository investigationRepository;

    public PaymentInvestigationService(
            AccountRepository accountRepository,
            PaymentProvider paymentProvider,
            PaymentInvestigationRepository investigationRepository) {
        this.accountRepository = accountRepository;
        this.paymentProvider = paymentProvider;
        this.investigationRepository = investigationRepository;
    }

    @Transactional
    public InvestigationResponse investigate(
            CreatePaymentInvestigationRequest request, TenantId tenantId) {
        Account account = accountRepository
                .findByAccountNumberAndTenantId(request.accountNumber(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Account", request.accountNumber()));

        ProviderResult providerResult = paymentProvider.lookup(
                tenantId, account.getAccountNumber(), request.paymentReference());
        PaymentInvestigation investigation = new PaymentInvestigation(
                tenantId,
                account,
                request.paymentReference(),
                providerResult.outcome(),
                providerResult.paymentToken());

        return InvestigationResponse.from(investigationRepository.save(investigation), account.getAccountNumber());
    }
}
