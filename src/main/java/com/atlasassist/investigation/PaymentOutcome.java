package com.atlasassist.investigation;

public enum PaymentOutcome {
    APPLIED,
    PENDING,
    REVERSED,
    NOT_FOUND;

    public String guidance(String paymentToken) {
        return switch (this) {
            case APPLIED -> paymentToken == null
                    ? "Payment was applied without a token; a review is required."
                    : "Payment was applied successfully.";
            case PENDING -> "Payment is still pending; please wait before creating a support case.";
            case REVERSED -> "Payment was reversed; a review is required.";
            case NOT_FOUND -> "Payment was not found; a missing-payment case can be created.";
        };
    }

    public CaseType eligibleCaseType(String paymentToken) {
        return switch (this) {
            case APPLIED -> paymentToken == null ? CaseType.REVIEW : null;
            case PENDING -> null;
            case REVERSED -> CaseType.REVIEW;
            case NOT_FOUND -> CaseType.MISSING_PAYMENT;
        };
    }
}
