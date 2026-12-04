CREATE TABLE account (
    id UUID PRIMARY KEY,
    tenant_id VARCHAR(32) NOT NULL,
    account_number VARCHAR(32) NOT NULL,
    customer_name VARCHAR(100) NOT NULL,
    CONSTRAINT uk_account_tenant_id_id UNIQUE (tenant_id, id),
    CONSTRAINT uk_account_tenant_number UNIQUE (tenant_id, account_number)
);
