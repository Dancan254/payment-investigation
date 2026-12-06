package com.atlasassist.voice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.atlasassist.IntegrationTestContainers;
import com.atlasassist.supportcase.NotificationStatus;
import com.atlasassist.supportcase.SupportCaseResponse;
import java.io.IOException;
import java.net.ServerSocket;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@AutoConfigureTestRestTemplate
@Import(IntegrationTestContainers.class)
class VoiceConversationEndToEndIntegrationTest {

    private static final int PORT = availablePort();

    @DynamicPropertySource
    static void voiceBackendProperties(DynamicPropertyRegistry registry) {
        registry.add("server.port", () -> PORT);
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @MockitoBean
    private VoiceAssistant voiceAssistant;

    @Test
    void investigatesAndCreatesPersistedCaseThroughRealHttpApi() {
        when(voiceAssistant.respond(anyString(), anyString(), any())).thenAnswer(invocation -> {
            PaymentInvestigationTools tools = invocation.getArgument(2);
            tools.investigatePayment("ACC-1001", "PAY-APPLIED-NO-TOKEN");
            return "Model wording is ignored for verified results";
        });
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("test-tenant-a-token");

        ResponseEntity<VoiceConversationResponse> investigation = restTemplate.exchange(
                "/api/voice/conversations/call-e2e/messages",
                HttpMethod.POST,
                new HttpEntity<>(new VoiceMessageRequest("Investigate ACC-1001 PAY-APPLIED-NO-TOKEN"), headers),
                VoiceConversationResponse.class);

        assertThat(investigation.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(investigation.getBody()).isNotNull();
        assertThat(investigation.getBody().stage()).isEqualTo(VoiceConversationStage.AWAITING_CASE_CONFIRMATION);
        assertThat(investigation.getBody().investigationId()).isNotNull();

        ResponseEntity<VoiceConversationResponse> creation = restTemplate.exchange(
                "/api/voice/conversations/call-e2e/messages",
                HttpMethod.POST,
                new HttpEntity<>(new VoiceMessageRequest("yes"), headers),
                VoiceConversationResponse.class);

        assertThat(creation.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(creation.getBody()).isNotNull();
        assertThat(creation.getBody().stage()).isEqualTo(VoiceConversationStage.CASE_CREATED);
        assertThat(creation.getBody().caseId()).isNotNull();

        ResponseEntity<SupportCaseResponse> persisted = restTemplate.exchange(
                "/api/support-cases/{caseId}",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                SupportCaseResponse.class,
                creation.getBody().caseId());
        assertThat(persisted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(persisted.getBody()).isNotNull();
        assertThat(persisted.getBody().investigationId()).isEqualTo(investigation.getBody().investigationId());
        assertThat(persisted.getBody().notificationStatus()).isEqualTo(NotificationStatus.SENT);
    }

    private static int availablePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException ex) {
            throw new IllegalStateException("No local port available for voice integration test", ex);
        }
    }
}
