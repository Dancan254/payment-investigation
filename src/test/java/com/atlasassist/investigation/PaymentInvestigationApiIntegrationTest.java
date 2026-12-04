package com.atlasassist.investigation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.atlasassist.BaseIntegrationTest;
import com.atlasassist.shared.security.TenantId;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

class PaymentInvestigationApiIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentInvestigationRepository investigationRepository;

    @ParameterizedTest
    @MethodSource("paymentRules")
    void should_create_and_persist_an_investigation_for_each_provider_result(
            String paymentReference,
            PaymentOutcome expectedOutcome,
            String expectedPaymentToken,
            CaseType expectedEligibleCaseType) throws Exception {
        String response = investigate("test-tenant-a-token", "ACC-1001", paymentReference)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.investigationId").isNotEmpty())
                .andExpect(jsonPath("$.accountNumber").value("ACC-1001"))
                .andExpect(jsonPath("$.paymentReference").value(paymentReference))
                .andExpect(jsonPath("$.outcome").value(expectedOutcome.name()))
                .andExpect(jsonPath("$.paymentToken").value(is(expectedPaymentToken)))
                .andExpect(jsonPath("$.guidance").isNotEmpty())
                .andExpect(jsonPath("$.eligibleCaseType").value(is(
                        expectedEligibleCaseType == null ? null : expectedEligibleCaseType.name())))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        UUID investigationId = UUID.fromString(objectMapper.readTree(response).get("investigationId").asText());
        assertThat(investigationRepository.findById(investigationId)).hasValueSatisfying(investigation -> {
            assertThat(investigation.getTenantId()).isEqualTo(TenantId.TENANT_A);
            assertThat(investigation.getAccountId()).isNotNull();
            assertThat(investigation.getPaymentReference()).isEqualTo(paymentReference);
            assertThat(investigation.getOutcome()).isEqualTo(expectedOutcome);
            assertThat(investigation.getPaymentToken()).isEqualTo(expectedPaymentToken);
            assertThat(investigation.getCreatedAt()).isNotNull();
        });
    }

    static Stream<Arguments> paymentRules() {
        return Stream.of(
                Arguments.of("PAY-APPLIED-TOKEN", PaymentOutcome.APPLIED, "mock-payment-token", null),
                Arguments.of("PAY-APPLIED-NO-TOKEN", PaymentOutcome.APPLIED, null, CaseType.REVIEW),
                Arguments.of("PAY-PENDING", PaymentOutcome.PENDING, null, null),
                Arguments.of("PAY-REVERSED", PaymentOutcome.REVERSED, null, CaseType.REVIEW),
                Arguments.of("PAY-NOT-FOUND", PaymentOutcome.NOT_FOUND, null, CaseType.MISSING_PAYMENT));
    }

    @Test
    void should_create_an_investigation_for_tenant_bs_own_account() throws Exception {
        String response = investigate("test-tenant-b-token", "ACC-2001", "PAY-REVERSED")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountNumber").value("ACC-2001"))
                .andReturn().getResponse().getContentAsString();

        UUID investigationId = UUID.fromString(objectMapper.readTree(response).get("investigationId").asText());
        assertThat(investigationRepository.findById(investigationId)).hasValueSatisfying(investigation -> {
            assertThat(investigation.getTenantId()).isEqualTo(TenantId.TENANT_B);
            assertThat(investigation.getAccountId()).isNotNull();
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"ACC-1001", "ACC-9999"})
    void should_hide_accounts_that_are_cross_tenant_or_nonexistent(String accountNumber) throws Exception {
        long investigationCount = investigationRepository.count();

        investigate("test-tenant-b-token", accountNumber, "PAY-APPLIED-TOKEN")
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.detail").value("Account not found: " + accountNumber));

        assertThat(investigationRepository.count()).isEqualTo(investigationCount);
    }

    @Test
    void should_return_503_and_persist_nothing_when_the_provider_is_unavailable() throws Exception {
        long investigationCount = investigationRepository.count();

        investigate("test-tenant-a-token", "ACC-1001", "PAY-PROVIDER-DOWN")
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.title").value("Payment Provider Unavailable"))
                .andExpect(jsonPath("$.detail").value("Payment provider is temporarily unavailable"));

        assertThat(investigationRepository.count()).isEqualTo(investigationCount);
    }

    @Test
    void should_reject_blank_request_fields() throws Exception {
        investigate("test-tenant-a-token", " ", " ")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Invalid Request"))
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void should_require_authentication() throws Exception {
        mockMvc.perform(post("/api/payment-investigations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountNumber": "ACC-1001",
                                  "paymentReference": "PAY-APPLIED-TOKEN"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    private ResultActions investigate(String token, String accountNumber, String paymentReference)
            throws Exception {
        return mockMvc.perform(post("/api/payment-investigations")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "accountNumber": "%s",
                          "paymentReference": "%s"
                        }
                        """.formatted(accountNumber, paymentReference)));
    }
}
