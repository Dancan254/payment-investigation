package com.atlasassist.investigation;

import com.atlasassist.shared.security.TenantId;

public interface PaymentProvider {

    ProviderResult lookup(TenantId tenantId, String accountNumber, String paymentReference);
}
