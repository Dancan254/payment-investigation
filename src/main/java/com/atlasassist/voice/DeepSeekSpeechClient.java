package com.atlasassist.voice;

import java.util.Map;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Component
class DeepSeekSpeechClient {

    private final RestClient restClient;
    private final DeepSeekSpeechProperties properties;

    DeepSeekSpeechClient(RestClient.Builder restClientBuilder, DeepSeekSpeechProperties properties) {
        this.restClient = restClientBuilder.baseUrl(properties.baseUrl()).build();
        this.properties = properties;
    }

    String transcribe(byte[] wavAudio) {
        ByteArrayResource audio = new ByteArrayResource(wavAudio) {
            @Override
            public String getFilename() {
                return "speech.wav";
            }
        };
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", audio);
        Transcription transcription = restClient.post()
                .uri("/v1/tools/asr")
                .headers(headers -> headers.setBearerAuth(properties.apiKey()))
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(Transcription.class);
        return transcription == null ? "" : transcription.text();
    }

    byte[] synthesize(String text) {
        return restClient.post()
                .uri("/v1/tools/tts")
                .headers(headers -> headers.setBearerAuth(properties.apiKey()))
                .body(Map.of("text", text, "voice_id", properties.voiceId(), "format", "pcm"))
                .retrieve()
                .body(byte[].class);
    }

    private record Transcription(String text) {
    }
}
