"""ETL stage 9: compute item vectors from the text-enriched POIs.

Writes three artifacts:
  --out               CSV: input columns + cosine score per category,
                      top_category, gap, has_text, is_other
  --prototypes-out    .npz: category prototype vectors, used for the Slider
                      profiles
  --embeddings-out    .npz: POI embeddings (POIs with text only), used for the
                      Swipe profiles
"""
import argparse
import csv
from pathlib import Path

import numpy as np
from sentence_transformers import SentenceTransformer

MODEL_NAME = "Qwen/Qwen3-Embedding-0.6B"
TASK_INSTRUCTION = "Given a place description, retrieve the category it best matches."
QUERY_PREFIX = f"Instruct: {TASK_INSTRUCTION}\nQuery: "

CATEGORY_EXAMPLES = {
    "nature": [
        "Ein Naturschutzgebiet mit Wäldern und Seen.",
        "Ein Park mit altem Baumbestand und Grünflächen.",
        "Ein Aussichtspunkt mit Blick auf die Landschaft.",
        "Ein geologisches oder ökologisches Naturphänomen, z. B. eine Höhle, ein Wasserfall oder ein Gletscher.",
    ],
    "art": [
        "Eine Galerie mit zeitgenössischer Kunst.",
        "Eine Skulptur oder ein Kunstwerk im öffentlichen Raum.",
        "Ein Ort, an dem das Werk eines bekannten Künstlers zu sehen ist.",
        "Ein Theater, eine Oper oder eine Bühne für darstellende Kunst.",
        "Ein Kunstmuseum mit Gemälden oder Skulpturen.",
    ],
    "history": [
        "Ein historisches Ereignis oder eine vergangene Epoche prägt den Ort.",
        "Eine historische Persönlichkeit ist eng mit dem Ort verbunden.",
        "Ein Schlachtfeld, eine Gedenkstätte oder ein Ort politischer Geschichte.",
        "Ein historisches Museum mit Ausstellungsstücken zu einer bestimmten Epoche.",
    ],
    "architecture": [
        "Ein Bauwerk mit besonderem architektonischem Stil oder ungewöhnlicher Bauform.",
        "Ein Gebäude, das für seine Fassade, Konstruktion oder Ingenieursleistung bekannt ist.",
        "Ein architektonisches Werk eines bekannten Architekten, unabhängig vom Baujahr.",
        "Ein Wahrzeichen, das primär wegen seiner baulichen Gestalt besucht wird, z. B. ein Turm oder eine Brücke.",
    ],
    "religion": [
        "Eine Kirche, Kathedrale, Moschee, Synagoge oder ein Tempel als Ort der Andacht.",
        "Ein Kloster oder eine religiöse Gemeinschaft mit spiritueller Bedeutung.",
        "Ein Wallfahrtsort oder eine Pilgerstätte.",
        "Ein Ort mit religiöser oder liturgischer Bedeutung für eine Glaubensgemeinschaft.",
    ],
    "leisure": [
        "Eine Freizeiteinrichtung wie eine Eissporthalle oder ein Kletterpark.",
        "Ein Ort für sportliche Aktivitäten oder Freizeitvergnügen.",
        "Ein Erlebnispark oder eine Anlage zum aktiven Zeitvertreib.",
    ],
    "gastronomy": [
        "Ein Restaurant, Café oder eine Bar mit kulinarischem Angebot.",
        "Ein Ort für Essen, Trinken oder Nachtleben.",
        "Eine Gaststätte oder ein Lokal mit regionaler Küche.",
    ],
    "urban_life": [
        "Eine belebte Einkaufsstraße oder ein traditioneller Markt.",
        "Ein zentraler Platz oder eine Promenade mit städtischem Flair.",
        "Ein Stadtviertel, das für seine Atmosphäre oder Straßenszene bekannt ist.",
        "Ein Ort zum Bummeln, Beobachten von Menschen oder Erleben des Alltagslebens einer Stadt.",
    ],
    "other": [
        "Eine Einrichtung, deren Beschreibung sich auf organisatorische oder administrative Fakten beschränkt, ohne kulturelle, historische oder architektonische Bedeutung zu erwähnen.",
        "Ein Ort, der primär für praktische, geschäftliche oder alltägliche Zwecke genutzt wird und keine touristische Attraktivität besitzt.",
        "Eine Institution, die anhand von Gründungsdatum, Zuständigkeit oder Organisationsstruktur beschrieben wird.",
    ],
}
DIMENSIONS = list(CATEGORY_EXAMPLES.keys())


def cos_sim(a, b):
    return float(np.dot(a, b) / (np.linalg.norm(a) * np.linalg.norm(b)))


