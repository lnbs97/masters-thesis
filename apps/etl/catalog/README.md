# catalog

The POI catalog used in the user study: 311 POIs within 5 km of Düsseldorf Hauptbahnhof, the output of the ETL pipeline. With it the study system runs without the pipeline:

```bash
make load-catalog   # from apps/etl, needs the database from infra/
```

| File | Content |
|---|---|
| `pois.csv` | POIs with geometry, tags, scores, visit duration and category scores (stage 12) |
| `images.csv` | One Wikimedia Commons image per POI with author and license (stage 11) |
| `item_embeddings.npz` | Embedding of each POI's Wikipedia text (`Qwen/Qwen3-Embedding-0.6B`) |
| `category_prototypes.npz` | Prototype vector of each category |
| `wiki_extracts/<QID>.txt` | Lead section of each POI's Wikipedia article |

`make catalog` copies the outputs of the current pipeline run into this folder.

## Provenance

- OpenStreetMap: Geofabrik extract `duesseldorf-regbez-latest.osm.pbf`, data as of 2026-07-05
- Wikipedia texts: fetched between 2026-07-23 and 2026-07-29
- Wikidata and Wikipedia metadata (sitelinks, article length, pageviews of the 12 months before the fetch) and images: fetched in July to September 2026

## Licenses

- Data from OpenStreetMap: © OpenStreetMap contributors, [ODbL](https://opendatacommons.org/licenses/odbl/)
- Data from Wikidata: [CC0](https://creativecommons.org/publicdomain/zero/1.0/)
- Texts from Wikipedia (`wiki_extracts/`): [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), authors in the version history of the article (German Wikipedia, else English) of the POI's Wikidata item
- Images: not included, only linked; author and license of each image are in `images.csv`
