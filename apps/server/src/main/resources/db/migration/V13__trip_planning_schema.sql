-- Persists every route generated via POST /api/trips. Previously ephemeral
-- (only cached client-side); needed so the research context can reference
-- which route a participant saw in each study block.
CREATE SCHEMA IF NOT EXISTS trip_planning;

CREATE TABLE trip_planning.generated_route
(
    id                      UUID PRIMARY KEY,
    participant_id          VARCHAR(255) NOT NULL,
    profile_type            VARCHAR(255) NOT NULL CHECK (profile_type IN ('BASELINE', 'SLIDER', 'SWIPE')),
    latitude                DOUBLE PRECISION NOT NULL,
    longitude               DOUBLE PRECISION NOT NULL,
    radius_meters           DOUBLE PRECISION NOT NULL,
    transport_mode          VARCHAR(255)     NOT NULL CHECK (transport_mode IN ('FOOT', 'BICYCLE', 'CAR')),
    duration_minutes        INTEGER          NOT NULL,
    start_latitude          DOUBLE PRECISION NOT NULL,
    start_longitude         DOUBLE PRECISION NOT NULL,
    end_latitude            DOUBLE PRECISION NOT NULL,
    end_longitude           DOUBLE PRECISION NOT NULL,
    start_time              TIMESTAMPTZ      NOT NULL,
    finish_time             TIMESTAMPTZ      NOT NULL,
    actual_duration_minutes INTEGER          NOT NULL,
    total_distance_meters   DOUBLE PRECISION NOT NULL,
    waypoints               JSONB            NOT NULL,
    legs                    JSONB            NOT NULL,
    generated_at            TIMESTAMPTZ      NOT NULL
);

CREATE INDEX idx_generated_route_participant ON trip_planning.generated_route (participant_id);
