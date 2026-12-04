CREATE TABLE support_case (
    id UUID PRIMARY KEY,
    tenant_id VARCHAR(32) NOT NULL,
    investigation_id UUID NOT NULL,
    case_type VARCHAR(32) NOT NULL,
    subject VARCHAR(120) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    status VARCHAR(32) NOT NULL,
    notification_status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_support_case_investigation FOREIGN KEY (tenant_id, investigation_id)
        REFERENCES payment_investigation (tenant_id, id)
);

CREATE INDEX idx_support_case_tenant_created
    ON support_case (tenant_id, created_at DESC, id DESC);
