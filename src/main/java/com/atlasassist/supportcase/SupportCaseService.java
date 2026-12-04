package com.atlasassist.supportcase;

import com.atlasassist.investigation.CaseType;
import com.atlasassist.investigation.PaymentInvestigation;
import com.atlasassist.investigation.PaymentInvestigationRepository;
import com.atlasassist.shared.error.ResourceNotFoundException;
import com.atlasassist.shared.security.TenantId;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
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

    public SupportCaseCreationResult createCase(
            CreateSupportCaseRequest request, String idempotencyKey, TenantId tenantId) {
        String requestFingerprint = SupportCaseRequestFingerprint.from(request);
        SupportCase existingCase = supportCaseRepository
                .findByTenantIdAndIdempotencyKey(tenantId, idempotencyKey)
                .orElse(null);
        if (existingCase != null) {
            return replay(existingCase, requestFingerprint);
        }

        SupportCase supportCase;
        try {
            supportCase = transactions.execute(status -> {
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
                        idempotencyKey,
                        requestFingerprint,
                        caseType,
                        request.subject(),
                        request.description()));
            });
        } catch (DataIntegrityViolationException ex) {
            SupportCase concurrentCase = supportCaseRepository
                    .findByTenantIdAndIdempotencyKey(tenantId, idempotencyKey)
                    .orElseThrow(() -> ex);
            return replay(concurrentCase, requestFingerprint);
        }

        boolean notificationSent = notify(supportCase.getId());
        SupportCase notifiedCase = transactions.execute(status -> {
            SupportCase persistedCase = supportCaseRepository
                    .findByIdAndTenantId(supportCase.getId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Support case", supportCase.getId()));
            if (notificationSent) {
                persistedCase.markNotificationSent();
            } else {
                persistedCase.markNotificationFailed();
            }
            return persistedCase;
        });
        return new SupportCaseCreationResult(SupportCaseResponse.from(notifiedCase), true);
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

    private SupportCaseCreationResult replay(SupportCase supportCase, String requestFingerprint) {
        if (!supportCase.getRequestFingerprint().equals(requestFingerprint)) {
            throw new IdempotencyConflictException();
        }
        return new SupportCaseCreationResult(SupportCaseResponse.from(supportCase), false);
    }

    private boolean notify(UUID caseId) {
        try {
            caseNotifier.send(caseId);
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }
}
