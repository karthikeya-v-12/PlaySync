CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    first_name VARCHAR(80) NOT NULL,
    last_name VARCHAR(80) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    skill_level VARCHAR(20) NOT NULL CHECK (skill_level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90.0 AND 90.0),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180.0 AND 180.0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE user_preferred_sports (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    sport VARCHAR(40) NOT NULL CHECK (sport IN ('FOOTBALL', 'BADMINTON', 'CRICKET', 'TENNIS', 'SWIMMING', 'YOGA', 'FITNESS', 'BASKETBALL')),
    PRIMARY KEY (user_id, sport)
);

CREATE TABLE venues (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    address VARCHAR(255) NOT NULL,
    city VARCHAR(100) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90.0 AND 90.0),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180.0 AND 180.0),
    opening_time TIME NOT NULL,
    closing_time TIME NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_venue_hours CHECK (closing_time > opening_time)
);

CREATE INDEX idx_venues_city_active ON venues (city, active);

CREATE TABLE resources (
    id BIGSERIAL PRIMARY KEY,
    venue_id BIGINT NOT NULL REFERENCES venues(id) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    sport VARCHAR(40) NOT NULL CHECK (sport IN ('FOOTBALL', 'BADMINTON', 'CRICKET', 'TENNIS', 'SWIMMING', 'YOGA', 'FITNESS', 'BASKETBALL')),
    allocation_mode VARCHAR(20) NOT NULL CHECK (allocation_mode IN ('EXCLUSIVE', 'POOLED')),
    cleanup_buffer_minutes INTEGER NOT NULL DEFAULT 0 CHECK (cleanup_buffer_minutes >= 0),
    price_per_hour NUMERIC(10, 2) CHECK (price_per_hour IS NULL OR price_per_hour >= 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_resources_venue_sport ON resources (venue_id, sport, active);

CREATE TABLE pooled_sessions (
    id BIGSERIAL PRIMARY KEY,
    resource_id BIGINT NOT NULL REFERENCES resources(id) ON DELETE CASCADE,
    title VARCHAR(150) NOT NULL,
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ NOT NULL,
    max_capacity INTEGER NOT NULL CHECK (max_capacity > 0),
    booked_spots INTEGER NOT NULL DEFAULT 0 CHECK (booked_spots >= 0 AND booked_spots <= max_capacity),
    price_per_spot NUMERIC(10, 2) NOT NULL CHECK (price_per_spot >= 0),
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'CANCELLED', 'COMPLETED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_pooled_session_times CHECK (end_time > start_time)
);

CREATE INDEX idx_pooled_sessions_resource_time ON pooled_sessions (resource_id, start_time, end_time);

CREATE TABLE bookings (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    resource_id BIGINT NOT NULL REFERENCES resources(id),
    pooled_session_id BIGINT REFERENCES pooled_sessions(id),
    allocation_mode VARCHAR(20) NOT NULL CHECK (allocation_mode IN ('EXCLUSIVE', 'POOLED')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('HELD', 'LOBBY_OPEN', 'CONFIRMED', 'CANCELLED', 'EXPIRED')),
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ NOT NULL,
    buffer_end_time TIMESTAMPTZ NOT NULL,
    spots INTEGER NOT NULL DEFAULT 1 CHECK (spots > 0),
    total_price NUMERIC(10, 2) NOT NULL CHECK (total_price >= 0),
    hold_expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_booking_times CHECK (end_time > start_time AND buffer_end_time >= end_time),
    CONSTRAINT ex_no_overlapping_exclusive_bookings
        EXCLUDE USING gist (
            resource_id WITH =,
            tstzrange(start_time, buffer_end_time, '[)') WITH &&
        )
        WHERE (allocation_mode = 'EXCLUSIVE' AND status IN ('HELD', 'LOBBY_OPEN', 'CONFIRMED'))
);

CREATE INDEX idx_bookings_user_status ON bookings (user_id, status);
CREATE INDEX idx_bookings_expiry ON bookings (status, hold_expires_at) WHERE status IN ('HELD', 'LOBBY_OPEN');
CREATE INDEX idx_bookings_pooled_session ON bookings (pooled_session_id) WHERE pooled_session_id IS NOT NULL;

CREATE TABLE lobbies (
    id BIGSERIAL PRIMARY KEY,
    booking_id BIGINT NOT NULL UNIQUE REFERENCES bookings(id),
    host_user_id BIGINT NOT NULL REFERENCES users(id),
    resource_id BIGINT NOT NULL REFERENCES resources(id),
    venue_id BIGINT NOT NULL REFERENCES venues(id),
    title VARCHAR(150) NOT NULL,
    sport VARCHAR(40) NOT NULL CHECK (sport IN ('FOOTBALL', 'BADMINTON', 'CRICKET', 'TENNIS', 'SWIMMING', 'YOGA', 'FITNESS', 'BASKETBALL')),
    skill_level VARCHAR(20) NOT NULL CHECK (skill_level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    max_players INTEGER NOT NULL CHECK (max_players >= 2),
    min_quorum INTEGER NOT NULL CHECK (min_quorum >= 2 AND min_quorum <= max_players),
    current_players INTEGER NOT NULL DEFAULT 1 CHECK (current_players >= 0 AND current_players <= max_players),
    is_public BOOLEAN NOT NULL DEFAULT TRUE,
    invite_code VARCHAR(32) UNIQUE,
    status VARCHAR(20) NOT NULL CHECK (status IN ('OPEN', 'CONFIRMED', 'CANCELLED', 'EXPIRED')),
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ NOT NULL,
    hold_expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_lobbies_discovery ON lobbies (status, is_public, sport, skill_level, start_time);
CREATE INDEX idx_lobbies_expiry ON lobbies (status, hold_expires_at) WHERE status = 'OPEN';

CREATE TABLE lobby_participants (
    id BIGSERIAL PRIMARY KEY,
    lobby_id BIGINT NOT NULL REFERENCES lobbies(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_lobby_participant UNIQUE (lobby_id, user_id)
);

CREATE TABLE waitlist_entries (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    target_type VARCHAR(30) NOT NULL CHECK (target_type IN ('POOLED_SESSION', 'LOBBY')),
    target_id BIGINT NOT NULL,
    requested_spots INTEGER NOT NULL DEFAULT 1 CHECK (requested_spots > 0),
    status VARCHAR(20) NOT NULL CHECK (status IN ('WAITLISTED', 'OFFERED', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'CANCELLED')),
    offer_expires_at TIMESTAMPTZ,
    resolved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_active_waitlist_entry
    ON waitlist_entries (user_id, target_type, target_id)
    WHERE status IN ('WAITLISTED', 'OFFERED');

CREATE INDEX idx_waitlist_fifo
    ON waitlist_entries (target_type, target_id, created_at, id)
    WHERE status = 'WAITLISTED';

CREATE INDEX idx_waitlist_offer_expiry
    ON waitlist_entries (offer_expires_at)
    WHERE status = 'OFFERED';

CREATE TABLE idempotency_records (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(128) NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users(id),
    endpoint VARCHAR(150) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    response_status INTEGER NOT NULL,
    response_body TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_idempotency_user_endpoint_key UNIQUE (user_id, endpoint, idempotency_key)
);
