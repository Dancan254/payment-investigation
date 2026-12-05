package com.atlasassist.voice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class DeepSeekSpeechClientTest {

    private MockRestServiceServer server;
    private DeepSeekSpeechClient speechClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        speechClient = new DeepSeekSpeechClient(
                builder, new DeepSeekSpeechProperties("test-key", "http://localhost:8080", "stella"));
    }

    @Test
    void transcribesWavThroughDeepSeekAsr() {
        server.expect(requestTo("http://localhost:8080/v1/tools/asr"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-key"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.MULTIPART_FORM_DATA))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("speech.wav")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("wav-audio")))
                .andRespond(withSuccess("{\"text\":\"yes\",\"duration_ms\":1000}", MediaType.APPLICATION_JSON));

        String transcript = speechClient.transcribe("wav-audio".getBytes());

        assertThat(transcript).isEqualTo("yes");
        server.verify();
    }

    @Test
    void synthesizesPcmThroughDeepSeekTts() {
        byte[] pcm = new byte[] {1, 2, 3};
        server.expect(requestTo("http://localhost:8080/v1/tools/tts"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-key"))
                .andExpect(content().json("{\"text\":\"Support case created\",\"voice_id\":\"stella\",\"format\":\"pcm\"}"))
                .andRespond(withSuccess().contentType(MediaType.valueOf("audio/pcm")).body(pcm));

        byte[] audio = speechClient.synthesize("Support case created");

        assertThat(audio).isEqualTo(pcm);
        server.verify();
    }
}
