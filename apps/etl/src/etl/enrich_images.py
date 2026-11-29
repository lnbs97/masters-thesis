"""ETL stage 11: fetch Wikimedia Commons images and their TASL metadata (title,
author, source, license) for the POIs that survived filtering.

For each POI (by Wikidata QID):
  1. Collect candidate Commons files from the P18 (image) claim on Wikidata.
  2. Fetch their license, author, date and size from the Commons API and keep
     the first one with an open license and sufficient size.
  3. For POIs still without an image, use the images embedded in the POI's
     Wikipedia article (resolved by enrich_meta.py), with the same checks and
     a filename filter for logos, icons, maps and floor plans.

The output is a separate CSV, one row per (wikidata_id, image), joined with
the POIs at import time. Only an identifier and the metadata are stored; the
images are hotlinked via Commons' Special:FilePath (see hotlink_url()).
"""
import argparse
import csv
import html
import json
import re
import time
from pathlib import Path

import requests

USER_AGENT = "Swipesight-ETL/1.0 (hello@swipesight.de)"
WIKIDATA_GRAPHQL_URL = "https://www.wikidata.org/w/api.php?action=wbgraphql&format=json"
COMMONS_API_URL = "https://commons.wikimedia.org/w/api.php"
WIKIPEDIA_API_URL = "https://{wiki}.wikipedia.org/w/api.php"
HEADERS = {"User-Agent": USER_AGENT, "Content-Type": "application/json"}

BATCH_SIZE = 50
MAX_CANDIDATES_PER_POI = 4
# substrings of the license name (case-insensitive); "cc by" covers "cc by-sa"
ALLOWED_LICENSES = [
    "cc by", "cc-by", "public domain", "cc0",
    "fal", "free art license", "gfdl",
]

# filenames of article images that are not photos of the POI (best effort)
ARTICLE_IMAGE_NOISE = re.compile(
    r"(\.svg$|logo|icon|wappen|flagge|flag_of|lagekarte|stadtplan|bauplan|"
    r"lageplan|grundriss|[_ -]karte|^karte|map|ortsschild|commons-?logo|"
    r"wiki(source|news|pedia|books|voyage|data|quote)-?logo|symbol|"
    r"pictogram|red_pog|blue_pog|pin\.|marker)",
    re.IGNORECASE,
)
MAX_ARTICLE_IMAGE_CANDIDATES = 6


def hotlink_url(filename: str, width: int = 800) -> str:
    """Self-resizing hotlink via Commons' Special:FilePath redirect, instead
    of hand-computing the MD5 hash directory under upload.wikimedia.org."""
    return f"https://commons.wikimedia.org/wiki/Special:FilePath/{filename}?width={width}"


def clean_text(raw_text: str) -> str:
    if not raw_text:
        return "Unknown"
    text = html.unescape(raw_text)
    text = re.sub(r"<[^>]+>", "", text)
    text = re.sub(r"\(original text:.*?\)", "", text, flags=re.IGNORECASE)
    text = re.sub(r"\(original upload date\)", "", text, flags=re.IGNORECASE)
    text = re.sub(r"at \w+ Wikipedia", "", text, flags=re.IGNORECASE)
    text = re.sub(r"[\r\n\t]+", " ", text)
    text = re.sub(r"\s+", " ", text).replace("\xa0", " ").strip()
    return text or "Unknown"


def is_license_allowed(license_name: str) -> bool:
    if not license_name or license_name == "Unknown":
        return False
    return any(allowed in license_name.lower() for allowed in ALLOWED_LICENSES)


def get_best_license(extmetadata: dict) -> str:
    raw_short = extmetadata.get("LicenseShortName", {}).get("value", "Unknown")
    raw_long = extmetadata.get("License", {}).get("value", "Unknown")
    combined = f"{clean_text(raw_short)} {clean_text(raw_long)}".lower()

    if "public domain" in combined or "cc0" in combined:
        return "Public Domain"

    match = re.search(r"(cc[\s\-]?by[\s\-]?(?:sa)?[\s\-]?\d?\.\d?)", combined)
    if match:
        best = match.group(1).upper()
        return best.replace("CC-BY", "CC BY").replace("BY SA", "BY-SA").replace("BYSA", "BY-SA")

    return clean_text(raw_short)


