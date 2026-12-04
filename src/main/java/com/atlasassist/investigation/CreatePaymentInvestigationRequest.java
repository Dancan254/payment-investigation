package com.atlasassist.investigation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreatePaymentInvestigationRequest(
        @NotBlank @Size(min = 3, max = 32) String accountNumber,
        @NotBlank @Size(min = 3, max = 64) String paymentReference) {
}
