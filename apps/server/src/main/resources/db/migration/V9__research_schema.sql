CREATE SCHEMA IF NOT EXISTS research;

CREATE TABLE research.participant
(
    id           UUID PRIMARY KEY,
    invite_token VARCHAR(255) NOT NULL UNIQUE,
    token_status VARCHAR(255) NOT NULL CHECK (token_status IN ('ISSUED', 'USED', 'EXPIRED')),
    current_step VARCHAR(255) NOT NULL CHECK (current_step IN
                                              ('WELCOME',
                                               'BLOCK_1_PERSONALIZATION', 'BLOCK_1_ROUTE', 'BLOCK_1_INTERVIEW',
                                               'BLOCK_2_PERSONALIZATION', 'BLOCK_2_ROUTE', 'BLOCK_2_INTERVIEW',
                                               'BLOCK_3_PERSONALIZATION', 'BLOCK_3_ROUTE', 'BLOCK_3_INTERVIEW',
                                               'FINAL_COMPARISON', 'FINISHED')),
    session_id   VARCHAR(255),
    label        VARCHAR(255),
    expires_at   TIMESTAMPTZ  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL,
    completed_at TIMESTAMPTZ
);

CREATE INDEX idx_participant_invite_token ON research.participant (invite_token);

CREATE TABLE research.participant_block_order
(
    participant_id UUID         NOT NULL REFERENCES research.participant (id),
    position       INTEGER      NOT NULL,
    block_type     VARCHAR(255) NOT NULL CHECK (block_type IN ('BASELINE', 'SLIDER', 'SWIPE')),
    PRIMARY KEY (participant_id, position)
);
