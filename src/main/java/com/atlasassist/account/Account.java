package com.atlasassist.account;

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
import java.util.UUID;

@Entity
@Table(name = "account", uniqueConstraints = {
        @UniqueConstraint(name = "uk_account_tenant_id_id", columnNames = {"tenant_id", "id"}),
        @UniqueConstraint(name = "uk_account_tenant_number", columnNames = {"tenant_id", "account_number"})
})
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tenant_id", nullable = false, updatable = false, length = 32)
    private TenantId tenantId;

    @Column(name = "account_number", nullable = false, updatable = false, length = 32)
    private String accountNumber;

    @Column(name = "customer_name", nullable = false, length = 100)
    private String customerName;

    protected Account() {
    }

    public Account(TenantId tenantId, String accountNumber, String customerName) {
        this.tenantId = tenantId;
        this.accountNumber = accountNumber;
        this.customerName = customerName;
    }

    public UUID getId() {
        return id;
    }

    public TenantId getTenantId() {
        return tenantId;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getCustomerName() {
        return customerName;
    }
}
