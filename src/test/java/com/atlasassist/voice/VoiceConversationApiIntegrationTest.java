package com.atlasassist.voice;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.atlasassist.BaseIntegrationTest;
import com.atlasassist.shared.security.TenantId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

class VoiceConversationApiIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private VoiceConversationService conversationService;

    @Test
    void acceptsAuthenticatedVoiceMessage() throws Exception {
        when(conversationService.handle(TenantId.TENANT_A, "call-001", "hello"))
                .thenReturn(new VoiceConversationResponse(
                        "call-001", "What is the account number?", VoiceConversationStage.GATHERING_DETAILS, null, null));

        mockMvc.perform(post("/api/voice/conversations/call-001/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value("call-001"))
                .andExpect(jsonPath("$.reply").value("What is the account number?"))
                .andExpect(jsonPath("$.stage").value("GATHERING_DETAILS"));
    }

    @Test
    void rejectsBlankMessageAndInvalidConversationId() throws Exception {
        mockMvc.perform(post("/api/voice/conversations/call-001/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\" \"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/voice/conversations/not%20valid/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-tenant-a-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requiresBearerAuthentication() throws Exception {
        mockMvc.perform(post("/api/voice/conversations/call-001/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isUnauthorized());
    }
}
