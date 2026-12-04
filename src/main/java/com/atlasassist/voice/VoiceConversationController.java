package com.atlasassist.voice;

import com.atlasassist.shared.security.TenantId;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/voice/conversations")
@Tag(name = "Voice assistant", description = "Transcript-based conversation orchestration for voice adapters")
public class VoiceConversationController {

    private final VoiceConversationService conversationService;

    public VoiceConversationController(VoiceConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @ApiResponses({
            @ApiResponse(responseCode = "400", description = "Invalid conversation ID or message",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping("/{conversationId}/messages")
    public VoiceConversationResponse sendMessage(
            @Parameter(description = "Stable call or conversation identifier", example = "demo-call-001")
            @PathVariable
            @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9._:-]{0,99}$") String conversationId,
            @Valid @RequestBody VoiceMessageRequest request,
            @AuthenticationPrincipal TenantId tenantId) {
        return conversationService.handle(tenantId, conversationId, request.message());
    }
}
