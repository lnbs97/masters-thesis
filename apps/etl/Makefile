# apps/etl/Makefile
SHELL := /bin/bash
.DELETE_ON_ERROR:              # remove partial output if a rule fails mid-way
.PHONY: all clean clean-interim clean-runs clean-cache mask load retry-images catalog load-catalog

PY := uv run python
# without the `pipeline` group (no torch), for targets that only load into Postgres
PY_LOAD := uv run --no-default-groups python

DATA        := data
RAW_DIR     := $(DATA)/raw
# shared across runs (keyed by Wikidata QID, not by city/radius):
CACHE_DIR   := $(DATA)/cache
TEXT_DIR    := $(CACHE_DIR)/wiki_extracts
CONFIG_DIR  := config

CONFIG       := $(CONFIG_DIR)/config.yaml
WHITELIST    := $(CONFIG_DIR)/attractions_whitelist.txt
BLACKLIST    := $(CONFIG_DIR)/attractions_blacklist.txt

# --- overridable per-run parameters: `make all RAW_URL=... LOCATION_NAME=... CENTER_LON=... CENTER_LAT=... RADIUS_KM=...` ---
RAW_URL       := https://download.geofabrik.de/europe/germany/nordrhein-westfalen/duesseldorf-regbez-latest.osm.pbf
LOCATION_NAME := Düsseldorf Hauptbahnhof, Germany
CENTER_LON    := 6.7943
CENTER_LAT    := 51.2198
RADIUS_KM     := 5

RAW_OSM      := $(RAW_DIR)/$(notdir $(RAW_URL))