def fetch_filenames_via_graphql(wikidata_ids: list) -> dict:
    """Batch-fetch P18 (image) candidate filenames per QID."""
    parts = []
    for idx, qid in enumerate(wikidata_ids):
        parts.append(f'''
        req_{idx}: item(id: "{qid}") {{
          id
          statements(propertyId: "P18") {{
            value {{ ... on CommonsMediaValue {{ content }} }}
          }}
        }}
        ''')
    query = "query {\n" + "\n".join(parts) + "\n}"
    response = requests.post(WIKIDATA_GRAPHQL_URL, json={"query": query}, headers=HEADERS, timeout=30)
    if response.status_code != 200:
        print(f"GraphQL HTTP error: {response.status_code} - {response.text[:200]}")
        return {}

    data = response.json()
    result = {}
    for item in (data.get("data") or {}).values():
        if not item:
            continue
        candidates = []
        for stmt in item.get("statements", []):
            content = (stmt.get("value") or {}).get("content")
            if content:
                candidates.append(content)
            if len(candidates) >= MAX_CANDIDATES_PER_POI:
                break
        if candidates:
            result[item["id"]] = candidates
    return result


def fetch_metadata_via_commons(filenames: list) -> dict:
    result = {}
    for i in range(0, len(filenames), 50):
        chunk = filenames[i:i + 50]
        titles = [f"File:{name}" for name in chunk]
        params = {"action": "query", "prop": "imageinfo", "iiprop": "extmetadata|size",
                  "titles": "|".join(titles), "format": "json"}
        response = requests.get(COMMONS_API_URL, params=params, headers=HEADERS, timeout=30)
        pages = response.json().get("query", {}).get("pages", {})
        for page in pages.values():
            title = page.get("title", "")
            if ":" in title:
                title = title.split(":", 1)[1]
            normalized = title.replace("_", " ")
            imageinfo = (page.get("imageinfo") or [{}])[0]
            extmeta = imageinfo.get("extmetadata", {})
            result[normalized] = {
                "author": clean_text(extmeta.get("Artist", {}).get("value", "Unknown")),
                "license": clean_text(get_best_license(extmeta)),
                "date": clean_text(extmeta.get("DateTimeOriginal", {}).get("value")
                                    or extmeta.get("DateTime", {}).get("value", "Unknown")),
                "width": imageinfo.get("width", 0),
                "height": imageinfo.get("height", 0),
            }
    return result


def load_resolved_articles(meta_cache_path: Path) -> dict:
    """QID -> (wiki_code, article_title) for every QID enrich_meta.py already
    resolved to an article. Local copy of the same helper in enrich_text.py --
    kept separate on purpose, see that module's docstring."""
    if not meta_cache_path.exists():
        return {}
    cache = json.loads(meta_cache_path.read_text(encoding="utf-8"))
    out = {}
    for qid, entry in cache.items():
        if entry.get("has_article") and "article_wiki" in entry and "article_title" in entry:
            out[qid] = (entry["article_wiki"], entry["article_title"])
    return out


def is_probable_photo(filename: str) -> bool:
    return not ARTICLE_IMAGE_NOISE.search(filename)


def fetch_article_images(wiki: str, title: str) -> list:
    """Probable photos embedded in one Wikipedia article. One request per
    article, since imlimit is shared across all titles of a batched request."""
    api = WIKIPEDIA_API_URL.format(wiki=wiki)
    params = {"action": "query", "titles": title, "prop": "images",
              "imlimit": "max", "format": "json"}
    filenames = []
    while True:
        response = requests.get(api, params=params, headers=HEADERS, timeout=30)
        if response.status_code != 200:
            break
        data = response.json()
        for page in data.get("query", {}).get("pages", {}).values():
            for im in page.get("images", []):
                name = im["title"].split(":", 1)[1]
                if is_probable_photo(name):
                    filenames.append(name)
        if "continue" in data:
            params["imcontinue"] = data["continue"]["imcontinue"]
            time.sleep(0.2)
        else:
            break
    return filenames[:MAX_ARTICLE_IMAGE_CANDIDATES]


