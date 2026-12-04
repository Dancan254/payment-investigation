package com.atlasassist.investigation;

import java.time.Instant;
import java.util.UUID;

public record InvestigationResponse(
        UUID investigationId,
        String accountNumber,
        String paymentReference,
        PaymentOutcome outcome,
        String paymentToken,
        String guidance,
        CaseType eligibleCaseType,
        Instant createdAt) {

    static InvestigationResponse from(PaymentInvestigation investigation, String accountNumber) {
        PaymentOutcome outcome = investigation.getOutcome();
        String paymentToken = investigation.getPaymentToken();
        return new InvestigationResponse(
                investigation.getId(),
                accountNumber,
                investigation.getPaymentReference(),
                outcome,
                paymentToken,
                outcome.guidance(paymentToken),
                outcome.eligibleCaseType(paymentToken),
                investigation.getCreatedAt());
    }
}
