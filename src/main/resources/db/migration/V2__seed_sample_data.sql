INSERT INTO venues (name, description, address, city, latitude, longitude, opening_time, closing_time, active)
VALUES
    ('PlaySync Arena Indiranagar', 'FIFA-grade 7v7 artificial turf and floodlit box cricket cages.', '100 Feet Road, Indiranagar', 'Bengaluru', 12.9784, 77.6408, '06:00:00', '23:00:00', TRUE),
    ('ShuttleZone Koramangala', 'BWF-standard maple wood badminton courts and hard-surface tennis courts.', '80 Feet Road, Koramangala 4th Block', 'Bengaluru', 12.9352, 77.6245, '06:00:00', '22:00:00', TRUE),
    ('AquaPulse Aquatic Center HSR', 'Temperature-controlled 25m lap pool with lane coaching and open swim slots.', '27th Main Road, HSR Layout Sector 1', 'Bengaluru', 12.9121, 77.6446, '05:30:00', '21:30:00', TRUE),
    ('Zenith Movement Studio Whitefield', 'Sunlit studio for group yoga, mobility, and high-intensity conditioning.', 'ITPL Main Road, Whitefield', 'Bengaluru', 12.9698, 77.7500, '06:00:00', '21:00:00', TRUE);

INSERT INTO resources (venue_id, name, sport, allocation_mode, cleanup_buffer_minutes, price_per_hour, active)
VALUES
    (1, 'FIFA Turf Pitch A', 'FOOTBALL', 'EXCLUSIVE', 15, 2400.00, TRUE),
    (1, 'Box Cricket Cage 1', 'CRICKET', 'EXCLUSIVE', 10, 1800.00, TRUE),
    (2, 'Wooden Badminton Court 1', 'BADMINTON', 'EXCLUSIVE', 10, 750.00, TRUE),
    (2, 'Synthetic Tennis Court 1', 'TENNIS', 'EXCLUSIVE', 15, 1100.00, TRUE),
    (3, '25m Olympic Lap Pool', 'SWIMMING', 'POOLED', 0, NULL, TRUE),
    (4, 'Vinyasa Flow Studio', 'YOGA', 'POOLED', 0, NULL, TRUE);

INSERT INTO pooled_sessions (resource_id, title, start_time, end_time, max_capacity, booked_spots, price_per_spot, status)
VALUES
    (5, 'Morning Lap Swim', date_trunc('day', NOW() AT TIME ZONE 'UTC') + INTERVAL '1 day' + TIME '07:00:00', date_trunc('day', NOW() AT TIME ZONE 'UTC') + INTERVAL '1 day' + TIME '08:00:00', 12, 0, 350.00, 'OPEN'),
    (5, 'Evening Lap Swim', date_trunc('day', NOW() AT TIME ZONE 'UTC') + INTERVAL '1 day' + TIME '18:00:00', date_trunc('day', NOW() AT TIME ZONE 'UTC') + INTERVAL '1 day' + TIME '19:00:00', 10, 0, 400.00, 'OPEN'),
    (5, 'Weekend Endurance Swim', date_trunc('day', NOW() AT TIME ZONE 'UTC') + INTERVAL '2 days' + TIME '08:00:00', date_trunc('day', NOW() AT TIME ZONE 'UTC') + INTERVAL '2 days' + TIME '09:30:00', 8, 0, 450.00, 'OPEN'),
    (6, 'Sunrise Vinyasa Flow', date_trunc('day', NOW() AT TIME ZONE 'UTC') + INTERVAL '1 day' + TIME '07:30:00', date_trunc('day', NOW() AT TIME ZONE 'UTC') + INTERVAL '1 day' + TIME '08:30:00', 15, 0, 500.00, 'OPEN'),
    (6, 'Evening Mobility & Core', date_trunc('day', NOW() AT TIME ZONE 'UTC') + INTERVAL '1 day' + TIME '19:00:00', date_trunc('day', NOW() AT TIME ZONE 'UTC') + INTERVAL '1 day' + TIME '20:00:00', 15, 0, 500.00, 'OPEN');
