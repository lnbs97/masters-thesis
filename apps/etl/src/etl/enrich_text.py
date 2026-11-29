"""Text enrichment stage of the ETL pipeline.

Fetches the plain-text Wikipedia lead section for every POI with an article
resolved in meta_cache.json and stores it as one file per QID:

    <text-dir>/<QID>.txt    lead section
    <index>                 JSON, QID -> {wiki, title, chars, fetched}

The text is kept out of meta_cache.json, which is rewritten on every
checkpoint. The embeddings are computed later (vectorize.py).

Usage:
    python -m etl.enrich_text --in pois.csv --meta-cache meta_cache.json \
        --text-dir wiki_extracts --index wiki_extracts_index.json --out pois_with_text.csv
"""

from __future__ import annotations

import argparse
import ast
import json
import logging
import time
from pathlib import Path
from typing import Any, Iterator

import pandas as pd
import requests

logger = logging.getLogger("enrich_text")

# ---------------------------------------------------------------------------
# Constants
# ---------------------------------------------------------------------------

USER_AGENT = "swipesight-etl/0.1 (masterthesis TTDP; contact: hello@swipesight.de)"

WIKIPEDIA_API = "https://{wiki}.wikipedia.org/w/api.php"

EXTRACT_CHUNK = 20            # titles per prop=extracts call
MAX_EXTRACT_CHARS = 4000      # cap per article

RETRYABLE_STATUS = {429, 502, 503, 504}
MAX_RETRIES = 3
BACKOFF_BASE_SECONDS = 2.0


# ---------------------------------------------------------------------------
# Small helpers (as in enrich_meta.py)
# ---------------------------------------------------------------------------

def parse_tags(raw: Any) -> dict:
    if isinstance(raw, dict):
        return raw
    if not isinstance(raw, str) or not raw:
        return {}
    try:
        val = ast.literal_eval(raw)
        return val if isinstance(val, dict) else {}
    except (ValueError, SyntaxError):
        return {}


def chunked(seq: list, size: int) -> Iterator[list]:
    for i in range(0, len(seq), size):
        yield seq[i:i + size]


def make_session() -> requests.Session:
    s = requests.Session()
    s.headers.update({"User-Agent": USER_AGENT})
    return s


def _get_with_backoff(
        session: requests.Session, url: str, *, params: dict | None = None, timeout: int = 30
) -> requests.Response:
    last_exc: requests.RequestException | None = None
    for attempt in range(1, MAX_RETRIES + 1):
        try:
            r = session.get(url, params=params, timeout=timeout)
        except requests.RequestException as exc:
            last_exc = exc
            wait = BACKOFF_BASE_SECONDS * (2 ** (attempt - 1))
            logger.warning("connection error for %s (%s); retry %d/%d in %.0fs",
                           url, exc, attempt, MAX_RETRIES, wait)
            time.sleep(wait)
            continue
        if r.status_code in RETRYABLE_STATUS and attempt < MAX_RETRIES:
            wait = BACKOFF_BASE_SECONDS * (2 ** (attempt - 1))
            logger.warning("HTTP %d from %s; retry %d/%d in %.0fs",
                           r.status_code, r.url, attempt, MAX_RETRIES, wait)
            time.sleep(wait)
            continue
        return r
    assert last_exc is not None
    raise last_exc


# ---------------------------------------------------------------------------
# meta_cache.json lookup (read-only)
# ---------------------------------------------------------------------------

def load_resolved_articles(meta_cache_path: Path) -> dict[str, tuple[str, str]]:
    """QID -> (wiki_code, title) for every QID that enrich_meta.py already
    resolved to an article. Returns {} if the cache doesn't exist yet --
    caller should tell the user to run enrich_meta.py first."""
    if not meta_cache_path.exists():
        return {}
    cache = json.loads(meta_cache_path.read_text(encoding="utf-8"))
    out: dict[str, tuple[str, str]] = {}
    for qid, entry in cache.items():
        if entry.get("has_article") and "article_wiki" in entry and "article_title" in entry:
            out[qid] = (entry["article_wiki"], entry["article_title"])
    return out


