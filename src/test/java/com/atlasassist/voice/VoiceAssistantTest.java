package com.atlasassist.voice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.atlasassist.account.AccountService;
import com.atlasassist.investigation.PaymentInvestigationService;
import com.atlasassist.shared.security.TenantId;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

class VoiceAssistantTest {

    @Test
    void usesSystemGuardrailsAndRetainsConversationMemory() {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(chatModel.call(any(Prompt.class))).thenAnswer(invocation -> new ChatResponse(
                List.of(new Generation(AssistantMessage.builder().content("Please provide the payment reference.").build()))));
        PaymentInvestigationTools tools = new PaymentInvestigationTools(
                mock(AccountService.class),
                mock(PaymentInvestigationService.class),
                new JsonMapper(),
                TenantId.TENANT_A);
        VoiceAssistant voiceAssistant = new VoiceAssistant(ChatClient.builder(chatModel));

        String reply = voiceAssistant.respond("TENANT_A:call-001", "My account is ACC-1001", tools);
        voiceAssistant.respond("TENANT_A:call-001", "What did I just give you?", tools);

        assertThat(reply).isEqualTo("Please provide the payment reference.");
        ArgumentCaptor<Prompt> prompts = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel, org.mockito.Mockito.times(2)).call(prompts.capture());
        Prompt firstPrompt = prompts.getAllValues().get(0);
        assertThat(firstPrompt.getInstructions())
                .anySatisfy(message -> assertThat(message)
                        .isInstanceOf(SystemMessage.class)
                        .extracting(SystemMessage.class::cast)
                        .satisfies(system -> assertThat(system.getText())
                                .contains("Always respond in English")
                                .contains("Never invent")
                                .contains("Never claim that a support case was created")));
        assertThat(prompts.getAllValues().get(1).getInstructions())
                .anySatisfy(message -> assertThat(message.getText()).isEqualTo("My account is ACC-1001"));
    }
}
