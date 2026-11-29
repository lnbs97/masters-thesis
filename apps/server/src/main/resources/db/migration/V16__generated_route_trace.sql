-- Snapshot of the recommendation pipeline's intermediate results for each
-- generated route: ranking method, profile vector, scored candidates, MMR
-- selection, visited POIs and the parameters used. Candidates and scores are
-- otherwise not persisted and cannot be reproduced exactly later (catalog or
-- parameter changes, non-deterministic solver). Nullable only for rows created
-- before this migration; every route generated afterwards carries a trace.
ALTER TABLE trip_planning.generated_route
    ADD COLUMN trace JSONB;
