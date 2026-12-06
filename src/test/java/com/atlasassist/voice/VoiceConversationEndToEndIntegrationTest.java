package com.atlasassist.voice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.atlasassist.IntegrationTestContainers;
import com.atlasassist.supportcase.NotificationStatus;
import com.atlasassist.supportcase.SupportCaseResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureRestTestClient
@Import(IntegrationTestContainers.class)
class VoiceConversationEndToEndIntegrationTest {

    @Autowired
    private RestTestClient restTestClient;

    @MockitoBean
    private VoiceAssistant voiceAssistant;

    @Test
    void investigatesAndCreatesPersistedCaseThroughRealHttpApi() {
        when(voiceAssistant.respond(anyString(), anyString(), any())).thenAnswer(invocation -> {
            PaymentInvestigationTools tools = invocation.getArgument(2);
            tools.investigatePayment("ACC-1001", "PAY-APPLIED-NO-TOKEN");
            return "Model wording is ignored for verified results";
        });
        VoiceConversationResponse investigation = restTestClient.post()
                .uri("/api/voice/conversations/call-e2e/messages")
                .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token")
                .body(new VoiceMessageRequest("Investigate ACC-1001 PAY-APPLIED-NO-TOKEN"))
                .exchange()
                .expectStatus().isOk()
                .expectBody(VoiceConversationResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(investigation).isNotNull();
        assertThat(investigation.stage()).isEqualTo(VoiceConversationStage.AWAITING_CASE_CONFIRMATION);
        assertThat(investigation.investigationId()).isNotNull();

        VoiceConversationResponse creation = restTestClient.post()
                .uri("/api/voice/conversations/call-e2e/messages")
                .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token")
                .body(new VoiceMessageRequest("yes"))
                .exchange()
                .expectStatus().isOk()
                .expectBody(VoiceConversationResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(creation).isNotNull();
        assertThat(creation.stage()).isEqualTo(VoiceConversationStage.CASE_CREATED);
        assertThat(creation.caseId()).isNotNull();

        SupportCaseResponse persisted = restTestClient.get()
                .uri("/api/support-cases/{caseId}", creation.caseId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token")
                .exchange()
                .expectStatus().isOk()
                .expectBody(SupportCaseResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(persisted).isNotNull();
        assertThat(persisted.investigationId()).isEqualTo(investigation.investigationId());
        assertThat(persisted.notificationStatus()).isEqualTo(NotificationStatus.SENT);
    }
}
