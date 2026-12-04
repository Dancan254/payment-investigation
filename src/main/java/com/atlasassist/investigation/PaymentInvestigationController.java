package com.atlasassist.investigation;

import com.atlasassist.shared.security.TenantId;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payment-investigations")
public class PaymentInvestigationController {

    private final PaymentInvestigationService investigationService;

    public PaymentInvestigationController(PaymentInvestigationService investigationService) {
        this.investigationService = investigationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InvestigationResponse investigate(
            @Valid @RequestBody CreatePaymentInvestigationRequest request,
            @AuthenticationPrincipal TenantId tenantId) {
        return investigationService.investigate(request, tenantId);
    }
}