# --- run isolation: each (raw file, location, radius) combination gets its own directory ---
RAW_BASENAME  := $(basename $(basename $(notdir $(RAW_URL))))
LOCATION_SLUG := $(shell echo "$(LOCATION_NAME)" | iconv -f utf-8 -t ascii//TRANSLIT 2>/dev/null | tr '[:upper:]' '[:lower:]' | tr -cs 'a-z0-9' '-' | sed -E 's/^-+//; s/-+$$//')
RUN_NAME      := $(RAW_BASENAME)__$(LOCATION_SLUG)-$(RADIUS_KM)km
RUN_DIR       := $(DATA)/runs/$(RUN_NAME)

INTERIM_DIR := $(RUN_DIR)/interim
PBF_DIR     := $(INTERIM_DIR)/pbf
CSV_DIR     := $(INTERIM_DIR)/csv
VECTORS_DIR := $(INTERIM_DIR)/vectors
PROCESSED_DIR := $(RUN_DIR)/processed

MASK         := $(RUN_DIR)/mask.geojson

# --- pipeline stage numbers below match the Makefile rule comments (0-12) ---
CROPPED      := $(PBF_DIR)/01_cropped.osm.pbf
WHITELISTED  := $(PBF_DIR)/02_whitelisted.osm.pbf
FINAL_PBF    := $(PBF_DIR)/03_filtered.osm.pbf

DEDUP_CSV    := $(CSV_DIR)/04_dedup.csv
SCORED_CSV   := $(CSV_DIR)/06_scored.csv
FILTERED_CSV := $(CSV_DIR)/07_filtered.csv

META_CSV     := $(CSV_DIR)/05_meta.csv       # produced by enrich_meta.py (network stage, cached)
META_CACHE   := $(CACHE_DIR)/meta_cache.json

TEXT_CSV     := $(CSV_DIR)/08_with_text.csv
TEXT_INDEX   := $(CACHE_DIR)/wiki_extracts_index.json

VECTORS_CSV      := $(CSV_DIR)/09_with_vectors.csv
PROTOTYPES_NPZ    := $(VECTORS_DIR)/category_prototypes.npz
ITEM_EMBEDDINGS_NPZ := $(VECTORS_DIR)/item_embeddings.npz
FINAL_CSV        := $(CSV_DIR)/10_final.csv
IMAGES_CSV       := $(PROCESSED_DIR)/11_images.csv
IMAGE_CACHE      := $(CACHE_DIR)/image_cache.json
IMAGE_CACHE_WIKIPEDIA := $(CACHE_DIR)/image_cache_wikipedia_article.json
PRESENT_CSV      := $(PROCESSED_DIR)/12_present.csv

# --- final target ---
all: $(PRESENT_CSV) $(IMAGES_CSV)

# --- ensure output dirs exist (order-only prerequisite, doesn't trigger rebuilds) ---
$(RAW_DIR) $(CACHE_DIR) $(TEXT_DIR) $(RUN_DIR) $(PBF_DIR) $(CSV_DIR) $(VECTORS_DIR) $(PROCESSED_DIR):
	mkdir -p $@

# --- 0. download raw extract (shared cache across runs, keyed by filename) ---
$(RAW_OSM): | $(RAW_DIR)
	curl -L --fail -o $@ "$(RAW_URL)"

# --- spatial mask: circle of CENTER_LON/CENTER_LAT + RADIUS_KM, no geocoding ---
mask: $(MASK)

$(MASK): src/etl/make_mask.py | $(RUN_DIR)
	$(PY) -m etl.make_mask --out $@ --lon $(CENTER_LON) --lat $(CENTER_LAT) --radius-km $(RADIUS_KM)

# --- 1. spatial crop ---
$(CROPPED): $(RAW_OSM) $(MASK) | $(PBF_DIR)
	osmium extract --polygon $(MASK) --strategy smart --overwrite -o $@ $(RAW_OSM)

# --- 2. whitelist ---
$(WHITELISTED): $(CROPPED) $(WHITELIST) | $(PBF_DIR)
	osmium tags-filter $(CROPPED) --expressions $(WHITELIST) --remove-tags --overwrite -o $@

# --- 3. blacklist ---
$(FINAL_PBF): $(WHITELISTED) $(BLACKLIST) | $(PBF_DIR)
	osmium tags-filter $(WHITELISTED) --expressions $(BLACKLIST) \
		--invert-match --omit-referenced --overwrite -o $@

# --- 4. dedup (python) ---
$(DEDUP_CSV): $(FINAL_PBF) src/etl/dedup.py src/etl/config.py $(CONFIG) | $(CSV_DIR)
	$(PY) -m etl.dedup --in $(FINAL_PBF) --out $@

# --- 5. metadata enrichment ---
$(META_CSV): $(DEDUP_CSV) src/etl/enrich_meta.py $(CONFIG) | $(CSV_DIR) $(CACHE_DIR)
	$(PY) -m etl.enrich_meta --in $< --out $@ --cache $(META_CACHE) --verbose

# --- 6. scoring ---
$(SCORED_CSV): $(META_CSV) src/etl/classify.py $(CONFIG) | $(CSV_DIR)
	$(PY) -m etl.classify --in $< --out $@

# --- 7. inclusion threshold (single exclusion gate; reads score.min_tourism from config) ---
$(FILTERED_CSV): $(SCORED_CSV) src/etl/filter_threshold.py $(CONFIG) | $(CSV_DIR)
	$(PY) -m etl.filter_threshold --in $< --out $@ --config $(CONFIG)

# --- 8. text enrichment ---
$(TEXT_CSV): $(FILTERED_CSV) src/etl/enrich_text.py $(CONFIG) | $(CSV_DIR) $(CACHE_DIR) $(TEXT_DIR)
	$(PY) -m etl.enrich_text --in $< --out $@ \
		--meta-cache $(META_CACHE) --text-dir $(TEXT_DIR) --index $(TEXT_INDEX) --verbose

# --- 9. vectors: item embeddings + category prototypes ---
$(VECTORS_CSV) $(PROTOTYPES_NPZ) $(ITEM_EMBEDDINGS_NPZ) &: $(TEXT_CSV) src/etl/vectorize.py $(CONFIG) | $(CSV_DIR) $(VECTORS_DIR)
	$(PY) -m etl.vectorize --in $(TEXT_CSV) --out $(VECTORS_CSV) --config $(CONFIG) \
		--text-dir $(TEXT_DIR) \
		--prototypes-out $(PROTOTYPES_NPZ) --embeddings-out $(ITEM_EMBEDDINGS_NPZ) --verbose

# --- 10. drop POIs without an embedding or flagged as 'other' ---
$(FINAL_CSV): $(VECTORS_CSV) src/etl/filter_vectors.py $(CONFIG) | $(CSV_DIR)
	$(PY) -m etl.filter_vectors --in $< --out $@ --config $(CONFIG) --verbose

# --- 11. images: Commons image identifiers + TASL metadata (network stage, cached) ---
# falls back to the images of the Wikipedia article for POIs without P18
$(IMAGES_CSV): $(FINAL_CSV) src/etl/enrich_images.py $(CONFIG) | $(PROCESSED_DIR) $(CACHE_DIR)
	$(PY) -m etl.enrich_images --in $< --out $@ \
		--cache $(IMAGE_CACHE) --meta-cache $(META_CACHE) --wikipedia-cache $(IMAGE_CACHE_WIKIPEDIA) \
		--config $(CONFIG) --verbose

# one-off: re-fetch images for POIs previously cached as "no usable image"
# (e.g. after widening ALLOWED_LICENSES in enrich_images.py). Rewrites
# $(IMAGES_CSV); run `make load` afterwards.
retry-images: $(FINAL_CSV) | $(PROCESSED_DIR) $(CACHE_DIR)
	$(PY) -m etl.enrich_images --in $(FINAL_CSV) --out $(IMAGES_CSV) \
		--cache $(IMAGE_CACHE) --meta-cache $(META_CACHE) --wikipedia-cache $(IMAGE_CACHE_WIKIPEDIA) \
		--config $(CONFIG) --retry-empty --verbose

# --- 12. present: display-name resolution from OSM tags (fallback chain) ---
$(PRESENT_CSV): $(FINAL_CSV) src/etl/present.py $(CONFIG) | $(PROCESSED_DIR)
	$(PY) -m etl.present --in $< --out $@ --config $(CONFIG) --verbose

# --- load: push run artifacts into the backend's Postgres `import` schema ---
# not part of `all`, so the pipeline runs without a database; run `make load`
DB_URL ?= postgresql://swipesight-thesis:swipesight-thesis@localhost:5432/swipesight-thesis

load: $(PRESENT_CSV) $(IMAGES_CSV) $(ITEM_EMBEDDINGS_NPZ) $(PROTOTYPES_NPZ)
	$(PY) -m etl.load_postgres \
		--db-url $(DB_URL) \
		--present-csv $(PRESENT_CSV) \
		--images-csv $(IMAGES_CSV) \
		--item-embeddings $(ITEM_EMBEDDINGS_NPZ) \
		--category-prototypes $(PROTOTYPES_NPZ) \
		--text-dir $(TEXT_DIR) \
		--verbose

# --- catalog: the POI catalog of the study, versioned in catalog/ ---
# `make catalog` copies the existing outputs of the current run into catalog/
# (only the texts of its POIs) without rebuilding anything; `make load-catalog`
# loads catalog/ without running the pipeline
CATALOG_DIR := catalog

catalog:
	mkdir -p $(CATALOG_DIR)/wiki_extracts
	rm -f $(CATALOG_DIR)/wiki_extracts/*.txt
	cp $(PRESENT_CSV) $(CATALOG_DIR)/pois.csv
	cp $(IMAGES_CSV) $(CATALOG_DIR)/images.csv
	cp $(ITEM_EMBEDDINGS_NPZ) $(PROTOTYPES_NPZ) $(CATALOG_DIR)/
	$(PY) -c "import pandas as pd, shutil, pathlib; \
	[shutil.copy(p, '$(CATALOG_DIR)/wiki_extracts/') for p in (pathlib.Path('$(TEXT_DIR)') / f'{q}.txt' for q in pd.read_csv('$(PRESENT_CSV)').wikidata.dropna()) if p.exists()]"

load-catalog:
	$(PY_LOAD) -m etl.load_postgres \
		--db-url $(DB_URL) \
		--present-csv $(CATALOG_DIR)/pois.csv \
		--images-csv $(CATALOG_DIR)/images.csv \
		--item-embeddings $(CATALOG_DIR)/item_embeddings.npz \
		--category-prototypes $(CATALOG_DIR)/category_prototypes.npz \
		--text-dir $(CATALOG_DIR)/wiki_extracts \
		--verbose

clean:
	rm -rf $(RUN_DIR)

clean-interim:
	rm -f $(CROPPED) $(WHITELISTED) $(SCORED_CSV)

clean-runs:
	rm -rf $(DATA)/runs

clean-cache:
	rm -rf $(CACHE_DIR)