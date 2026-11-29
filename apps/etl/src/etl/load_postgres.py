"""Push ETL pipeline run artifacts into the Postgres `import` schema used
by the backend (see apps/server/src/main/resources/db/migration).

This is intentionally decoupled from the rest of the pipeline (`make all`):
it requires a running Postgres instance and is meant to be invoked
explicitly once a run's artifacts are ready.

Usage:
    uv run python -m etl.load_postgres \
        --db-url postgresql://swipesight-thesis:swipesight-thesis@localhost:5432/swipesight-thesis \
        --present-csv data/runs/<run>/processed/12_present.csv \
        --images-csv data/runs/<run>/processed/11_images.csv \
        --item-embeddings data/runs/<run>/interim/vectors/item_embeddings.npz \
        --category-prototypes data/runs/<run>/interim/vectors/category_prototypes.npz \
        --text-dir data/cache/wiki_extracts
"""

import argparse
import json
from pathlib import Path

import numpy as np
import pandas as pd
import psycopg2
from psycopg2.extras import execute_values
from pgvector.psycopg2 import register_vector

# Global, cross-run cache of Wikipedia lead paragraphs written by
# etl/enrich_text.py: one <QID>.txt per POI. Matches TEXT_DIR in the Makefile.
DEFAULT_TEXT_DIR = "data/cache/wiki_extracts"

POI_RAW_COLUMNS = [
    "wikidata", "name", "display_name", "primary_key", "primary_value",
    "popularity_score", "sightseeing_relevance", "tourism_score",
    "relevance_reason", "visit_duration_minutes", "pageviews", "sitelinks",
    "article_chars", "tags", "lon", "lat", "osm_types", "member_ids",
    "n_osm_objects", "commons_images", "has_extract", "extract_chars",
    "extract_path", "has_text", "top_category", "gap", "is_other", "nature",
    "art", "history", "architecture", "religion", "leisure", "gastronomy",
    "urban_life", "other",
]

POI_IMAGE_COLUMNS = [
    "wikidata_id", "rank", "source", "commons_filename", "hotlink_url",
    "author", "license", "date", "width", "height",
]


def read_extract(text_dir: Path, wikidata_id) -> str | None:
    """The Wikipedia lead paragraph for a QID, or None. Resolved by QID against
    the global cache dir - the `extract_path` column in 12_present.csv points at
    a stale per-run path and is not used here (same approach as vectorize.py)."""
    if not isinstance(wikidata_id, str) or not wikidata_id:
        return None
    path = text_dir / f"{wikidata_id}.txt"
    if not path.exists():
        return None
    return path.read_text(encoding="utf-8").strip() or None


def load_poi_raw(conn, present_csv_path: str, text_dir: Path, verbose: bool) -> None:
    df = pd.read_csv(present_csv_path)

    def cell(row, c):
        if c in ("tags", "member_ids") and pd.notna(row[c]):
            return json.dumps(row[c])
        return None if pd.isna(row[c]) else row[c]

    insert_columns = POI_RAW_COLUMNS + ["extract_text"]

    rows = []
    n_with_text = 0
    for _, r in df.iterrows():
        values = [cell(r, c) for c in POI_RAW_COLUMNS]
        extract_text = read_extract(text_dir, r["wikidata"])
        n_with_text += extract_text is not None
        values.append(extract_text)
        values.append(r["lon"])
        values.append(r["lat"])
        rows.append(tuple(values))

    placeholders = ", ".join(insert_columns)
    template = "(" + ", ".join(["%s"] * len(insert_columns)) + \
               ", ST_SetSRID(ST_MakePoint(%s, %s), 4326))"

    # First-write-wins for every other column (a QID can appear in several city
    # runs), but backfill extract_text onto rows loaded before it existed. The
    # COALESCE keeps an existing extract if this run's cache has none for a QID.
    with conn.cursor() as cur:
        execute_values(
            cur,
            f"""
            INSERT INTO import.poi_raw ({placeholders}, geom)
            VALUES %s
            ON CONFLICT (wikidata) DO UPDATE
                SET extract_text = COALESCE(EXCLUDED.extract_text, import.poi_raw.extract_text)
            """,
            rows,
            template=template,
        )
    conn.commit()
    if verbose:
        print(f"Loaded {len(rows)} rows into import.poi_raw "
              f"({n_with_text} with a Wikipedia extract from {text_dir})")


def load_poi_images(conn, images_csv_path: str, verbose: bool) -> None:
    df = pd.read_csv(images_csv_path)
    rows = [tuple(None if pd.isna(r[c]) else r[c] for c in POI_IMAGE_COLUMNS)
            for _, r in df.iterrows()]

    with conn.cursor() as cur:
        execute_values(
            cur,
            f"INSERT INTO import.poi_image ({', '.join(POI_IMAGE_COLUMNS)}) VALUES %s "
            f"ON CONFLICT (wikidata_id, rank) DO NOTHING",
            rows,
        )
    conn.commit()
    if verbose:
        print(f"Loaded {len(rows)} rows into import.poi_image")


def load_embeddings(conn, npz_path: str, table: str, id_column: str, verbose: bool) -> None:
    data = np.load(npz_path, allow_pickle=True)
    ids = data["ids"] if "ids" in data.files else data["dims"]
    vectors = data["vectors"]
    model_name = str(data["model_name"])

    rows = [(str(i), model_name, v.tolist()) for i, v in zip(ids, vectors)]

    with conn.cursor() as cur:
        execute_values(
            cur,
            f"INSERT INTO {table} ({id_column}, model_name, embedding) VALUES %s "
            f"ON CONFLICT ({id_column}) DO NOTHING",
            rows,
        )
    conn.commit()
    if verbose:
        print(f"Loaded {len(rows)} rows into {table}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--db-url", required=True)
    parser.add_argument("--present-csv", required=True)
    parser.add_argument("--images-csv", required=True)
    parser.add_argument("--item-embeddings", required=True)
    parser.add_argument("--category-prototypes", required=True)
    parser.add_argument("--text-dir", default=DEFAULT_TEXT_DIR,
                        help="Global cache of <QID>.txt Wikipedia lead "
                             "paragraphs (etl/enrich_text.py output).")
    parser.add_argument("--verbose", action="store_true")
    args = parser.parse_args()

    conn = psycopg2.connect(args.db_url)
    register_vector(conn)

    load_poi_raw(conn, args.present_csv, Path(args.text_dir), args.verbose)
    load_poi_images(conn, args.images_csv, args.verbose)
    load_embeddings(conn, args.item_embeddings, "import.item_embedding", "wikidata_id", args.verbose)
    load_embeddings(conn, args.category_prototypes, "import.category_prototype", "category", args.verbose)

    conn.close()


if __name__ == "__main__":
    main()