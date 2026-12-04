package com.atlasassist.supportcase;

import com.atlasassist.investigation.CaseType;
import com.atlasassist.shared.security.TenantId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.sql.Types;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(name = "support_case")
public class SupportCase {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tenant_id", nullable = false, updatable = false, length = 32)
    private TenantId tenantId;

    @Column(name = "investigation_id", nullable = false, updatable = false)
    private UUID investigationId;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 255)
    private String idempotencyKey;

    @JdbcTypeCode(Types.CHAR)
    @Column(name = "request_fingerprint", nullable = false, updatable = false, length = 64)
    private String requestFingerprint;

    @Enumerated(EnumType.STRING)
    @Column(name = "case_type", nullable = false, updatable = false, length = 32)
    private CaseType caseType;

    @Column(nullable = false, updatable = false, length = 120)
    private String subject;

    @Column(nullable = false, updatable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 32)
    private SupportCaseStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_status", nullable = false, length = 32)
    private NotificationStatus notificationStatus;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SupportCase() {
    }

    public SupportCase(
            TenantId tenantId,
            UUID investigationId,
            String idempotencyKey,
            String requestFingerprint,
            CaseType caseType,
            String subject,
            String description) {
        this.tenantId = tenantId;
        this.investigationId = investigationId;
        this.idempotencyKey = idempotencyKey;
        this.requestFingerprint = requestFingerprint;
        this.caseType = caseType;
        this.subject = subject;
        this.description = description;
        this.status = SupportCaseStatus.OPEN;
        this.notificationStatus = NotificationStatus.PENDING;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public TenantId getTenantId() {
        return tenantId;
    }

    public UUID getInvestigationId() {
        return investigationId;
    }

    String getRequestFingerprint() {
        return requestFingerprint;
    }

    public CaseType getCaseType() {
        return caseType;
    }

    public String getSubject() {
        return subject;
    }

    public String getDescription() {
        return description;
    }

    public SupportCaseStatus getStatus() {
        return status;
    }

    public NotificationStatus getNotificationStatus() {
        return notificationStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void markNotificationSent() {
        this.notificationStatus = NotificationStatus.SENT;
    }

    public void markNotificationFailed() {
        this.notificationStatus = NotificationStatus.FAILED;
    }
}
