package com.atlasassist.investigation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.atlasassist.account.Account;
import com.atlasassist.account.AccountRepository;
import com.atlasassist.shared.error.ResourceNotFoundException;
import com.atlasassist.shared.security.TenantId;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentInvestigationServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private PaymentProvider paymentProvider;

    @Mock
    private PaymentInvestigationRepository investigationRepository;

    @InjectMocks
    private PaymentInvestigationService investigationService;

    @ParameterizedTest
    @MethodSource("paymentRules")
    void should_apply_the_payment_investigation_rules(
            ProviderResult providerResult, String guidance, CaseType eligibleCaseType) {
        Account account = new Account(TenantId.TENANT_A, "ACC-1001", "Amina Example");
        CreatePaymentInvestigationRequest request =
                new CreatePaymentInvestigationRequest("ACC-1001", "PAY-TEST");
        when(accountRepository.findByAccountNumberAndTenantId("ACC-1001", TenantId.TENANT_A))
                .thenReturn(Optional.of(account));
        when(paymentProvider.lookup(TenantId.TENANT_A, "ACC-1001", "PAY-TEST"))
                .thenReturn(providerResult);
        when(investigationRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        InvestigationResponse response = investigationService.investigate(request, TenantId.TENANT_A);

        assertThat(response.accountNumber()).isEqualTo("ACC-1001");
        assertThat(response.paymentReference()).isEqualTo("PAY-TEST");
        assertThat(response.outcome()).isEqualTo(providerResult.outcome());
        assertThat(response.paymentToken()).isEqualTo(providerResult.paymentToken());
        assertThat(response.guidance()).isEqualTo(guidance);
        assertThat(response.eligibleCaseType()).isEqualTo(eligibleCaseType);
        assertThat(response.createdAt()).isNotNull();

        ArgumentCaptor<PaymentInvestigation> captor = ArgumentCaptor.forClass(PaymentInvestigation.class);
        verify(investigationRepository).save(captor.capture());
        assertThat(captor.getValue().getTenantId()).isEqualTo(TenantId.TENANT_A);
        assertThat(captor.getValue().getAccountId()).isEqualTo(account.getId());
        assertThat(captor.getValue().getOutcome()).isEqualTo(providerResult.outcome());
        assertThat(captor.getValue().getPaymentToken()).isEqualTo(providerResult.paymentToken());
    }

    static Stream<Arguments> paymentRules() {
        return Stream.of(
                Arguments.of(new ProviderResult(PaymentOutcome.APPLIED, "mock-payment-token"),
                        "Payment was applied successfully.", null),
                Arguments.of(new ProviderResult(PaymentOutcome.APPLIED, null),
                        "Payment was applied without a token; a review is required.", CaseType.REVIEW),
                Arguments.of(new ProviderResult(PaymentOutcome.PENDING, null),
                        "Payment is still pending; please wait before creating a support case.", null),
                Arguments.of(new ProviderResult(PaymentOutcome.REVERSED, null),
                        "Payment was reversed; a review is required.", CaseType.REVIEW),
                Arguments.of(new ProviderResult(PaymentOutcome.NOT_FOUND, null),
                        "Payment was not found; a missing-payment case can be created.",
                        CaseType.MISSING_PAYMENT));
    }

    @Test
    void should_not_call_the_provider_when_the_account_is_not_available_to_the_tenant() {
        CreatePaymentInvestigationRequest request =
                new CreatePaymentInvestigationRequest("ACC-1001", "PAY-TEST");
        when(accountRepository.findByAccountNumberAndTenantId("ACC-1001", TenantId.TENANT_B))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> investigationService.investigate(request, TenantId.TENANT_B))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Account not found: ACC-1001");
        verifyNoInteractions(paymentProvider, investigationRepository);
    }

    @Test
    void should_not_persist_when_the_provider_is_unavailable() {
        Account account = new Account(TenantId.TENANT_A, "ACC-1001", "Amina Example");
        CreatePaymentInvestigationRequest request =
                new CreatePaymentInvestigationRequest("ACC-1001", "PAY-PROVIDER-DOWN");
        when(accountRepository.findByAccountNumberAndTenantId("ACC-1001", TenantId.TENANT_A))
                .thenReturn(Optional.of(account));
        when(paymentProvider.lookup(TenantId.TENANT_A, "ACC-1001", "PAY-PROVIDER-DOWN"))
                .thenThrow(new PaymentProviderUnavailableException());

        assertThatThrownBy(() -> investigationService.investigate(request, TenantId.TENANT_A))
                .isInstanceOf(PaymentProviderUnavailableException.class);
        verify(investigationRepository, never()).save(any());
    }
}
