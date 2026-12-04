package com.atlasassist.voice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.atlasassist.investigation.CaseType;
import com.atlasassist.investigation.InvestigationResponse;
import com.atlasassist.investigation.PaymentOutcome;
import com.atlasassist.shared.security.TenantId;
import com.atlasassist.supportcase.CreateSupportCaseRequest;
import com.atlasassist.supportcase.NotificationStatus;
import com.atlasassist.supportcase.SupportCaseResponse;
import com.atlasassist.supportcase.SupportCaseStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

@ExtendWith(MockitoExtension.class)
class VoiceConversationServiceTest {

    private static final String ACCOUNT = "ACC-1001";
    private static final String REFERENCE = "PAY-APPLIED-NO-TOKEN";
    private static final String CONVERSATION_ID = "call-001";
    private static final UUID INVESTIGATION_ID = UUID.fromString("00000000-0000-0000-0000-000000000020");
    private static final UUID CASE_ID = UUID.fromString("00000000-0000-0000-0000-000000000021");

    @Mock
    private VoiceAssistant voiceAssistant;

    @Mock
    private VoiceBackendClient backendClient;

    private VoiceConversationService conversationService;

    @BeforeEach
    void setUp() {
        conversationService = new VoiceConversationService(
                voiceAssistant, backendClient, new ObjectMapper().findAndRegisterModules());
    }

    @Test
    void returnsModelPromptWhenMoreDetailsAreNeeded() {
        when(voiceAssistant.respond(anyString(), eq("hello"), any())).thenReturn("What is the account number?");

        VoiceConversationResponse response = conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "hello");

