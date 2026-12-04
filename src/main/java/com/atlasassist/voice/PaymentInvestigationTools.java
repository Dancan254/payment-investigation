package com.atlasassist.voice;

import com.atlasassist.investigation.InvestigationResponse;
import com.atlasassist.shared.security.TenantId;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

final class PaymentInvestigationTools {

    private final VoiceBackendClient backendClient;
    private final ObjectMapper objectMapper;
    private final TenantId tenantId;
    private InvestigationResponse investigation;
    private String failure;

    PaymentInvestigationTools(
            VoiceBackendClient backendClient, ObjectMapper objectMapper, TenantId tenantId) {
        this.backendClient = backendClient;
        this.objectMapper = objectMapper;
        this.tenantId = tenantId;
    }

    @Tool(description = "Look up a customer account when the caller asks about account details "
            + "or wants to verify an account before a payment investigation.")
    public String getAccount(
            @ToolParam(description = "Customer account number, for example ACC-1001") String accountNumber) {
        try {
            String account = json(backendClient.getAccount(tenantId, accountNumber));
            failure = null;
            return "Account facts: " + account;
        } catch (RestClientResponseException ex) {
            return fail(ex.getStatusCode().value() == 404
                    ? "That account could not be found. Please check the account number."
                    : "The account service could not complete the lookup. Please try again.");
        } catch (RestClientException ex) {
            return fail("The account service is temporarily unavailable. Please try again.");
        }
    }

    @Tool(description = "Investigate a payment only when both the account number and payment reference "
            + "are known. This is read-only with respect to support cases; never use it to claim a case was created.")
    public String investigatePayment(
            @ToolParam(description = "Customer account number, for example ACC-1001") String accountNumber,
            @ToolParam(description = "Payment reference, for example PAY-APPLIED-NO-TOKEN") String paymentReference) {
        try {
            investigation = backendClient.investigate(tenantId, accountNumber, paymentReference);
            failure = null;
            return "Verified investigation facts: " + json(investigation);
        } catch (RestClientResponseException ex) {
            investigation = null;
            return fail(switch (ex.getStatusCode().value()) {
                case 404 -> "The account could not be found. Please check the account number.";
                case 503 -> "The payment provider is temporarily unavailable. Please try again later; "
                        + "this does not mean the payment is missing.";
                default -> "The payment investigation could not be completed. Please check the details and try again.";
            });
        } catch (RestClientException ex) {
            investigation = null;
            return fail("The payment investigation service is temporarily unavailable. Please try again.");
        }
    }

    InvestigationResponse investigation() {
        return investigation;
    }

    String failure() {
        return failure;
    }

    private String fail(String message) {
        failure = message;
        return message;
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize backend response", ex);
        }
    }
}
