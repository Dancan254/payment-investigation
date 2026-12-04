package com.atlasassist.shared.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.security")
public record SecurityProperties(@NotEmpty List<@Valid TenantProperties> tenants) {

    public record TenantProperties(@NotNull TenantId id, @NotBlank String token) {
    }
}