# ---------------------------------------------------------------------------
# Fetcher
# ---------------------------------------------------------------------------

def fetch_extracts(
        titles_by_wiki: dict[str, list[str]], session: requests.Session
) -> dict[tuple[str, str], str]:
    """Plain-text lead section per (wiki, title). exlimit=max is needed for
    more than one title per call. A failed chunk is skipped."""
    out: dict[tuple[str, str], str] = {}
    for wiki, titles in titles_by_wiki.items():
        api = WIKIPEDIA_API.format(wiki=wiki)
        for chunk in chunked(sorted(set(titles)), EXTRACT_CHUNK):
            params = {
                "action": "query",
                "prop": "extracts",
                "exintro": True,
                "explaintext": True,
                "exlimit": "max",
                "titles": "|".join(chunk),
                "format": "json",
            }
            try:
                r = _get_with_backoff(session, api, params=params)
                r.raise_for_status()
                pages = r.json().get("query", {}).get("pages", {})
            except requests.RequestException as exc:
                logger.warning("extract fetch failed for %d titles on %swiki "
                               "(%s): %s", len(chunk), wiki, chunk[:3], exc)
                continue
            except ValueError as exc:
                logger.warning("extract response for %d titles on %swiki "
                               "was not valid JSON: %s", len(chunk), wiki, exc)
                continue
            for page in pages.values():
                title = page.get("title")
                extract = page.get("extract")
                if title is not None and extract:
                    out[(wiki, title)] = extract[:MAX_EXTRACT_CHARS].strip()
    return out


# ---------------------------------------------------------------------------
# Index (metadata-only cache, no article text)
# ---------------------------------------------------------------------------

def load_index(path: Path) -> dict[str, dict]:
    if path.exists():
        try:
            return json.loads(path.read_text(encoding="utf-8"))
        except json.JSONDecodeError:
            return {}
    return {}


def save_index(path: Path, index: dict[str, dict]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(index, ensure_ascii=False, indent=0), encoding="utf-8")


def text_path(text_dir: Path, qid: str) -> Path:
    return text_dir / f"{qid}.txt"


# ---------------------------------------------------------------------------
# Driver
# ---------------------------------------------------------------------------

