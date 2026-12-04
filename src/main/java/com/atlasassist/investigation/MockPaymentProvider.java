package com.atlasassist.investigation;

import com.atlasassist.shared.security.TenantId;
import org.springframework.stereotype.Component;

@Component
public class MockPaymentProvider implements PaymentProvider {

    @Override
    public ProviderResult lookup(TenantId tenantId, String accountNumber, String paymentReference) {
        return switch (paymentReference) {
            case "PAY-APPLIED-TOKEN" -> new ProviderResult(PaymentOutcome.APPLIED, "mock-payment-token");
            case "PAY-APPLIED-NO-TOKEN" -> new ProviderResult(PaymentOutcome.APPLIED, null);
            case "PAY-PENDING" -> new ProviderResult(PaymentOutcome.PENDING, null);
            case "PAY-REVERSED" -> new ProviderResult(PaymentOutcome.REVERSED, null);
            case "PAY-PROVIDER-DOWN" -> throw new PaymentProviderUnavailableException();
            default -> new ProviderResult(PaymentOutcome.NOT_FOUND, null);
        };
    }
}
