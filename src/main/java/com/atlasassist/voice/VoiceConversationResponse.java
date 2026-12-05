package com.atlasassist.voice;

import java.util.UUID;

public record VoiceConversationResponse(
        String conversationId,
        String reply,
        VoiceConversationStage stage,
        UUID investigationId,
        UUID caseId) {
}
