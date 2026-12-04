package com.atlasassist.supportcase;

import com.atlasassist.shared.security.TenantId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/support-cases")
@Tag(name = "Support cases", description = "Idempotent case creation and tenant-scoped queries")
public class SupportCaseController {

    private final SupportCaseService supportCaseService;

    public SupportCaseController(SupportCaseService supportCaseService) {
        this.supportCaseService = supportCaseService;
    }

    @Operation(summary = "Create a support case", description = "Creates a case only for an eligible investigation. "
            + "A matching replay returns 200; reusing the key with a different request returns 409.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Case created; notification is SENT or FAILED"),
            @ApiResponse(responseCode = "200", description = "Matching idempotent replay returned the existing case"),
            @ApiResponse(responseCode = "400", description = "Invalid request or idempotency key",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Investigation absent or owned by another tenant",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Investigation ineligible or key reused with a different request",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping
    public ResponseEntity<SupportCaseResponse> createCase(
            @Valid @RequestBody CreateSupportCaseRequest request,
            @Parameter(description = "Unique key for this logical request within the tenant", example = "case-retry-001")
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 255) String idempotencyKey,
            @AuthenticationPrincipal TenantId tenantId) {
        SupportCaseCreationResult result = supportCaseService.createCase(request, idempotencyKey, tenantId);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(result.response());
    }

    @Operation(summary = "Get a support case", description = "Returns a case only when it belongs to the authenticated tenant.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Case found"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Case absent or owned by another tenant",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping("/{caseId}")
    public SupportCaseResponse getCase(
            @Parameter(description = "Support case UUID", example = "00000000-0000-0000-0000-000000000010")
            @PathVariable UUID caseId,
            @AuthenticationPrincipal TenantId tenantId) {
        return supportCaseService.getCase(caseId, tenantId);
    }

    @Operation(summary = "List support cases", description = "Returns only the authenticated tenant's cases, "
            + "ordered by creation time and ID descending.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page of support cases"),
            @ApiResponse(responseCode = "400", description = "Invalid pagination",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping
    public PageResponse<SupportCaseResponse> listCases(
            @Parameter(description = "Zero-based page number", example = "0")
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @Parameter(description = "Page size from 1 to 100", example = "20")
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @AuthenticationPrincipal TenantId tenantId) {
        return supportCaseService.listCases(page, size, tenantId);
    }
}
