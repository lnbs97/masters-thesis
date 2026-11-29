-- When a participant completed each study step. The duration of a step is the
-- difference to the completion of the step before it, which gives comparable
-- server-side times for the elicitation steps (Swipe and Slider) and the rest of
-- the protocol. Written once per step: Participant.advance rejects any step but
-- the current one, so a step cannot be completed twice.
CREATE TABLE research.step_completion
(
    id             UUID PRIMARY KEY,
    participant_id UUID         NOT NULL REFERENCES research.participant (id),
    step           VARCHAR(255) NOT NULL CHECK (step IN
                                                ('WELCOME',
                                                 'BLOCK_1_PERSONALIZATION', 'BLOCK_1_ROUTE', 'BLOCK_1_QUESTIONNAIRE',
                                                 'BLOCK_2_PERSONALIZATION', 'BLOCK_2_ROUTE', 'BLOCK_2_QUESTIONNAIRE',
                                                 'BLOCK_3_PERSONALIZATION', 'BLOCK_3_ROUTE', 'BLOCK_3_QUESTIONNAIRE',
                                                 'FINAL_COMPARISON')),
    completed_at   TIMESTAMPTZ  NOT NULL,
    UNIQUE (participant_id, step)
);

CREATE INDEX idx_step_completion_participant ON research.step_completion (participant_id);
