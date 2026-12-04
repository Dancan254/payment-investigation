package com.atlasassist.investigation;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreatePaymentInvestigationRequest(
        @Schema(example = "ACC-1001") @NotBlank @Size(min = 3, max = 32) String accountNumber,
        @Schema(example = "PAY-APPLIED-TOKEN") @NotBlank @Size(min = 3, max = 64) String paymentReference) {
}
