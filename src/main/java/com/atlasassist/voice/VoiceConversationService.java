package com.atlasassist.voice;

import com.atlasassist.account.AccountService;
import com.atlasassist.investigation.CaseType;
import com.atlasassist.investigation.InvestigationResponse;
import com.atlasassist.investigation.PaymentInvestigationService;
import com.atlasassist.shared.error.BaseException;
import com.atlasassist.shared.security.TenantId;
import com.atlasassist.supportcase.CreateSupportCaseRequest;
import com.atlasassist.supportcase.SupportCaseService;
import com.atlasassist.supportcase.SupportCaseResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
class VoiceConversationService {

    private static final Logger log = LoggerFactory.getLogger(VoiceConversationService.class);
    private static final Set<String> CONFIRMATIONS = Set.of(
            "yes", "yes please", "confirm", "confirmed", "go ahead", "create it", "create the case");
    private static final Set<String> CANCELLATIONS = Set.of(
            "no", "no thanks", "cancel", "stop", "do not create it", "don't create it");

    private final VoiceAssistant voiceAssistant;
    private final AccountService accountService;
    private final PaymentInvestigationService investigationService;
    private final SupportCaseService supportCaseService;
    private final ObjectMapper objectMapper;
    private final Map<ConversationKey, Conversation> conversations = new ConcurrentHashMap<>();

    VoiceConversationService(
            VoiceAssistant voiceAssistant,
            AccountService accountService,
            PaymentInvestigationService investigationService,
            SupportCaseService supportCaseService,
            ObjectMapper objectMapper) {
        this.voiceAssistant = voiceAssistant;
        this.accountService = accountService;
        this.investigationService = investigationService;
        this.supportCaseService = supportCaseService;
        this.objectMapper = objectMapper;
    }

    VoiceConversationResponse handle(TenantId tenantId, String conversationId, String message) {
        ConversationKey key = new ConversationKey(tenantId, conversationId);
        Conversation conversation = conversations.computeIfAbsent(key, ignored -> new Conversation());
        synchronized (conversation) {
            if (conversation.createdCase != null) {
                return completedConversation(conversationId, conversation.createdCase);
            }
            if (conversation.pendingInvestigation != null) {
                return handleConfirmation(tenantId, conversationId, message, conversation);
            }
            return gatherInvestigation(tenantId, conversationId, message, conversation, key);
        }
    }

    private VoiceConversationResponse gatherInvestigation(
            TenantId tenantId,
            String conversationId,
            String message,
            Conversation conversation,
            ConversationKey key) {
        PaymentInvestigationTools tools = new PaymentInvestigationTools(
                accountService, investigationService, objectMapper, tenantId);
        String modelReply = null;
        RuntimeException modelFailure = null;
        try {
            modelReply = voiceAssistant.respond(key.asString(), message, tools);
        } catch (RuntimeException ex) {
            modelFailure = ex;
        }

        if (tools.failure() != null) {
            return response(conversationId, tools.failure(), VoiceConversationStage.GATHERING_DETAILS, null, null);
        }
        if (tools.investigation() != null) {
            return investigationResult(conversationId, tools.investigation(), conversation);
        }
        if (modelFailure != null) {
            log.warn("AI assistant is unavailable for tenant {}", tenantId);
            return response(
                    conversationId,
                    "The AI assistant is temporarily unavailable. Please try again.",
                    VoiceConversationStage.GATHERING_DETAILS,
                    null,
                    null);
        }
        if (modelReply == null || modelReply.isBlank()) {
            modelReply = "I did not catch that. Please provide the account number and payment reference.";
        }
        return response(conversationId, modelReply, VoiceConversationStage.GATHERING_DETAILS, null, null);
    }

