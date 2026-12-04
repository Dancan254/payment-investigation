package com.atlasassist.voice;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.voice")
record VoiceProperties(@NotBlank String backendBaseUrl) {
}
