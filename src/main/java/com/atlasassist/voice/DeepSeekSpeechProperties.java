package com.atlasassist.voice;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.voice.deepseek")
record DeepSeekSpeechProperties(@NotBlank String apiKey, @NotBlank String baseUrl, @NotBlank String voiceId) {
}
