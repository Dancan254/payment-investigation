package com.atlasassist.supportcase;

import com.atlasassist.investigation.CaseType;
import java.time.Instant;
import java.util.UUID;

public record SupportCaseResponse(
        UUID caseId,
        UUID investigationId,
        CaseType caseType,
        String subject,
        String description,
        SupportCaseStatus status,
        NotificationStatus notificationStatus,
        Instant createdAt) {

    static SupportCaseResponse from(SupportCase supportCase) {
        return new SupportCaseResponse(
                supportCase.getId(),
                supportCase.getInvestigationId(),
                supportCase.getCaseType(),
                supportCase.getSubject(),
                supportCase.getDescription(),
                supportCase.getStatus(),
                supportCase.getNotificationStatus(),
                supportCase.getCreatedAt());
    }
}