def build_prototypes(model):
    prototypes = {}
    for dim, examples in CATEGORY_EXAMPLES.items():
        embeddings = model.encode([QUERY_PREFIX + ex for ex in examples])
        prototypes[dim] = np.mean(embeddings, axis=0)
    return prototypes


def load_text(row: dict, text_dir: Path) -> str:
    """Resolve a POI's article text via enrich_text.py's `has_extract` /
    `extract_path` columns. `extract_path` is already a path relative to the
    etl working directory (e.g. "data/interim/wiki_extracts/Q2496254.txt"),
    so it's used as-is; `text_dir` is only a fallback for filename-only values.
    """
    has_extract = row.get("has_extract", "").strip().lower() in ("true", "1")
    extract_path = row.get("extract_path", "").strip()
    if not has_extract or not extract_path:
        return ""
    path = Path(extract_path)
    if not path.exists():
        path = text_dir / path.name  # fallback if only a filename was stored
    if path.exists():
        return path.read_text(encoding="utf-8").strip()
    return ""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--in", dest="in_csv", required=True, type=Path)
    parser.add_argument("--out", dest="out_csv", required=True, type=Path)
    parser.add_argument("--config", type=Path, required=False)
    parser.add_argument("--text-dir", type=Path, default=None,
                        help="Directory of wiki extracts (fallback for text_path column)")
    parser.add_argument("--prototypes-out", type=Path, default=None)
    parser.add_argument("--embeddings-out", type=Path, default=None)
    parser.add_argument("--verbose", action="store_true")
    args = parser.parse_args()

    prototypes_out = args.prototypes_out or args.out_csv.with_name("category_prototypes.npz")
    embeddings_out = args.embeddings_out or args.out_csv.with_name("item_embeddings.npz")
    text_dir = args.text_dir or args.in_csv.parent / "wiki_extracts"

    with open(args.in_csv, newline="", encoding="utf-8") as f:
        reader = csv.DictReader(f)
        rows = list(reader)
        fieldnames = reader.fieldnames

    if args.verbose:
        print(f"Loading {MODEL_NAME} ...")
    model = SentenceTransformer(MODEL_NAME, trust_remote_code=True)

    if args.verbose:
        print("Building category prototypes ...")
    prototypes = build_prototypes(model)

    ids, item_vectors = [], []
    out_rows = []
    for row in rows:
        text = load_text(row, text_dir)
        has_text = bool(text)
        scores = {dim: None for dim in DIMENSIONS}
        top_category, gap, is_other = "", None, False

        if has_text:
            embedding = model.encode(text)
            scores = {dim: cos_sim(embedding, prototypes[dim]) for dim in DIMENSIONS}
            ranked = sorted(scores.items(), key=lambda x: x[1], reverse=True)
            top_category, gap = ranked[0][0], ranked[0][1] - ranked[1][1]
            is_other = top_category == "other"
            poi_id = row.get("wikidata") or row.get("name")
            ids.append(poi_id)
            item_vectors.append(embedding)

        out_rows.append({
            **row,
            "has_text": has_text,
            "top_category": top_category,
            "gap": round(gap, 4) if gap is not None else "",
            "is_other": is_other,
            **{dim: (round(scores[dim], 4) if scores[dim] is not None else "") for dim in DIMENSIONS},
        })

    new_fields = fieldnames + ["has_text", "top_category", "gap", "is_other"] + DIMENSIONS
    with open(args.out_csv, "w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=new_fields)
        writer.writeheader()
        writer.writerows(out_rows)

    if not item_vectors:
        raise SystemExit(
            f"No POI text resolved from {len(rows)} rows -- load_text() found nothing.\n"
            f"Checked columns: 'text', 'text_path' (relative to --text-dir={text_dir}).\n"
            f"Actual CSV columns: {fieldnames}\n"
            "Adjust load_text() to match the real schema of pois_with_text.csv."
        )

    # Prototypes: small, reused at recommendation time to project sliders
    # into the embedding space without ever loading the model again.
    proto_dims = list(prototypes.keys())
    proto_matrix = np.stack([prototypes[d] for d in proto_dims])
    np.savez(prototypes_out, dims=np.array(proto_dims), vectors=proto_matrix, model_name=MODEL_NAME)

    # Raw item embeddings: reused later for swipe-based (Rocchio) user vectors.
    np.savez(embeddings_out, ids=np.array(ids), vectors=np.stack(item_vectors), model_name=MODEL_NAME)

    n_other = sum(r["is_other"] for r in out_rows)
    n_text = sum(r["has_text"] for r in out_rows)
    print(f"{len(out_rows)} POIs, {n_text} with text, {n_other} flagged as 'other'")
    print(f"Wrote {args.out_csv}, {prototypes_out}, {embeddings_out}")


if __name__ == "__main__":
    main()