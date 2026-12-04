package com.atlasassist.investigation;

import com.atlasassist.shared.security.TenantId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payment-investigations")
@Tag(name = "Payment investigations", description = "Deterministic payment investigation and eligibility rules")
public class PaymentInvestigationController {

    private final PaymentInvestigationService investigationService;

    public PaymentInvestigationController(PaymentInvestigationService investigationService) {
        this.investigationService = investigationService;
    }

    @Operation(summary = "Investigate a payment", description = "Looks up the tenant's account, queries the mock provider, "
            + "and persists the resulting outcome, guidance, token, and eligible case type.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Investigation created"),
            @ApiResponse(responseCode = "400", description = "Invalid request body",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Account absent or owned by another tenant",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "503", description = "Payment provider unavailable; no investigation persisted",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InvestigationResponse investigate(
            @Valid @RequestBody CreatePaymentInvestigationRequest request,
            @AuthenticationPrincipal TenantId tenantId) {
        return investigationService.investigate(request, tenantId);
    }
}
