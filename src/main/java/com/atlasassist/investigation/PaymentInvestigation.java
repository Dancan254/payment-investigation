package com.atlasassist.investigation;

import com.atlasassist.account.Account;
import com.atlasassist.shared.security.TenantId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_investigation", uniqueConstraints =
        @UniqueConstraint(name = "uk_payment_investigation_tenant_id_id", columnNames = {"tenant_id", "id"}))
public class PaymentInvestigation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tenant_id", nullable = false, updatable = false, length = 32)
    private TenantId tenantId;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "payment_reference", nullable = false, updatable = false, length = 64)
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 32)
    private PaymentOutcome outcome;

    @Column(name = "payment_token", updatable = false)
    private String paymentToken;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PaymentInvestigation() {
    }

    public PaymentInvestigation(
            TenantId tenantId,
            Account account,
            String paymentReference,
            PaymentOutcome outcome,
            String paymentToken) {
        this.tenantId = tenantId;
        this.accountId = account.getId();
        this.paymentReference = paymentReference;
        this.outcome = outcome;
        this.paymentToken = paymentToken;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public TenantId getTenantId() {
        return tenantId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public PaymentOutcome getOutcome() {
        return outcome;
    }

    public String getPaymentToken() {
        return paymentToken;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
