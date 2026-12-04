package com.atlasassist.supportcase;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateSupportCaseRequest(
        @Schema(example = "00000000-0000-0000-0000-000000000010") @NotNull UUID investigationId,
        @Schema(example = "Payment needs review") @NotBlank @Size(max = 120) String subject,
        @Schema(example = "The payment was applied without a token.")
        @NotBlank @Size(max = 2000) String description) {
}
