package com.atlasassist.voice;

import com.atlasassist.shared.security.TenantId;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.voice.asterisk")
record AsteriskProperties(
        boolean enabled,
        @Min(1) @Max(65535) int port,
        @NotNull TenantId tenantId,
        @NotBlank String audioDirectory) {
}
