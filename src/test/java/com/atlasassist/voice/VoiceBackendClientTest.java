package com.atlasassist.voice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.atlasassist.investigation.CreatePaymentInvestigationRequest;
import com.atlasassist.investigation.InvestigationResponse;
import com.atlasassist.shared.security.SecurityProperties;
import com.atlasassist.shared.security.TenantId;
import com.atlasassist.supportcase.CreateSupportCaseRequest;
import com.atlasassist.supportcase.SupportCaseResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class VoiceBackendClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private MockRestServiceServer server;
    private VoiceBackendClient backendClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        SecurityProperties securityProperties = new SecurityProperties(List.of(
                new SecurityProperties.TenantProperties(TenantId.TENANT_A, "tenant-a-token"),
                new SecurityProperties.TenantProperties(TenantId.TENANT_B, "tenant-b-token")));
        backendClient = new VoiceBackendClient(
                builder, new VoiceProperties("http://localhost:8080"), securityProperties);
    }

    @Test
    void investigatesThroughAuthenticatedExistingApi() throws Exception {
        String responseBody = objectMapper.writeValueAsString(new InvestigationResponse(
                UUID.fromString("00000000-0000-0000-0000-000000000020"),
                "ACC-1001",
                "PAY-PENDING",
                com.atlasassist.investigation.PaymentOutcome.PENDING,
                null,
                "Payment is still pending; please wait before creating a support case.",
                null,
                Instant.parse("2026-01-01T00:00:00Z")));
        server.expect(requestTo("http://localhost:8080/api/payment-investigations"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tenant-a-token"))
                .andExpect(content().json(objectMapper.writeValueAsString(
                        new CreatePaymentInvestigationRequest("ACC-1001", "PAY-PENDING"))))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(responseBody));

        InvestigationResponse response = backendClient.investigate(TenantId.TENANT_A, "ACC-1001", "PAY-PENDING");

        assertThat(response.accountNumber()).isEqualTo("ACC-1001");
        server.verify();
    }

    @Test
    void createsCaseWithTenantTokenAndIdempotencyKey() throws Exception {
        UUID investigationId = UUID.fromString("00000000-0000-0000-0000-000000000020");
        UUID caseId = UUID.fromString("00000000-0000-0000-0000-000000000021");
        CreateSupportCaseRequest request = new CreateSupportCaseRequest(
                investigationId, "Voice payment review", "Payment needs review");
        String responseBody = objectMapper.writeValueAsString(new SupportCaseResponse(
                caseId,
                investigationId,
                com.atlasassist.investigation.CaseType.REVIEW,
                request.subject(),
                request.description(),
                com.atlasassist.supportcase.SupportCaseStatus.OPEN,
                com.atlasassist.supportcase.NotificationStatus.SENT,
                Instant.parse("2026-01-01T00:01:00Z")));
        server.expect(requestTo("http://localhost:8080/api/support-cases"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tenant-a-token"))
                .andExpect(header("Idempotency-Key", "voice-stable-key"))
                .andExpect(content().json(objectMapper.writeValueAsString(request)))
                .andRespond(withSuccess(responseBody, MediaType.APPLICATION_JSON));

        SupportCaseResponse response = backendClient.createCase(TenantId.TENANT_A, request, "voice-stable-key");

        assertThat(response.caseId()).isEqualTo(caseId);
        server.verify();
    }
}