def enrich(
        df: pd.DataFrame,
        meta_cache_path: Path,
        text_dir: Path,
        index_path: Path,
        *,
        sleep: float = 0.1,
        refresh: bool = False,
        limit: int | None = None,
) -> pd.DataFrame:
    session = make_session()
    index = {} if refresh else load_index(index_path)
    resolved = load_resolved_articles(meta_cache_path)
    if not resolved:
        logger.warning("no resolved articles found in %s -- run enrich_meta.py first",
                        meta_cache_path)

    tags = df["tags"].apply(parse_tags)
    qid_of_row: list[str | None] = []
    for i in range(len(df)):
        qid = tags.iloc[i].get("wikidata") or df.iloc[i].get("wikidata")
        qid_of_row.append(qid if isinstance(qid, str) and qid.startswith("Q") else None)

    all_qids = [q for q in dict.fromkeys(qid_of_row) if q and q in resolved]
    if limit is not None:
        all_qids = all_qids[:limit]

    # done = in the index and the text file exists
    todo = [q for q in all_qids
            if q not in index or not text_path(text_dir, q).exists()]
    logger.info("%d Q-IDs with a resolved article, %d need an extract fetch (%d already cached).",
                len(all_qids), len(todo), len(all_qids) - len(todo))

    titles_by_wiki: dict[str, list[str]] = {}
    for qid in todo:
        wiki, title = resolved[qid]
        titles_by_wiki.setdefault(wiki, []).append(title)

    extracts = fetch_extracts(titles_by_wiki, session) if titles_by_wiki else {}

    text_dir.mkdir(parents=True, exist_ok=True)
    n_written = 0
    for n, qid in enumerate(todo, 1):
        wiki, title = resolved[qid]
        text = extracts.get((wiki, title))
        if text:
            text_path(text_dir, qid).write_text(text, encoding="utf-8")
            index[qid] = {
                "wiki": wiki, "title": title, "chars": len(text),
                "fetched": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
            }
            n_written += 1
        time.sleep(sleep)
        if n % 50 == 0:
            logger.info("fetched extracts %d/%d", n, len(todo))
            save_index(index_path, index)

    save_index(index_path, index)

    still_missing = [q for q in todo if q not in index]
    if still_missing:
        examples = ", ".join(still_missing[:10])
        logger.warning("%d/%d extract fetch(es) still failing after this run: %s%s",
                       len(still_missing), len(todo), examples,
                       " ..." if len(still_missing) > 10 else "")

    # --- merge onto the dataframe: presence flag + char count + path only,
    # never the text itself, so the CSV stays small and diffable ---
    out = df.copy()
    out["has_extract"] = [q in index if q else False for q in qid_of_row]
    out["extract_chars"] = [index.get(q, {}).get("chars") if q else None for q in qid_of_row]
    out["extract_path"] = [
        str(text_path(text_dir, q)) if q and q in index else None for q in qid_of_row
    ]
    logger.info("wrote %d new extract(s) to %s", n_written, text_dir)
    return out


def _setup_logging(log_file: str | None, verbose: bool) -> None:
    logger.setLevel(logging.DEBUG)
    fmt = logging.Formatter("%(asctime)s %(levelname)-7s %(message)s", "%H:%M:%S")

    console = logging.StreamHandler()
    console.setFormatter(fmt)
    console.setLevel(logging.DEBUG if verbose else logging.INFO)
    logger.addHandler(console)

    if log_file:
        fh = logging.FileHandler(log_file, encoding="utf-8")
        fh.setFormatter(fmt)
        fh.setLevel(logging.DEBUG)
        logger.addHandler(fh)


def main() -> None:
    ap = argparse.ArgumentParser(description="Fetch Wikipedia lead-paragraph extracts for POIs.")
    ap.add_argument("--in", dest="infile", required=True)
    ap.add_argument("--out", dest="outfile", required=True)
    ap.add_argument("--meta-cache", default="data/interim/meta_cache.json",
                    help="Read-only: reuses the article wiki/title already "
                         "resolved by enrich_meta.py.")
    ap.add_argument("--text-dir", default="data/interim/wiki_extracts",
                    help="One .txt file per Q-ID is written here.")
    ap.add_argument("--index", default="data/interim/wiki_extracts_index.json",
                    help="Metadata-only resume index (no article text).")
    ap.add_argument("--sleep", type=float, default=0.1)
    ap.add_argument("--refresh", action="store_true",
                    help="Ignore the index and refetch everything.")
    ap.add_argument("--limit", type=int, default=None)
    ap.add_argument("--log-file", default="enrich_text.log")
    ap.add_argument("--verbose", action="store_true")
    args = ap.parse_args()

    _setup_logging(args.log_file or None, args.verbose)

    df = pd.read_csv(args.infile)
    enriched = enrich(
        df, Path(args.meta_cache), Path(args.text_dir), Path(args.index),
        sleep=args.sleep, refresh=args.refresh, limit=args.limit,
    )
    enriched.to_csv(args.outfile, index=False)

    have = enriched["has_extract"].sum()
    print(f"\nWrote {len(enriched)} rows -> {args.outfile}")
    print(f"extracts present: {have}/{len(enriched)}")
    if args.log_file:
        print(f"Diagnostics for any failed fetches: {args.log_file}")


if __name__ == "__main__":
    main()
