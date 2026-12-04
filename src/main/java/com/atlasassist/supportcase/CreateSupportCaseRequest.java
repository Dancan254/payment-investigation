package com.atlasassist.supportcase;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateSupportCaseRequest(
        @NotNull UUID investigationId,
        @NotBlank @Size(max = 120) String subject,
        @NotBlank @Size(max = 2000) String description) {
}
