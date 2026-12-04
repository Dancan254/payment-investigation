package com.atlasassist.supportcase;

import com.atlasassist.shared.security.TenantId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/support-cases")
public class SupportCaseController {

    private final SupportCaseService supportCaseService;

    public SupportCaseController(SupportCaseService supportCaseService) {
        this.supportCaseService = supportCaseService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SupportCaseResponse createCase(
            @Valid @RequestBody CreateSupportCaseRequest request,
            @AuthenticationPrincipal TenantId tenantId) {
        return supportCaseService.createCase(request, tenantId);
    }

    @GetMapping("/{caseId}")
    public SupportCaseResponse getCase(
            @PathVariable UUID caseId,
            @AuthenticationPrincipal TenantId tenantId) {
        return supportCaseService.getCase(caseId, tenantId);
    }

    @GetMapping
    public PageResponse<SupportCaseResponse> listCases(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @AuthenticationPrincipal TenantId tenantId) {
        return supportCaseService.listCases(page, size, tenantId);
    }
}
