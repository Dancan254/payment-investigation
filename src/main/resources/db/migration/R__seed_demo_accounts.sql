INSERT INTO account (id, tenant_id, account_number, customer_name)
VALUES
    ('00000000-0000-0000-0000-000000000001', 'TENANT_A', 'ACC-1001', 'Amina Example'),
    ('00000000-0000-0000-0000-000000000002', 'TENANT_B', 'ACC-2001', 'Brian Example')
ON CONFLICT (tenant_id, account_number) DO NOTHING;