def pick_best(candidates: list, metadata_map: dict):
    """Prefer an allowed-license image with good dimensions; fall back to
    the first allowed-license image regardless of size."""
    fallback = None
    for filename in candidates:
        meta = metadata_map.get(filename.replace("_", " "))
        if not meta or meta["height"] == 0 or not is_license_allowed(meta["license"]):
            continue
        if fallback is None:
            fallback = (filename, meta)
        w, h = meta["width"], meta["height"]
        if w >= 600 and h >= 600 and 0.65 <= w / h <= 1.6:
            return filename, meta
    return fallback if fallback else (None, None)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--in", dest="in_csv", required=True, type=Path)
    parser.add_argument("--out", dest="out_csv", required=True, type=Path)
    parser.add_argument("--cache", required=True, type=Path)
    parser.add_argument("--meta-cache", required=True, type=Path,
                        help="Read-only: enrich_meta.py's QID -> resolved article cache, "
                             "used to fall back to the Wikipedia article's own images "
                             "when Wikidata has no P18.")
    parser.add_argument("--wikipedia-cache", required=True, type=Path,
                        help="Cache for images sourced from the Wikipedia article body "
                             "(fallback for POIs with no Wikidata P18).")
    parser.add_argument("--config", type=Path, required=False)
    parser.add_argument("--retry-empty", action="store_true",
                        help="Also re-fetch QIDs previously cached as having no "
                             "usable image (e.g. after widening ALLOWED_LICENSES), for "
                             "both --cache and --wikipedia-cache.")
    parser.add_argument("--verbose", action="store_true")
    args = parser.parse_args()

    with open(args.in_csv, newline="", encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    wikidata_ids = sorted({r["wikidata"] for r in rows if r.get("wikidata")})

    cache = {}
    if args.cache.exists():
        cache = json.loads(args.cache.read_text(encoding="utf-8"))
        if args.verbose:
            print(f"Loaded {len(cache)} cached image entries")

    todo = [qid for qid in wikidata_ids
            if qid not in cache or (args.retry_empty and not cache.get(qid))]
    if args.verbose:
        n_retry = sum(1 for qid in todo if qid in cache)
        print(f"{len(wikidata_ids)} POIs total, {len(todo)} to fetch "
              f"({n_retry} of them previously cached as empty)")

    for i in range(0, len(todo), BATCH_SIZE):
        batch = todo[i:i + BATCH_SIZE]
        if args.verbose:
            print(f"Batch {i}-{i + len(batch)} / {len(todo)}")

        filenames_map = fetch_filenames_via_graphql(batch)
        all_candidates = sorted({fn for cands in filenames_map.values() for fn in cands})
        metadata_map = fetch_metadata_via_commons(all_candidates) if all_candidates else {}

        for qid in batch:
            filename, meta = pick_best(filenames_map.get(qid, []), metadata_map)
            cache[qid] = None if filename is None else {"filename": filename.replace(" ", "_"), **meta}

        args.cache.write_text(json.dumps(cache, ensure_ascii=False, indent=2), encoding="utf-8")
        time.sleep(1)  # be polite to the API

    # --- Wikipedia-article fallback: only for POIs Wikidata gave no image for ---
    resolved_articles = load_resolved_articles(args.meta_cache)

    wp_cache = {}
    if args.wikipedia_cache.exists():
        wp_cache = json.loads(args.wikipedia_cache.read_text(encoding="utf-8"))
        if args.verbose:
            print(f"Loaded {len(wp_cache)} cached Wikipedia-article image entries")

    gap_qids = [qid for qid in wikidata_ids
                if not cache.get(qid) and qid in resolved_articles
                and (qid not in wp_cache or (args.retry_empty and not wp_cache.get(qid)))]
    if args.verbose:
        n_no_article = sum(1 for qid in wikidata_ids
                            if not cache.get(qid) and qid not in resolved_articles)
        print(f"{len(gap_qids)} POIs with no Wikidata image have a resolved Wikipedia "
              f"article to check ({n_no_article} more have no image and no article either)")

    for n, qid in enumerate(gap_qids, 1):
        wiki, title = resolved_articles[qid]
        candidates = fetch_article_images(wiki, title)
        metadata_map = fetch_metadata_via_commons(candidates) if candidates else {}
        filename, meta = pick_best(candidates, metadata_map)
        wp_cache[qid] = None if filename is None else {"filename": filename.replace(" ", "_"), **meta}

        if args.verbose and n % 25 == 0:
            print(f"Wikipedia-article images {n}/{len(gap_qids)}")
        if n % 25 == 0:
            args.wikipedia_cache.write_text(json.dumps(wp_cache, ensure_ascii=False, indent=2),
                                             encoding="utf-8")
        time.sleep(0.3)  # be polite to the API

    if gap_qids:
        args.wikipedia_cache.write_text(json.dumps(wp_cache, ensure_ascii=False, indent=2),
                                         encoding="utf-8")

    with open(args.out_csv, "w", newline="", encoding="utf-8") as f:
        writer = csv.writer(f)
        writer.writerow(["wikidata_id", "rank", "source", "commons_filename",
                          "hotlink_url", "author", "license", "date", "width", "height"])
        n_with_image = 0
        n_from_article = 0
        for qid in wikidata_ids:
            entry = cache.get(qid)
            source = "wikidata_p18"
            if not entry:
                entry = wp_cache.get(qid)
                source = "wikipedia_article"
            if not entry:
                continue
            n_with_image += 1
            n_from_article += source == "wikipedia_article"
            writer.writerow([
                qid, 1, source, entry["filename"],
                hotlink_url(entry["filename"]),
                entry["author"], entry["license"], entry["date"],
                entry["width"], entry["height"],
            ])

    print(f"{n_with_image} / {len(wikidata_ids)} POIs got a usable image "
          f"({n_from_article} from the Wikipedia article body; "
          f"no allowed-license image found for the rest)")


if __name__ == "__main__":
    main()
