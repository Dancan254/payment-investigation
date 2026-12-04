package com.atlasassist.voice;

import com.atlasassist.account.AccountResponse;
import com.atlasassist.investigation.CreatePaymentInvestigationRequest;
import com.atlasassist.investigation.InvestigationResponse;
import com.atlasassist.shared.security.SecurityProperties;
import com.atlasassist.shared.security.TenantId;
import com.atlasassist.supportcase.CreateSupportCaseRequest;
import com.atlasassist.supportcase.SupportCaseResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
class VoiceBackendClient {

    private final RestClient restClient;
    private final SecurityProperties securityProperties;

    VoiceBackendClient(
            RestClient.Builder restClientBuilder,
            VoiceProperties properties,
            SecurityProperties securityProperties) {
        this.restClient = restClientBuilder.baseUrl(properties.backendBaseUrl()).build();
        this.securityProperties = securityProperties;
    }

    AccountResponse getAccount(TenantId tenantId, String accountNumber) {
        return restClient.get()
                .uri("/api/accounts/{accountNumber}", accountNumber)
                .headers(headers -> headers.setBearerAuth(securityProperties.tokenFor(tenantId)))
                .retrieve()
                .body(AccountResponse.class);
    }

    InvestigationResponse investigate(
            TenantId tenantId, String accountNumber, String paymentReference) {
        return restClient.post()
                .uri("/api/payment-investigations")
                .headers(headers -> headers.setBearerAuth(securityProperties.tokenFor(tenantId)))
                .body(new CreatePaymentInvestigationRequest(accountNumber, paymentReference))
                .retrieve()
                .body(InvestigationResponse.class);
    }

    SupportCaseResponse createCase(
            TenantId tenantId, CreateSupportCaseRequest request, String idempotencyKey) {
        return restClient.post()
                .uri("/api/support-cases")
                .headers(headers -> headers.setBearerAuth(securityProperties.tokenFor(tenantId)))
                .header("Idempotency-Key", idempotencyKey)
                .body(request)
                .retrieve()
                .body(SupportCaseResponse.class);
    }
}
