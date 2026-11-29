# etl

ETL pipeline that builds the POI catalog of the study system: it extracts attractions around Düsseldorf Hauptbahnhof from OpenStreetMap, merges duplicates, enriches them with Wikidata and Wikipedia data, scores and filters them, embeds their Wikipedia text and fetches an image per POI.

The `Makefile` runs the stages, one Python module per stage in `src/etl/`. Each stage writes a file, and Make only rebuilds a stage when one of its inputs changed.

## Stages

| # | Stage | Module | What it does |
|---|-------|--------|--------------|
| 0 | Download | Makefile | OSM extract from Geofabrik (`RAW_URL`) |
| – | Mask | `make_mask.py` | Circle of `RADIUS_KM` around `CENTER_LON`/`CENTER_LAT` |
| 1–3 | Crop, whitelist, blacklist | osmium | Cut to the mask, keep attraction tags, drop excluded types |
| 4 | Dedup | `dedup.py` | Merge OSM objects with the same Wikidata ID |
| 5 | Metadata | `enrich_meta.py` | Sitelinks, article length, 12-month pageviews |
| 6 | Scoring | `classify.py` | `popularity_score`, `tourism_score`, visit duration |
| 7 | Threshold | `filter_threshold.py` | Keep POIs with `tourism_score` ≥ `score.min_tourism` |
| 8 | Text | `enrich_text.py` | Wikipedia lead section per POI |
| 9 | Vectorize | `vectorize.py` | Embeddings (`Qwen/Qwen3-Embedding-0.6B`) and category prototypes |
| 10 | Filter vectors | `filter_vectors.py` | Drop POIs without text or of the category "other" |
| 11 | Images | `enrich_images.py` | Commons image with an open license and its metadata |
| 12 | Present | `present.py` | Display name per POI |

All calibration values are in `config/config.yaml`, the tag lists in `config/attractions_{whitelist,blacklist}.txt`.

## Run

Requires [uv](https://docs.astral.sh/uv/) (Python ≥ 3.12) and osmium-tool.

```bash
make load-catalog   # load the catalog of the study (catalog/) into the database
make all            # build the default run (Düsseldorf, 5 km)
make load           # load the result of the run into the database
make catalog        # copy the result of the run into catalog/
make clean          # remove the current run
```

`catalog/` holds the catalog used in the study, so the study system runs without the pipeline (see `catalog/README.md`).

Each run (extract, center, radius) gets its own directory `data/runs/<run>/`; API responses are cached in `data/cache/`, so a rerun only fetches what is missing. Another city: override `RAW_URL`, `LOCATION_NAME`, `CENTER_LON`, `CENTER_LAT` and `RADIUS_KM`, e.g. `make all CENTER_LON=6.9583 CENTER_LAT=50.9413 LOCATION_NAME="Cologne Cathedral" RAW_URL=...`.

`analysis/` holds read-only scripts for numbers in the thesis (see `analysis/README.md`).
