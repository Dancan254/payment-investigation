package com.atlasassist.account;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.atlasassist.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class AccountApiIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void should_return_account_when_it_belongs_to_the_authenticated_tenant() throws Exception {
        mockMvc.perform(get("/api/accounts/ACC-1001")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("ACC-1001"))
                .andExpect(jsonPath("$.customerName").value("Amina Example"));
    }

    @Test
    void should_hide_account_when_it_belongs_to_another_tenant() throws Exception {
        mockMvc.perform(get("/api/accounts/ACC-1001")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-b-token"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.detail").value("Account not found: ACC-1001"));
    }

    @Test
    void should_return_same_not_found_response_when_account_does_not_exist() throws Exception {
        mockMvc.perform(get("/api/accounts/ACC-9999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-b-token"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.detail").value("Account not found: ACC-9999"));
    }

    @Test
    void should_reject_an_invalid_account_number() throws Exception {
        mockMvc.perform(get("/api/accounts/AB")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Invalid Request"))
                .andExpect(jsonPath("$.detail").value("Validation failed"));
    }
}