    private VoiceConversationResponse investigationResult(
            String conversationId, InvestigationResponse investigation, Conversation conversation) {
        String reply = investigation.guidance();
        if (investigation.paymentToken() != null) {
            reply += " The payment token is " + investigation.paymentToken() + ".";
        }
        if (investigation.eligibleCaseType() == null) {
            return response(
                    conversationId,
                    reply + " No support case is eligible for this investigation.",
                    VoiceConversationStage.GATHERING_DETAILS,
                    investigation.investigationId(),
                    null);
        }

        conversation.pendingInvestigation = investigation;
        return response(
                conversationId,
                reply + " Would you like me to create a support case? Please say yes or no.",
                VoiceConversationStage.AWAITING_CASE_CONFIRMATION,
                investigation.investigationId(),
                null);
    }

    private VoiceConversationResponse handleConfirmation(
            TenantId tenantId, String conversationId, String message, Conversation conversation) {
        InvestigationResponse investigation = conversation.pendingInvestigation;
        String normalized = normalize(message);
        if (CANCELLATIONS.contains(normalized)) {
            conversation.pendingInvestigation = null;
            return response(
                    conversationId,
                    "No support case was created. You can provide another account number and payment reference.",
                    VoiceConversationStage.GATHERING_DETAILS,
                    null,
                    null);
        }
        if (!CONFIRMATIONS.contains(normalized)) {
            return response(
                    conversationId,
                    "Please say yes to create the support case, or no to cancel.",
                    VoiceConversationStage.AWAITING_CASE_CONFIRMATION,
                    investigation.investigationId(),
                    null);
        }

        try {
            SupportCaseResponse supportCase = supportCaseService.createCase(
                    caseRequest(investigation),
                    idempotencyKey(tenantId, conversationId, investigation),
                    tenantId).response();
            conversation.pendingInvestigation = null;
            conversation.createdCase = supportCase;
            return completedConversation(conversationId, supportCase);
        } catch (BaseException | DataAccessException ex) {
            return response(
                    conversationId,
                    "I could not create the support case. Say yes to retry, or no to cancel.",
                    VoiceConversationStage.AWAITING_CASE_CONFIRMATION,
                    investigation.investigationId(),
                    null);
        }
    }

    private VoiceConversationResponse completedConversation(String conversationId, SupportCaseResponse supportCase) {
        return response(
                conversationId,
                "Your support case has been created successfully. Case status is " + supportCase.status()
                        + ". Notification status is " + supportCase.notificationStatus() + ".",
                VoiceConversationStage.CASE_CREATED,
                supportCase.investigationId(),
                supportCase.caseId());
    }

    private static CreateSupportCaseRequest caseRequest(InvestigationResponse investigation) {
        String subject = investigation.eligibleCaseType() == CaseType.REVIEW
                ? "Voice payment review"
                : "Voice missing-payment investigation";
        String description = "Account " + investigation.accountNumber() + ", payment reference "
                + investigation.paymentReference() + ". " + investigation.guidance();
        return new CreateSupportCaseRequest(investigation.investigationId(), subject, description);
    }

    private static String idempotencyKey(
            TenantId tenantId, String conversationId, InvestigationResponse investigation) {
        String logicalOperation = tenantId + "\n" + conversationId + "\n" + investigation.investigationId();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(logicalOperation.getBytes(StandardCharsets.UTF_8));
            return "voice-" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }

    private static String normalize(String message) {
        String normalized = message.trim().toLowerCase(Locale.ROOT);
        while (normalized.endsWith(".") || normalized.endsWith("!")) {
            normalized = normalized.substring(0, normalized.length() - 1).trim();
        }
        return normalized;
    }

    private static VoiceConversationResponse response(
            String conversationId,
            String reply,
            VoiceConversationStage stage,
            UUID investigationId,
            UUID caseId) {
        return new VoiceConversationResponse(conversationId, reply, stage, investigationId, caseId);
    }

    private record ConversationKey(TenantId tenantId, String conversationId) {
        String asString() {
            return tenantId + ":" + conversationId;
        }
    }

    private static final class Conversation {
        private InvestigationResponse pendingInvestigation;
        private SupportCaseResponse createdCase;
    }
}
