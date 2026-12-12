INSERT INTO parking_zones (
    id, code, name, currency, price_per_hour, min_duration_minutes, max_duration_minutes,
    billing_start_time, billing_end_time, max_extensions, extensions_allowed, active, created_at
)
VALUES
    (gen_random_uuid(), 'ZONA-1', 'Zona 1 - Centar', 'RSD', 120.0000, 30, 180,
        '07:00', '21:00', 2, TRUE, TRUE, now()),
    (gen_random_uuid(), 'ZONA-2', 'Zona 2 - Siri centar', 'RSD', 80.0000, 30, 240,
        '07:00', '21:00', 3, TRUE, TRUE, now()),
    (gen_random_uuid(), 'ZONA-3', 'Zona 3 - Bez produzenja', 'RSD', 60.0000, 15, 120,
        '00:00', '23:59', 0, FALSE, TRUE, now());
