ALTER TABLE support_case
    ADD COLUMN idempotency_key VARCHAR(255),
    ADD COLUMN request_fingerprint CHAR(64);

UPDATE support_case
SET idempotency_key = 'legacy-' || id::text,
    request_fingerprint = encode(sha256(id::text::bytea), 'hex');

ALTER TABLE support_case
    ALTER COLUMN idempotency_key SET NOT NULL,
    ALTER COLUMN request_fingerprint SET NOT NULL,
    ADD CONSTRAINT uk_support_case_tenant_idempotency UNIQUE (tenant_id, idempotency_key);
