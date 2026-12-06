package com.atlasassist.voice;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.stereotype.Component;

@Component
class VoiceAssistant {

    private static final String SYSTEM_PROMPT = """
            You are Atlas Assist, a concise payment-support voice assistant.
            Always respond in English, regardless of the language detected in the caller's transcript.
            Gather the account number and payment reference from the caller.
            Ask only for missing information and use the supplied tools for verified facts.
            Never invent an account, payment outcome, token, support case, or case identifier.
            Never claim that a support case was created; case creation is handled separately
            after the caller explicitly confirms it.
            If speech is unclear, ask the caller to repeat only the unclear detail.
            Keep responses short and suitable for text-to-speech.
            """;

    private final ChatClient chatClient;

    VoiceAssistant(ChatClient.Builder chatClientBuilder) {
        ChatMemory chatMemory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(new InMemoryChatMemoryRepository())
                .maxMessages(20)
                .build();
        this.chatClient = chatClientBuilder
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
    }

    String respond(String conversationKey, String message, PaymentInvestigationTools tools) {
        return chatClient.prompt()
                .user(message)
                .tools(tools)
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, conversationKey))
                .call()
                .content();
    }
}
