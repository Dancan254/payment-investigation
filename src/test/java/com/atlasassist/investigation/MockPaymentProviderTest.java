package com.atlasassist.investigation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.atlasassist.shared.security.TenantId;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MockPaymentProviderTest {

    private final MockPaymentProvider paymentProvider = new MockPaymentProvider();

    @ParameterizedTest
    @MethodSource("paymentReferences")
    void should_return_deterministic_payment_results(
            String paymentReference, ProviderResult expectedResult) {
        ProviderResult result = paymentProvider.lookup(TenantId.TENANT_A, "ACC-1001", paymentReference);

        assertThat(result).isEqualTo(expectedResult);
    }

    static Stream<Arguments> paymentReferences() {
        return Stream.of(
                Arguments.of("PAY-APPLIED-TOKEN",
                        new ProviderResult(PaymentOutcome.APPLIED, "mock-payment-token")),
                Arguments.of("PAY-APPLIED-NO-TOKEN", new ProviderResult(PaymentOutcome.APPLIED, null)),
                Arguments.of("PAY-PENDING", new ProviderResult(PaymentOutcome.PENDING, null)),
                Arguments.of("PAY-REVERSED", new ProviderResult(PaymentOutcome.REVERSED, null)),
                Arguments.of("PAY-NOT-FOUND", new ProviderResult(PaymentOutcome.NOT_FOUND, null)),
                Arguments.of("PAY-UNKNOWN", new ProviderResult(PaymentOutcome.NOT_FOUND, null)));
    }

    @Test
    void should_distinguish_provider_failure_from_a_missing_payment() {
        assertThatThrownBy(() -> paymentProvider.lookup(
                TenantId.TENANT_A, "ACC-1001", "PAY-PROVIDER-DOWN"))
                .isInstanceOf(PaymentProviderUnavailableException.class);
    }
}
