-- No structured interview happens per block (see
-- apps/thesis/content/05_study/01_procedure.md) - only think-aloud (verbal,
-- never modeled in the app) and the ResQue-based self-report questionnaire.
-- The real structured interview happens once, after the comparison screen,
-- entirely outside the app. Renaming the step to match reality.
-- Constraint dropped first: the old CHECK doesn't allow the new
-- '_QUESTIONNAIRE' values, so the rename below would violate it otherwise.
ALTER TABLE research.participant DROP CONSTRAINT participant_current_step_check;

UPDATE research.participant SET current_step = REPLACE(current_step, '_INTERVIEW', '_QUESTIONNAIRE')
WHERE current_step LIKE '%_INTERVIEW';

ALTER TABLE research.participant
    ADD CONSTRAINT participant_current_step_check CHECK (current_step IN
                                                          ('WELCOME',
                                                           'BLOCK_1_PERSONALIZATION', 'BLOCK_1_ROUTE', 'BLOCK_1_QUESTIONNAIRE',
                                                           'BLOCK_2_PERSONALIZATION', 'BLOCK_2_ROUTE', 'BLOCK_2_QUESTIONNAIRE',
                                                           'BLOCK_3_PERSONALIZATION', 'BLOCK_3_ROUTE', 'BLOCK_3_QUESTIONNAIRE',
                                                           'FINAL_COMPARISON', 'FINISHED'));
