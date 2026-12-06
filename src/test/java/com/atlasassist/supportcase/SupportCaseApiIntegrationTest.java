package com.atlasassist.supportcase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.atlasassist.BaseIntegrationTest;
import com.atlasassist.account.Account;
import com.atlasassist.account.AccountRepository;
import com.atlasassist.investigation.CaseType;
import com.atlasassist.investigation.PaymentInvestigation;
import com.atlasassist.investigation.PaymentInvestigationRepository;
import com.atlasassist.investigation.PaymentOutcome;
import com.atlasassist.shared.security.TenantId;
import tools.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

class SupportCaseApiIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PaymentInvestigationRepository investigationRepository;

    @Autowired
    private SupportCaseRepository supportCaseRepository;

    @Autowired
    private SupportCaseService supportCaseService;

    @MockitoBean
    private CaseNotifier caseNotifier;

    @BeforeEach
    void deleteSupportCases() {
        supportCaseRepository.deleteAll();
    }

    @ParameterizedTest
    @MethodSource("eligibleInvestigations")
    void should_create_the_correct_case_type_for_each_eligible_investigation(
            PaymentOutcome outcome, String paymentToken, CaseType expectedCaseType) throws Exception {
        PaymentInvestigation investigation = investigation(TenantId.TENANT_A, outcome, paymentToken);

        String response = createCase("test-tenant-a-token", investigation.getId(), "Payment help", "Investigate this payment")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.caseId").isNotEmpty())
                .andExpect(jsonPath("$.investigationId").value(investigation.getId().toString()))
                .andExpect(jsonPath("$.caseType").value(expectedCaseType.name()))
                .andExpect(jsonPath("$.subject").value("Payment help"))
                .andExpect(jsonPath("$.description").value("Investigate this payment"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.notificationStatus").value("SENT"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        UUID caseId = UUID.fromString(objectMapper.readTree(response).get("caseId").asString());
        verify(caseNotifier).send(caseId);
        assertThat(supportCaseRepository.findById(caseId)).hasValueSatisfying(supportCase -> {
            assertThat(supportCase.getTenantId()).isEqualTo(TenantId.TENANT_A);
            assertThat(supportCase.getInvestigationId()).isEqualTo(investigation.getId());
            assertThat(supportCase.getCaseType()).isEqualTo(expectedCaseType);
            assertThat(supportCase.getNotificationStatus()).isEqualTo(NotificationStatus.SENT);
        });
    }

    static Stream<Arguments> eligibleInvestigations() {
        return Stream.of(
                Arguments.of(PaymentOutcome.APPLIED, null, CaseType.REVIEW),
                Arguments.of(PaymentOutcome.REVERSED, null, CaseType.REVIEW),
                Arguments.of(PaymentOutcome.NOT_FOUND, null, CaseType.MISSING_PAYMENT));
    }

    @ParameterizedTest
    @MethodSource("ineligibleInvestigations")
    void should_reject_ineligible_investigations_without_creating_or_notifying(
            PaymentOutcome outcome, String paymentToken) throws Exception {
        PaymentInvestigation investigation = investigation(TenantId.TENANT_A, outcome, paymentToken);

        createCase("test-tenant-a-token", investigation.getId(), "Payment help", "Investigate this payment")
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Case Not Eligible"))
                .andExpect(jsonPath("$.detail").value(
                        "Investigation is not eligible for a support case: " + investigation.getId()));

        assertThat(supportCaseRepository.count()).isZero();
        verify(caseNotifier, never()).send(any());
    }

    static Stream<Arguments> ineligibleInvestigations() {
        return Stream.of(
                Arguments.of(PaymentOutcome.APPLIED, "mock-payment-token"),
                Arguments.of(PaymentOutcome.PENDING, null));
    }

    @Test
    void should_commit_the_case_before_notification_and_then_mark_it_sent() throws Exception {
        PaymentInvestigation investigation = investigation(TenantId.TENANT_A, PaymentOutcome.REVERSED, null);
        doAnswer(invocation -> {
            UUID caseId = invocation.getArgument(0);
            assertThat(supportCaseRepository.findById(caseId)).hasValueSatisfying(supportCase ->
                    assertThat(supportCase.getNotificationStatus()).isEqualTo(NotificationStatus.PENDING));
            return null;
        }).when(caseNotifier).send(any(UUID.class));

        String response = createCase("test-tenant-a-token", investigation.getId(), "Payment help", "Investigate this payment")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationStatus").value("SENT"))
                .andReturn().getResponse().getContentAsString();

        UUID caseId = UUID.fromString(objectMapper.readTree(response).get("caseId").asString());
        assertThat(supportCaseRepository.findById(caseId)).hasValueSatisfying(supportCase ->
                assertThat(supportCase.getNotificationStatus()).isEqualTo(NotificationStatus.SENT));
    }

    @Test
    void should_hide_an_investigation_belonging_to_another_tenant() throws Exception {
        PaymentInvestigation investigation = investigation(TenantId.TENANT_A, PaymentOutcome.REVERSED, null);

        createCase("test-tenant-b-token", investigation.getId(), "Payment help", "Investigate this payment")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(
                        "Payment investigation not found: " + investigation.getId()));

        assertThat(supportCaseRepository.count()).isZero();
        verify(caseNotifier, never()).send(any());
    }

    @Test
    void should_return_404_for_a_nonexistent_investigation() throws Exception {
        UUID investigationId = UUID.randomUUID();

        createCase("test-tenant-a-token", investigationId, "Payment help", "Investigate this payment")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Payment investigation not found: " + investigationId));

        assertThat(supportCaseRepository.count()).isZero();
        verify(caseNotifier, never()).send(any());
    }

    @Test
    void should_retrieve_only_the_authenticated_tenants_case() throws Exception {
        PaymentInvestigation investigation = investigation(TenantId.TENANT_A, PaymentOutcome.REVERSED, null);
        UUID caseId = createdCaseId("test-tenant-a-token", investigation);

        mockMvc.perform(get("/api/support-cases/{caseId}", caseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caseId").value(caseId.toString()))
                .andExpect(jsonPath("$.investigationId").value(investigation.getId().toString()));

        mockMvc.perform(get("/api/support-cases/{caseId}", caseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-b-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Support case not found: " + caseId));

        UUID missingCaseId = UUID.randomUUID();
        mockMvc.perform(get("/api/support-cases/{caseId}", missingCaseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Support case not found: " + missingCaseId));
    }

    @Test
    void should_paginate_only_the_authenticated_tenants_cases_in_stable_order() throws Exception {
        PaymentInvestigation tenantAInvestigation =
                investigation(TenantId.TENANT_A, PaymentOutcome.REVERSED, null);
        UUID first = createdCaseId("test-tenant-a-token", tenantAInvestigation);
        Thread.sleep(20);
        UUID second = createdCaseId("test-tenant-a-token", tenantAInvestigation);
        Thread.sleep(20);
        UUID third = createdCaseId("test-tenant-a-token", tenantAInvestigation);
        PaymentInvestigation tenantBInvestigation =
                investigation(TenantId.TENANT_B, PaymentOutcome.REVERSED, null);
        UUID tenantBCase = createdCaseId("test-tenant-b-token", tenantBInvestigation);

        mockMvc.perform(get("/api/support-cases?page=0&size=2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].caseId").value(third.toString()))
                .andExpect(jsonPath("$.content[1].caseId").value(second.toString()));

        mockMvc.perform(get("/api/support-cases?page=1&size=2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].caseId").value(first.toString()));

        mockMvc.perform(get("/api/support-cases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-b-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].caseId").value(tenantBCase.toString()));
    }

    @Test
    void should_reject_an_invalid_case_request() throws Exception {
        mockMvc.perform(post("/api/support-cases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "investigationId": null,
                                  "subject": " ",
                                  "description": " "
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Invalid Request"))
                .andExpect(jsonPath("$.errors").isArray());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/support-cases?page=-1&size=20",
            "/api/support-cases?page=0&size=0",
            "/api/support-cases?page=0&size=101"
    })
    void should_reject_invalid_pagination(String path) throws Exception {
        mockMvc.perform(get(path)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Invalid Request"));
    }

    @Test
    void should_require_authentication() throws Exception {
        mockMvc.perform(get("/api/support-cases"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void should_return_the_existing_case_on_replay_without_creating_or_notifying_again() throws Exception {
        PaymentInvestigation investigation = investigation(TenantId.TENANT_A, PaymentOutcome.REVERSED, null);
        String idempotencyKey = "replay-" + UUID.randomUUID();
        String response = createCase(
                "test-tenant-a-token", investigation.getId(), "Payment help", "Investigate this payment", idempotencyKey)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID caseId = UUID.fromString(objectMapper.readTree(response).get("caseId").asString());

        createCase("test-tenant-a-token", investigation.getId(), "Payment help", "Investigate this payment", idempotencyKey)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caseId").value(caseId.toString()))
                .andExpect(jsonPath("$.notificationStatus").value("SENT"));

        assertThat(supportCaseRepository.count()).isOne();
        verify(caseNotifier, times(1)).send(caseId);
    }

    @Test
    void should_reject_the_same_key_with_a_different_request_before_new_business_work() throws Exception {
        PaymentInvestigation investigation = investigation(TenantId.TENANT_A, PaymentOutcome.REVERSED, null);
        String idempotencyKey = "changed-request-" + UUID.randomUUID();
        createCase("test-tenant-a-token", investigation.getId(), "Payment help", "Investigate this payment", idempotencyKey)
                .andExpect(status().isCreated());

        createCase("test-tenant-a-token", UUID.randomUUID(), "Payment help", "Investigate this payment", idempotencyKey)
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Idempotency Conflict"))
                .andExpect(jsonPath("$.detail").value(
                        "Idempotency key was already used with a different request"));

        assertThat(supportCaseRepository.count()).isOne();
        verify(caseNotifier, times(1)).send(any(UUID.class));
    }

    @Test
    void should_allow_the_same_key_for_different_tenants() throws Exception {
        PaymentInvestigation tenantAInvestigation = investigation(TenantId.TENANT_A, PaymentOutcome.REVERSED, null);
        PaymentInvestigation tenantBInvestigation = investigation(TenantId.TENANT_B, PaymentOutcome.REVERSED, null);
        String idempotencyKey = "shared-key-" + UUID.randomUUID();

        createCase("test-tenant-a-token", tenantAInvestigation.getId(),
                "Payment help", "Investigate this payment", idempotencyKey)
                .andExpect(status().isCreated());
        createCase("test-tenant-b-token", tenantBInvestigation.getId(),
                "Payment help", "Investigate this payment", idempotencyKey)
                .andExpect(status().isCreated());

        assertThat(supportCaseRepository.count()).isEqualTo(2);
        verify(caseNotifier, times(2)).send(any(UUID.class));
    }

    @Test
    void should_require_a_non_blank_idempotency_key() throws Exception {
        PaymentInvestigation investigation = investigation(TenantId.TENANT_A, PaymentOutcome.REVERSED, null);
        String requestBody = """
                {
                  "investigationId": "%s",
                  "subject": "Payment help",
                  "description": "Investigate this payment"
                }
                """.formatted(investigation.getId());

        mockMvc.perform(post("/api/support-cases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/support-cases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token")
                        .header("Idempotency-Key", " ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        assertThat(supportCaseRepository.count()).isZero();
        verify(caseNotifier, never()).send(any());
    }

    @Test
    void should_preserve_a_failed_notification_case_and_replay_without_notifying_again() throws Exception {
        PaymentInvestigation investigation = investigation(TenantId.TENANT_A, PaymentOutcome.REVERSED, null);
        String idempotencyKey = "failed-notification-" + UUID.randomUUID();
        doThrow(new IllegalStateException("Notification unavailable"))
                .when(caseNotifier).send(any(UUID.class));

        String response = createCase(
                "test-tenant-a-token", investigation.getId(), "Payment help", "Investigate this payment", idempotencyKey)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationStatus").value("FAILED"))
                .andReturn().getResponse().getContentAsString();
        UUID caseId = UUID.fromString(objectMapper.readTree(response).get("caseId").asString());

        mockMvc.perform(get("/api/support-cases/{caseId}", caseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationStatus").value("FAILED"));
        createCase("test-tenant-a-token", investigation.getId(), "Payment help", "Investigate this payment", idempotencyKey)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caseId").value(caseId.toString()))
                .andExpect(jsonPath("$.notificationStatus").value("FAILED"));

        assertThat(supportCaseRepository.count()).isOne();
        verify(caseNotifier, times(1)).send(caseId);
    }

    @Test
    void should_create_exactly_one_case_for_concurrent_same_key_requests() throws Exception {
        PaymentInvestigation investigation = investigation(TenantId.TENANT_A, PaymentOutcome.REVERSED, null);
        CreateSupportCaseRequest request = new CreateSupportCaseRequest(
                investigation.getId(), "Payment help", "Investigate this payment");
        String idempotencyKey = "concurrent-" + UUID.randomUUID();
        int callers = 8;
        ExecutorService executor = Executors.newFixedThreadPool(callers);
        CountDownLatch ready = new CountDownLatch(callers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<SupportCaseCreationResult>> futures = new ArrayList<>();

        try {
            for (int index = 0; index < callers; index++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return supportCaseService.createCase(request, idempotencyKey, TenantId.TENANT_A);
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<SupportCaseCreationResult> results = new ArrayList<>();
            for (Future<SupportCaseCreationResult> future : futures) {
                results.add(future.get(20, TimeUnit.SECONDS));
            }

            UUID caseId = results.get(0).response().caseId();
            assertThat(results).allSatisfy(result ->
                    assertThat(result.response().caseId()).isEqualTo(caseId));
            assertThat(results.stream().filter(SupportCaseCreationResult::created).count()).isOne();
            assertThat(supportCaseRepository.count()).isOne();
            verify(caseNotifier, times(1)).send(caseId);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private PaymentInvestigation investigation(
            TenantId tenantId, PaymentOutcome outcome, String paymentToken) {
        String accountNumber = tenantId == TenantId.TENANT_A ? "ACC-1001" : "ACC-2001";
        Account account = accountRepository
                .findByAccountNumberAndTenantId(accountNumber, tenantId)
                .orElseThrow();
        return investigationRepository.save(new PaymentInvestigation(
                tenantId,
                account,
                "PAY-" + UUID.randomUUID(),
                outcome,
                paymentToken));
    }

    private UUID createdCaseId(String token, PaymentInvestigation investigation) throws Exception {
        String response = createCase(token, investigation.getId(), "Payment help", "Investigate this payment")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(objectMapper.readTree(response).get("caseId").asString());
    }

    private ResultActions createCase(
            String token, UUID investigationId, String subject, String description) throws Exception {
        return createCase(token, investigationId, subject, description, UUID.randomUUID().toString());
    }

    private ResultActions createCase(
            String token, UUID investigationId, String subject, String description, String idempotencyKey)
            throws Exception {
        return mockMvc.perform(post("/api/support-cases")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "investigationId": "%s",
                          "subject": "%s",
                          "description": "%s"
                        }
                        """.formatted(investigationId, subject, description)));
    }
}
