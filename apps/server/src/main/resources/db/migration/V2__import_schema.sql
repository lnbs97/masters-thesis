CREATE SCHEMA IF NOT EXISTS import;

-- Raw POI data as produced by the ETL pipeline (step 12_present.csv)
CREATE TABLE import.poi_raw
(
    wikidata              TEXT PRIMARY KEY,
    name                  TEXT,
    display_name          TEXT,
    primary_key           TEXT,
    primary_value         TEXT,
    popularity_score      DOUBLE PRECISION,
    sightseeing_relevance DOUBLE PRECISION,
    tourism_score         DOUBLE PRECISION,
    relevance_reason      TEXT,
    pageviews             DOUBLE PRECISION,
    sitelinks             INTEGER,
    article_chars         DOUBLE PRECISION,
    tags                  JSONB,
    lon                   DOUBLE PRECISION      NOT NULL,
    lat                   DOUBLE PRECISION      NOT NULL,
    geom                  GEOMETRY(Point, 4326) NOT NULL,
    osm_types             TEXT,
    member_ids            JSONB,
    n_osm_objects         INTEGER,
    commons_images        INTEGER,
    has_extract           BOOLEAN,
    extract_chars         DOUBLE PRECISION,
    extract_path          TEXT,
    has_text              BOOLEAN,
    top_category          TEXT,
    gap                   DOUBLE PRECISION,
    is_other              BOOLEAN,
    nature                DOUBLE PRECISION,
    art                   DOUBLE PRECISION,
    history               DOUBLE PRECISION,
    architecture          DOUBLE PRECISION,
    religion              DOUBLE PRECISION,
    leisure               DOUBLE PRECISION,
    gastronomy            DOUBLE PRECISION,
    urban_life            DOUBLE PRECISION,
    other                 DOUBLE PRECISION
);

CREATE INDEX idx_poi_raw_geom ON import.poi_raw USING GIST (geom);

-- Images per POI (step 11_images.csv), multiple ranked images per wikidata id
CREATE TABLE import.poi_image
(
    id               SERIAL PRIMARY KEY,
    wikidata_id      TEXT    NOT NULL REFERENCES import.poi_raw (wikidata),
    rank             INTEGER NOT NULL,
    source           TEXT,
    commons_filename TEXT,
    hotlink_url      TEXT    NOT NULL,
    author           TEXT,
    license          TEXT,
    date             TEXT,
    width            INTEGER,
    height           INTEGER,
    UNIQUE (wikidata_id, rank)
);

-- Item embeddings (item_embeddings.npz), 327 vectors, may exceed poi_raw
-- (pre-filtering ids can exist here) -> no FK constraint on purpose
CREATE TABLE import.item_embedding
(
    wikidata_id TEXT PRIMARY KEY,
    model_name  TEXT         NOT NULL,
    embedding   VECTOR(1024) NOT NULL
);

-- Category prototype vectors (category_prototypes.npz), used to project
-- slider values into the item vector space
CREATE TABLE import.category_prototype
(
    category   TEXT PRIMARY KEY,
    model_name TEXT         NOT NULL,
    embedding  VECTOR(1024) NOT NULL
);