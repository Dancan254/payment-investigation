package com.atlasassist.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.atlasassist.shared.error.ResourceNotFoundException;
import com.atlasassist.shared.security.TenantId;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private AccountService accountService;

    @Test
    void should_return_account_when_it_exists_for_the_tenant() {
        Account account = new Account(TenantId.TENANT_A, "ACC-1001", "Amina Example");
        when(accountRepository.findByAccountNumberAndTenantId("ACC-1001", TenantId.TENANT_A))
                .thenReturn(Optional.of(account));

        AccountResponse response = accountService.getAccount("ACC-1001", TenantId.TENANT_A);

        assertThat(response).isEqualTo(new AccountResponse("ACC-1001", "Amina Example"));
    }

    @Test
    void should_throw_not_found_when_account_is_absent_for_the_tenant() {
        when(accountRepository.findByAccountNumberAndTenantId("ACC-1001", TenantId.TENANT_B))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.getAccount("ACC-1001", TenantId.TENANT_B))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Account not found: ACC-1001");
    }
}
