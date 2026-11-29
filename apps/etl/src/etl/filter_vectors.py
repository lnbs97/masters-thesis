"""ETL stage 10: drop POIs the current (Tier-2-only) recommender can't use.

Deliberate MVP scope decision (thesis section 3.1 / 6.2), not silent data
loss -- kept as its own named step so it's easy to see, quantify, and revert:

  - has_text == False : no Wikipedia extract -> no embedding was computed.
    Revert once a Tier-1 (OSM-tag-based) fallback vector exists for these.
  - is_other == True   : classified as non-touristic / administrative content.

`pois_with_vectors.csv` (the stage 9 output) is left untouched as the full
diagnostic artifact; this stage only produces the narrower "usable POIs" set
that stage 11 (present) and the DB import build on.
"""
import argparse
import csv
from pathlib import Path


def is_true(value: str) -> bool:
    return (value or "").strip().lower() == "true"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--in", dest="in_csv", required=True, type=Path)
    parser.add_argument("--out", dest="out_csv", required=True, type=Path)
    parser.add_argument("--config", type=Path, required=False)
    parser.add_argument("--verbose", action="store_true")
    args = parser.parse_args()

    with open(args.in_csv, newline="", encoding="utf-8") as f:
        reader = csv.DictReader(f)
        rows = list(reader)
        fieldnames = reader.fieldnames

    n_no_text = sum(1 for r in rows if not is_true(r.get("has_text")))
    n_other = sum(1 for r in rows if is_true(r.get("has_text")) and is_true(r.get("is_other")))
    kept = [r for r in rows if is_true(r.get("has_text")) and not is_true(r.get("is_other"))]

    with open(args.out_csv, "w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=fieldnames)
        writer.writeheader()
        writer.writerows(kept)

    print(
        f"{len(rows)} -> {len(kept)} POIs kept "
        f"({n_no_text} dropped: no embedding, {n_other} dropped: flagged 'other')"
    )
    if args.verbose:
        pct = 100 * len(kept) / len(rows) if rows else 0
        print(f"Retention: {pct:.1f}%")


if __name__ == "__main__":
    main()
