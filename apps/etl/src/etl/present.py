"""ETL stage 12: build the presentation-ready CSV for surviving POIs.

Currently implements: display-name resolution from OSM tags via a
prioritized fallback chain, since `name` is often missing for smaller POIs
(the "Geheimtipps") that only exist as an address + an unnamed building
outline.

Extends pois_final.csv (stage 10 output). Planned but not yet implemented:
joining pois_images.csv (stage 11), locality/address formatting.
"""
import argparse
import csv
import json
from pathlib import Path

NAME_TAG_PRIORITY = ["name", "official_name", "alt_name", "short_name", "loc_name", "old_name"]


def resolve_display_name(tags: dict) -> str:
    """Try name-ish tags in priority order; fall back to street + housenumber."""
    for tag in NAME_TAG_PRIORITY:
        value = (tags.get(tag) or "").strip()
        if value:
            return value

    street = (tags.get("addr:street") or "").strip()
    housenumber = (tags.get("addr:housenumber") or "").strip()
    if street and housenumber:
        return f"{street} {housenumber}"
    if street:
        return street

    return ""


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

    n_fallback = 0
    missing = []
    for row in rows:
        tags = json.loads(row["tags"]) if row.get("tags") else {}
        display_name = resolve_display_name(tags)
        if not display_name:
            missing.append(row.get("wikidata", "?"))
        elif display_name != (tags.get("name") or ""):
            n_fallback += 1
        row["display_name"] = display_name

    out_fields = fieldnames if "display_name" in fieldnames else fieldnames + ["display_name"]
    with open(args.out_csv, "w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=out_fields)
        writer.writeheader()
        writer.writerows(rows)

    print(f"{len(rows)} POIs: {n_fallback} used a fallback tag, {len(missing)} got no name at all")
    if missing and args.verbose:
        print(f"No usable name: {missing[:20]}{' ...' if len(missing) > 20 else ''}")


if __name__ == "__main__":
    main()
