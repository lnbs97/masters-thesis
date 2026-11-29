-- One row per (participant, block, ResQue item) submitted on the
-- BLOCK_n_QUESTIONNAIRE step - see apps/thesis/content/05_study/02_questionnaire.md.
-- block_type is denormalized from participant_block_order at submission time
-- so per-condition analysis (Baseline/Slider/Swipe) doesn't need a join.
CREATE TABLE research.questionnaire_answer
(
    id             UUID PRIMARY KEY,
    participant_id UUID         NOT NULL REFERENCES research.participant (id),
    block_position INTEGER      NOT NULL CHECK (block_position BETWEEN 1 AND 3),
    block_type     VARCHAR(255) NOT NULL CHECK (block_type IN ('BASELINE', 'SLIDER', 'SWIPE')),
    item           VARCHAR(255) NOT NULL CHECK (item IN
                                                 ('MATCHES_INTERESTS', 'NOVELTY', 'TRUST',
                                                  'INTERACTION_ADEQUACY', 'PERCEIVED_CONTROL',
                                                  'SATISFACTION', 'BEHAVIORAL_INTENTION')),
    value          INTEGER      NOT NULL CHECK (value BETWEEN 1 AND 5),
    submitted_at   TIMESTAMPTZ  NOT NULL,
    UNIQUE (participant_id, block_position, item)
);

CREATE INDEX idx_questionnaire_answer_participant ON research.questionnaire_answer (participant_id);
