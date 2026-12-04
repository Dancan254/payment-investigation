package com.atlasassist.supportcase;

import com.atlasassist.investigation.CaseType;
import com.atlasassist.investigation.PaymentInvestigation;
import com.atlasassist.investigation.PaymentInvestigationRepository;
import com.atlasassist.shared.error.ResourceNotFoundException;
import com.atlasassist.shared.security.TenantId;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SupportCaseService {

    private static final Sort CASE_ORDER = Sort.by(Sort.Direction.DESC, "createdAt")
            .and(Sort.by(Sort.Direction.DESC, "id"));

    private final PaymentInvestigationRepository investigationRepository;
    private final SupportCaseRepository supportCaseRepository;
    private final CaseNotifier caseNotifier;
    private final TransactionTemplate transactions;

    public SupportCaseService(
            PaymentInvestigationRepository investigationRepository,
            SupportCaseRepository supportCaseRepository,
            CaseNotifier caseNotifier,
            PlatformTransactionManager transactionManager) {
        this.investigationRepository = investigationRepository;
        this.supportCaseRepository = supportCaseRepository;
        this.caseNotifier = caseNotifier;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public SupportCaseResponse createCase(CreateSupportCaseRequest request, TenantId tenantId) {
        SupportCase supportCase = transactions.execute(status -> {
            PaymentInvestigation investigation = investigationRepository
                    .findByIdAndTenantId(request.investigationId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Payment investigation", request.investigationId()));
            CaseType caseType = investigation.getOutcome()
                    .eligibleCaseType(investigation.getPaymentToken());
            if (caseType == null) {
                throw new SupportCaseNotEligibleException(investigation.getId());
            }
            return supportCaseRepository.save(new SupportCase(
                    tenantId,
                    investigation.getId(),
                    caseType,
                    request.subject(),
                    request.description()));
        });

        caseNotifier.send(supportCase.getId());
        SupportCase notifiedCase = transactions.execute(status -> {
            SupportCase persistedCase = supportCaseRepository
                    .findByIdAndTenantId(supportCase.getId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Support case", supportCase.getId()));
            persistedCase.markNotificationSent();
            return persistedCase;
        });
        return SupportCaseResponse.from(notifiedCase);
    }

    @Transactional(readOnly = true)
    public SupportCaseResponse getCase(UUID caseId, TenantId tenantId) {
        return supportCaseRepository.findByIdAndTenantId(caseId, tenantId)
                .map(SupportCaseResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Support case", caseId));
    }

    @Transactional(readOnly = true)
    public PageResponse<SupportCaseResponse> listCases(int page, int size, TenantId tenantId) {
        Page<SupportCaseResponse> cases = supportCaseRepository
                .findByTenantId(tenantId, PageRequest.of(page, size, CASE_ORDER))
                .map(SupportCaseResponse::from);
        return PageResponse.from(cases);
    }
}
