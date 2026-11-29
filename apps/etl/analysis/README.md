# analysis

Scripts that produce numbers and examples for the thesis. Read-only: they do
not change the database or any pipeline artifact. Run from `apps/etl` with the
ETL environment:

```
.venv/bin/python analysis/osm_counts.py data/runs/<run>/interim/pbf/01_cropped.osm.pbf
.venv/bin/python analysis/catalog_analysis.py   # needs the local database (docker)
```

| Script | Thesis section | Output |
|---|---|---|
| `osm_counts.py` | 4.2 | Attraction tag list vs. wikidata tag: name, tag count, description, Wikipedia article (pass `data/cache/meta_cache.json` as second argument) |
| `catalog_analysis.py` | 3.2, 3.3, 3.5 | Candidates and category distribution, nearest neighbours, effect of MMR |
