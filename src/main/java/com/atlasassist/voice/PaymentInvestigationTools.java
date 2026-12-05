package com.atlasassist.voice;

import com.atlasassist.account.AccountService;
import com.atlasassist.investigation.CreatePaymentInvestigationRequest;
import com.atlasassist.investigation.InvestigationResponse;
import com.atlasassist.investigation.PaymentInvestigationService;
import com.atlasassist.shared.error.BaseException;
import com.atlasassist.shared.security.TenantId;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

final class PaymentInvestigationTools {

    private final AccountService accountService;
    private final PaymentInvestigationService investigationService;
    private final ObjectMapper objectMapper;
    private final TenantId tenantId;
    private InvestigationResponse investigation;
    private String failure;

    PaymentInvestigationTools(
            AccountService accountService,
            PaymentInvestigationService investigationService,
            ObjectMapper objectMapper,
            TenantId tenantId) {
        this.accountService = accountService;
        this.investigationService = investigationService;
        this.objectMapper = objectMapper;
        this.tenantId = tenantId;
    }

    @Tool(description = "Look up a customer account when the caller asks about account details "
            + "or wants to verify an account before a payment investigation.")
    public String getAccount(
            @ToolParam(description = "Customer account number, for example ACC-1001") String accountNumber) {
        try {
            String account = json(accountService.getAccount(accountNumber, tenantId));
            failure = null;
            return "Account facts: " + account;
        } catch (BaseException ex) {
            return fail("That account could not be found. Please check the account number.");
        }
    }

    @Tool(description = "Investigate a payment only when both the account number and payment reference "
            + "are known. This is read-only with respect to support cases; never use it to claim a case was created.")
    public String investigatePayment(
            @ToolParam(description = "Customer account number, for example ACC-1001") String accountNumber,
            @ToolParam(description = "Payment reference, for example PAY-APPLIED-NO-TOKEN") String paymentReference) {
        try {
            investigation = investigationService.investigate(
                    new CreatePaymentInvestigationRequest(accountNumber, paymentReference), tenantId);
            failure = null;
            return "Verified investigation facts: " + json(investigation);
        } catch (BaseException ex) {
            investigation = null;
            return fail(switch (ex.getKind()) {
                case NOT_FOUND -> "The account could not be found. Please check the account number.";
                case UNAVAILABLE -> "The payment provider is temporarily unavailable. Please try again later; "
                        + "this does not mean the payment is missing.";
                default -> "The payment investigation could not be completed. Please check the details and try again.";
            });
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
