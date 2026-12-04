CREATE TABLE payment_investigation (
    id UUID PRIMARY KEY,
    tenant_id VARCHAR(32) NOT NULL,
    account_id UUID NOT NULL,
    payment_reference VARCHAR(64) NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    payment_token VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_payment_investigation_tenant_id_id UNIQUE (tenant_id, id),
    CONSTRAINT fk_payment_investigation_account FOREIGN KEY (tenant_id, account_id)
        REFERENCES account (tenant_id, id)
);
