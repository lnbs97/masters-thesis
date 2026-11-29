-- Links a participant's study block to the route they were shown, by
-- referencing trip_planning.generated_route.id - no cross-schema FK, same
-- pattern as user_profiling.swipe.user_id (see V9/V13). block_type is
-- denormalized like questionnaire_answer, for join-free per-condition
-- analysis.
CREATE TABLE research.route_result
(
    id             UUID PRIMARY KEY,
    participant_id UUID         NOT NULL REFERENCES research.participant (id),
    block_position INTEGER      NOT NULL CHECK (block_position BETWEEN 1 AND 3),
    block_type     VARCHAR(255) NOT NULL CHECK (block_type IN ('BASELINE', 'SLIDER', 'SWIPE')),
    route_id       UUID         NOT NULL,
    recorded_at    TIMESTAMPTZ  NOT NULL,
    UNIQUE (participant_id, block_position)
);

CREATE INDEX idx_route_result_participant ON research.route_result (participant_id);
