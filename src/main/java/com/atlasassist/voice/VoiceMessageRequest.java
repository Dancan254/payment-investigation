package com.atlasassist.voice;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VoiceMessageRequest(
        @Schema(example = "Investigate payment PAY-APPLIED-NO-TOKEN for account ACC-1001")
        @NotBlank @Size(max = 2000) String message) {
}
