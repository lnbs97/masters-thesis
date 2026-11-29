-- Wikipedia lead paragraph per POI, loaded by etl/load_postgres.py from the
-- global data/cache/wiki_extracts/<QID>.txt cache.
ALTER TABLE import.poi_raw ADD COLUMN extract_text TEXT;

-- Wikipedia intros run up to ~4000 chars (enrich_text.py MAX_EXTRACT_CHARS);
-- the varchar(255) cap from V3 is too small. V4 did the same for poi_photo.
ALTER TABLE poi_catalog.poi ALTER COLUMN description TYPE TEXT;
