INSERT INTO payment_methods (id, code, available)
VALUES
    (gen_random_uuid(), 'CARD', true),
    (gen_random_uuid(), 'QR', true),
    (gen_random_uuid(), 'PAYPAL', false),
    (gen_random_uuid(), 'CRYPTO', false);