        assertThat(response.reply()).isEqualTo("What is the account number?");
        assertThat(response.stage()).isEqualTo(VoiceConversationStage.GATHERING_DETAILS);
        verify(backendClient, never()).createCase(any(), any(), anyString());
    }

    @Test
    void createsCaseOnlyAfterExplicitConfirmation() {
        InvestigationResponse investigation = eligibleInvestigation();
        SupportCaseResponse supportCase = supportCase();
        when(backendClient.investigate(TenantId.TENANT_A, ACCOUNT, REFERENCE)).thenReturn(investigation);
        when(backendClient.createCase(eq(TenantId.TENANT_A), any(), anyString())).thenReturn(supportCase);
        investigateThroughTool();

        VoiceConversationResponse offered = conversationService.handle(
                TenantId.TENANT_A, CONVERSATION_ID, "investigate " + ACCOUNT + " " + REFERENCE);
        VoiceConversationResponse unclear = conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "maybe");

        assertThat(offered.stage()).isEqualTo(VoiceConversationStage.AWAITING_CASE_CONFIRMATION);
        assertThat(offered.reply()).contains(investigation.guidance()).contains("yes or no");
        assertThat(unclear.stage()).isEqualTo(VoiceConversationStage.AWAITING_CASE_CONFIRMATION);
        verify(backendClient, never()).createCase(any(), any(), anyString());

        VoiceConversationResponse created = conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "yes");
        VoiceConversationResponse repeated = conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "yes");

        assertThat(created.stage()).isEqualTo(VoiceConversationStage.CASE_CREATED);
        assertThat(created.caseId()).isEqualTo(CASE_ID);
        assertThat(repeated.caseId()).isEqualTo(CASE_ID);
        verify(backendClient).createCase(eq(TenantId.TENANT_A), any(), anyString());
    }

    @Test
    void declinesCaseCreationWithoutCallingTheBackend() {
        when(backendClient.investigate(TenantId.TENANT_A, ACCOUNT, REFERENCE)).thenReturn(eligibleInvestigation());
        investigateThroughTool();
        conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "investigate");

        VoiceConversationResponse response = conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "no");

        assertThat(response.stage()).isEqualTo(VoiceConversationStage.GATHERING_DETAILS);
        assertThat(response.reply()).contains("No support case was created");
        verify(backendClient, never()).createCase(any(), any(), anyString());
    }

    @Test
    void usesSameIdempotencyKeyWhenCreationIsRetried() {
        when(backendClient.investigate(TenantId.TENANT_A, ACCOUNT, REFERENCE)).thenReturn(eligibleInvestigation());
        when(backendClient.createCase(eq(TenantId.TENANT_A), any(), anyString()))
                .thenThrow(new ResourceAccessException("timeout"))
                .thenReturn(supportCase());
        investigateThroughTool();
        conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "investigate");

        VoiceConversationResponse failed = conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "yes");
        VoiceConversationResponse retried = conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "yes");

        assertThat(failed.stage()).isEqualTo(VoiceConversationStage.AWAITING_CASE_CONFIRMATION);
        assertThat(retried.caseId()).isEqualTo(CASE_ID);
        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
        verify(backendClient, org.mockito.Mockito.times(2))
                .createCase(eq(TenantId.TENANT_A), any(), keys.capture());
        assertThat(keys.getAllValues().get(0)).isEqualTo(keys.getAllValues().get(1));
        assertThat(keys.getValue()).startsWith("voice-").hasSize(70);
    }

    @Test
    void returnsTokenAndDoesNotOfferCaseForIneligibleInvestigation() {
        InvestigationResponse investigation = new InvestigationResponse(
                INVESTIGATION_ID,
                ACCOUNT,
                "PAY-APPLIED-TOKEN",
                PaymentOutcome.APPLIED,
                "demo-token",
                "Payment was applied successfully.",
                null,
                Instant.parse("2026-01-01T00:00:00Z"));
        when(backendClient.investigate(TenantId.TENANT_A, ACCOUNT, REFERENCE)).thenReturn(investigation);
        investigateThroughTool();

        VoiceConversationResponse response = conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "investigate");

        assertThat(response.stage()).isEqualTo(VoiceConversationStage.GATHERING_DETAILS);
        assertThat(response.reply()).contains("demo-token").doesNotContain("Would you like");
        verify(backendClient, never()).createCase(any(), any(), anyString());
    }

    @Test
    void providerFailureDoesNotBecomeAMissingPaymentOrCaseOffer() {
        when(backendClient.investigate(TenantId.TENANT_A, ACCOUNT, REFERENCE))
                .thenThrow(new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE));
        investigateThroughTool();

        VoiceConversationResponse response = conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "investigate");

        assertThat(response.stage()).isEqualTo(VoiceConversationStage.GATHERING_DETAILS);
        assertThat(response.reply()).contains("provider is temporarily unavailable");
        verify(backendClient, never()).createCase(any(), any(), anyString());
    }

    @Test
    void modelFailureReturnsSafeRetryMessage() {
        when(voiceAssistant.respond(anyString(), anyString(), any())).thenThrow(new RuntimeException("model down"));

        VoiceConversationResponse response = conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "hello");

        assertThat(response.reply()).isEqualTo("The AI assistant is temporarily unavailable. Please try again.");
        assertThat(response.stage()).isEqualTo(VoiceConversationStage.GATHERING_DETAILS);
    }

    @Test
    void sameConversationIdHasIndependentTenantState() {
        when(backendClient.investigate(TenantId.TENANT_A, ACCOUNT, REFERENCE)).thenReturn(eligibleInvestigation());
        investigateThroughTool();
        conversationService.handle(TenantId.TENANT_A, CONVERSATION_ID, "investigate");
        when(voiceAssistant.respond(anyString(), eq("yes"), any())).thenReturn("What is the payment reference?");

        VoiceConversationResponse tenantB = conversationService.handle(TenantId.TENANT_B, CONVERSATION_ID, "yes");

        assertThat(tenantB.stage()).isEqualTo(VoiceConversationStage.GATHERING_DETAILS);
        verify(voiceAssistant).respond(eq("TENANT_B:" + CONVERSATION_ID), eq("yes"), any());
        verify(backendClient, never()).createCase(any(), any(), anyString());
    }

    private void investigateThroughTool() {
        when(voiceAssistant.respond(anyString(), anyString(), any())).thenAnswer(invocation -> {
            PaymentInvestigationTools tools = invocation.getArgument(2);
            tools.investigatePayment(ACCOUNT, REFERENCE);
            return "Unverified model wording is ignored";
        });
    }

    private static InvestigationResponse eligibleInvestigation() {
        return new InvestigationResponse(
                INVESTIGATION_ID,
                ACCOUNT,
                REFERENCE,
                PaymentOutcome.APPLIED,
                null,
                "Payment was applied without a token; a review is required.",
                CaseType.REVIEW,
                Instant.parse("2026-01-01T00:00:00Z"));
    }

    private static SupportCaseResponse supportCase() {
        return new SupportCaseResponse(
                CASE_ID,
                INVESTIGATION_ID,
                CaseType.REVIEW,
                "Voice payment review",
                "Payment needs review",
                SupportCaseStatus.OPEN,
                NotificationStatus.SENT,
                Instant.parse("2026-01-01T00:01:00Z"));
    }
}
