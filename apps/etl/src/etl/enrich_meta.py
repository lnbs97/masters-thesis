"""Metadata enrichment stage of the ETL pipeline.

For every POI with a Wikidata QID, fetch the signals that the scoring stage
(classify.py) uses:

    sitelinks       number of Wikipedia language versions
    article_chars   byte length of the Wikipedia article (dewiki, else enwiki)
    pageviews       pageviews of the article over the last 12 complete months
    commons_images  files in the POI's Commons category (optional, --with-commons)

Results are cached per QID and per metric, so a rerun only fetches what is
missing or failed before (--refresh ignores the cache). A failed request
leaves the metric unset and the run continues.

Usage:
    python -m etl.enrich_meta --in 04_dedup.csv --out 05_meta.csv --cache meta_cache.json
"""

from __future__ import annotations

import argparse
import ast
import json
import logging
import time
import urllib.parse
from datetime import date, timedelta
from pathlib import Path
from typing import Any, Iterable, Iterator

import pandas as pd
import requests

logger = logging.getLogger("enrich_meta")

# ---------------------------------------------------------------------------
# Constants
# ---------------------------------------------------------------------------

# Wikimedia asks for a descriptive User-Agent with a contact
USER_AGENT = "swipesight-etl/0.1 (masterthesis TTDP; contact: hello@swipesight.de)"

WIKIDATA_API = "https://www.wikidata.org/w/api.php"
WIKIPEDIA_API = "https://{wiki}.wikipedia.org/w/api.php"
COMMONS_API = "https://commons.wikimedia.org/w/api.php"
PAGEVIEWS_REST = (
    "https://wikimedia.org/api/rest_v1/metrics/pageviews/per-article/"
    "{project}/all-access/user/{title}/monthly/{start}/{end}"
)

WIKI_PREFERENCE = ("dewiki", "enwiki")  # order in which we pick the article
WBGETENTITIES_CHUNK = 50                # max entity IDs per Wikidata API call
PROP_INFO_CHUNK = 50                    # max titles per prop=info call
PAGEVIEW_MONTHS = 12                    # trailing window summed into `pageviews`
COMMONS_FILE_CAP = 500                  # stop counting category files past this

# retried with exponential backoff; other status codes go to the caller
RETRYABLE_STATUS = {429, 502, 503, 504}
MAX_RETRIES = 3
BACKOFF_BASE_SECONDS = 2.0


# ---------------------------------------------------------------------------
# Small helpers
# ---------------------------------------------------------------------------

def parse_tags(raw: Any) -> dict:
    """Parse the stringified tags dict; return {} on anything unexpected."""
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


def trailing_month_range(months: int) -> tuple[str, str]:
    """Return (start, end) as YYYYMMDD00 for the last `months` complete months."""
    today = date.today()
    first_of_this_month = today.replace(day=1)
    end = first_of_this_month - timedelta(days=1)          # last day of prev month
    start = first_of_this_month
    for _ in range(months):
        start = (start - timedelta(days=1)).replace(day=1)  # step back one month
    return start.strftime("%Y%m%d") + "00", end.strftime("%Y%m%d") + "00"


def make_session() -> requests.Session:
    s = requests.Session()
    s.headers.update({"User-Agent": USER_AGENT})
    return s


def _get_with_backoff(
        session: requests.Session, url: str, *, params: dict | None = None, timeout: int = 30
) -> requests.Response:
    """GET with exponential backoff on connection errors and RETRYABLE_STATUS.
    Other status codes (e.g. 404 = no pageviews) are returned as they are."""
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
# Fetchers
# ---------------------------------------------------------------------------

def fetch_sitelinks(qids: list[str], session: requests.Session) -> dict[str, dict]:
    """{'sitelinks': int, 'titles': {wiki: title}} per QID, in batches.
    QIDs of a failed batch are missing from the result."""
    out: dict[str, dict] = {}
    for chunk in chunked(qids, WBGETENTITIES_CHUNK):
        params = {
            "action": "wbgetentities",
            "ids": "|".join(chunk),
            "props": "sitelinks",
            "format": "json",
        }
        try:
            r = _get_with_backoff(session, WIKIDATA_API, params=params)
            r.raise_for_status()
            entities = r.json().get("entities", {})
        except requests.RequestException as exc:
            logger.warning("sitelinks fetch failed for %d QIDs (%s): %s",
                           len(chunk), chunk[:3], exc)
            continue
        except ValueError as exc:
            logger.warning("sitelinks response for %d QIDs was not valid JSON: %s",
                           len(chunk), exc)
            continue
        for qid in chunk:
            ent = entities.get(qid, {})
            sitelinks = ent.get("sitelinks", {}) or {}
            titles = {wiki: sl["title"]
                      for wiki, sl in sitelinks.items()
                      if isinstance(sl, dict) and "title" in sl}
            out[qid] = {"sitelinks": len(sitelinks), "titles": titles}
    return out


def pick_article(titles: dict[str, str]) -> tuple[str, str] | None:
    """Choose (wiki_code, title) by WIKI_PREFERENCE, e.g. ('de', 'Rheinturm')."""
    for wiki in WIKI_PREFERENCE:
        if wiki in titles:
            return wiki.replace("wiki", ""), titles[wiki]
    return None


def fetch_article_lengths(
        titles_by_wiki: dict[str, list[str]], session: requests.Session
) -> dict[tuple[str, str], int]:
    """
    Byte length per (wiki_code, title) via prop=info. Batched per wiki.
    `titles_by_wiki` maps wiki_code ('de', 'en') -> list of titles.
    A chunk that fails outright is skipped, not fatal -- see fetch_sitelinks.
    """
    out: dict[tuple[str, str], int] = {}
    for wiki, titles in titles_by_wiki.items():
        api = WIKIPEDIA_API.format(wiki=wiki)
        for chunk in chunked(sorted(set(titles)), PROP_INFO_CHUNK):
            params = {
                "action": "query",
                "prop": "info",
                "titles": "|".join(chunk),
                "format": "json",
            }
            try:
                r = _get_with_backoff(session, api, params=params)
                r.raise_for_status()
                pages = r.json().get("query", {}).get("pages", {})
            except requests.RequestException as exc:
                logger.warning("article length fetch failed for %d titles on %swiki "
                               "(%s): %s", len(chunk), wiki, chunk[:3], exc)
                continue
            except ValueError as exc:
                logger.warning("article length response for %d titles on %swiki "
                               "was not valid JSON: %s", len(chunk), wiki, exc)
                continue
            # Titles may be normalized by the API; map back via 'title'.
            for page in pages.values():
                title = page.get("title")
                length = page.get("length")
                if title is not None and length is not None:
                    out[(wiki, title)] = int(length)
    return out


def fetch_pageviews(
        wiki: str, title: str, start: str, end: str, session: requests.Session
) -> int | None:
    """Sum monthly pageviews over [start, end]. Returns None on a network
    failure or unexpected HTTP status (retryable next run -- see the warning
    logged for the actual status/response, use --log-file/--verbose to see
    it), 0 on 404 (article exists but the REST API has no pageview data for
    it -- a legitimate, cacheable zero, not a failure)."""
    project = f"{wiki}.wikipedia"
    encoded = urllib.parse.quote(title.replace(" ", "_"), safe="")
    url = PAGEVIEWS_REST.format(project=project, title=encoded, start=start, end=end)
    try:
        r = _get_with_backoff(session, url)
    except requests.RequestException as exc:
        logger.warning("pageviews request failed for %r after retries (%s): %s",
                       title, url, exc)
        return None

    if r.status_code == 404:
        logger.debug("pageviews 404 (no data) for %r -> treating as 0", title)
        return 0
    if not r.ok:
        logger.warning("pageviews HTTP %d for %r (%s): %s",
                       r.status_code, title, url, r.text[:300])
        return None
    try:
        items = r.json().get("items", [])
    except ValueError as exc:
        logger.warning("pageviews response for %r was not valid JSON: %s", title, exc)
        return None
    return sum(int(i.get("views", 0)) for i in items)


def fetch_commons_count(category: str, session: requests.Session) -> int | None:
    """Count files in a Commons category (capped at COMMONS_FILE_CAP)."""
    cat = category if category.startswith("Category:") else f"Category:{category}"
    total, cont = 0, None
    try:
        while True:
            params = {
                "action": "query", "list": "categorymembers",
                "cmtitle": cat, "cmtype": "file", "cmlimit": "500",
                "format": "json",
            }
            if cont:
                params["cmcontinue"] = cont
            r = _get_with_backoff(session, COMMONS_API, params=params)
            r.raise_for_status()
            data = r.json()
            total += len(data.get("query", {}).get("categorymembers", []))
            if total >= COMMONS_FILE_CAP or "continue" not in data:
                break
            cont = data["continue"]["cmcontinue"]
        return min(total, COMMONS_FILE_CAP)
    except requests.RequestException as exc:
        logger.warning("commons fetch failed for %r: %s", cat, exc)
        return None
    except ValueError as exc:
        logger.warning("commons response for %r was not valid JSON: %s", cat, exc)
        return None


# ---------------------------------------------------------------------------
# Cache
# ---------------------------------------------------------------------------

def load_cache(path: Path) -> dict[str, dict]:
    if path.exists():
        try:
            return json.loads(path.read_text(encoding="utf-8"))
        except json.JSONDecodeError:
            return {}
    return {}


def save_cache(path: Path, cache: dict[str, dict]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(cache, ensure_ascii=False, indent=0),
                    encoding="utf-8")


# ---------------------------------------------------------------------------
# Driver
# ---------------------------------------------------------------------------

def enrich(
        df: pd.DataFrame,
        cache_path: Path,
        *,
        with_commons: bool = False,
        sleep: float = 0.1,
        refresh: bool = False,
        limit: int | None = None,
) -> pd.DataFrame:
    session = make_session()
    cache = {} if refresh else load_cache(cache_path)

    tags = df["tags"].apply(parse_tags)
    # Map row -> Q-ID (prefer the parsed tag, fall back to the wikidata column).
    qid_of_row: list[str | None] = []
    for i in range(len(df)):
        qid = tags.iloc[i].get("wikidata") or df.iloc[i].get("wikidata")
        qid_of_row.append(qid if isinstance(qid, str) and qid.startswith("Q") else None)

    all_qids = [q for q in dict.fromkeys(qid_of_row) if q]  # unique, order-kept
    if limit is not None:
        all_qids = all_qids[:limit]

    # `has_article` is written with `sitelinks`, so it marks a finished lookup
    todo_sitelinks = [q for q in all_qids if cache.get(q, {}).get("has_article") is None]
    logger.info("%d Q-IDs total, %d need sitelinks/titles (%d already resolved).",
                len(all_qids), len(todo_sitelinks), len(all_qids) - len(todo_sitelinks))

    # --- 1. sitelinks + titles (batched, only for QIDs that still need it) ---
    sl = fetch_sitelinks(todo_sitelinks, session) if todo_sitelinks else {}
    for qid in todo_sitelinks:
        if qid not in sl:
            continue  # failed batch, retried on the next run
        entry = cache.setdefault(qid, {})
        entry["sitelinks"] = sl[qid]["sitelinks"]
        art = pick_article(sl[qid]["titles"])
        entry["has_article"] = art is not None
        if art:
            entry["article_wiki"], entry["article_title"] = art

    def resolved_article(qid: str) -> tuple[str, str] | None:
        entry = cache.get(qid, {})
        if entry.get("has_article") and "article_wiki" in entry:
            return entry["article_wiki"], entry["article_title"]
        return None

    # --- 2. article length and pageviews for every QID with an article that
    # still misses the metric (also when only that call failed before)
    needs_length = {q: resolved_article(q) for q in all_qids
                    if resolved_article(q) and cache.get(q, {}).get("article_chars") is None}
    needs_pageviews = {q: resolved_article(q) for q in all_qids
                       if resolved_article(q) and cache.get(q, {}).get("pageviews") is None}
    n_retried = len({*needs_length, *needs_pageviews} - set(todo_sitelinks))
    if n_retried:
        logger.info("retrying %d Q-ID(s) with previously-failed "
                    "article_chars/pageviews fetches", n_retried)

    titles_by_wiki: dict[str, list[str]] = {}
    for wiki, title in needs_length.values():
        titles_by_wiki.setdefault(wiki, []).append(title)
    lengths = fetch_article_lengths(titles_by_wiki, session) if titles_by_wiki else {}
    for qid, (wiki, title) in needs_length.items():
        length = lengths.get((wiki, title))
        if length is not None:
            cache[qid]["article_chars"] = length

    start, end = trailing_month_range(PAGEVIEW_MONTHS)
    for n, (qid, (wiki, title)) in enumerate(needs_pageviews.items(), 1):
        views = fetch_pageviews(wiki, title, start, end, session)
        if views is not None:
            cache[qid]["pageviews"] = views
        time.sleep(sleep)
        if n % 50 == 0:
            logger.info("fetched pageviews %d/%d", n, len(needs_pageviews))
            save_cache(cache_path, cache)

    # --- 3. commons: same per-metric retry, only when --with-commons ---
    if with_commons:
        needs_commons = [q for q in all_qids if cache.get(q, {}).get("commons_images") is None]
        for n, qid in enumerate(needs_commons, 1):
            cat = _commons_category_for(qid, qid_of_row, tags)
            if cat:
                count = fetch_commons_count(cat, session)
                if count is not None:
                    cache.setdefault(qid, {})["commons_images"] = count
                time.sleep(sleep)
            if n % 50 == 0:
                logger.info("fetched commons %d/%d", n, len(needs_commons))
                save_cache(cache_path, cache)

    save_cache(cache_path, cache)

    # --- summary: what's still missing after this run, for --log-file/--verbose ---
    still_missing_pv = [q for q in needs_pageviews if "pageviews" not in cache.get(q, {})]
    if still_missing_pv:
        examples = ", ".join(f"{q} ({needs_pageviews[q][1]})" for q in still_missing_pv[:10])
        logger.warning("%d/%d pageviews fetch(es) still failing after this run: %s%s",
                       len(still_missing_pv), len(needs_pageviews), examples,
                       " ..." if len(still_missing_pv) > 10 else "")
        logger.warning("re-run with --verbose (or check --log-file) to see the "
                       "HTTP status/response for each failure above")

    # --- 4. merge metrics back onto the dataframe ---
    metrics = ("sitelinks", "article_chars", "pageviews", "commons_images")
    out = df.copy()
    for m in metrics:
        out[m] = [cache.get(q, {}).get(m) if q else None for q in qid_of_row]
    return out


def _commons_category_for(qid: str, qid_of_row: list, tags: pd.Series) -> str | None:
    """Return the wikimedia_commons category tagged on any row with this Q-ID."""
    for i, q in enumerate(qid_of_row):
        if q == qid:
            cat = tags.iloc[i].get("wikimedia_commons")
            if isinstance(cat, str) and cat:
                return cat
    return None


def _setup_logging(log_file: str | None, verbose: bool) -> None:
    """Console shows INFO (or DEBUG with --verbose); the log file, if given,
    always gets full DEBUG-level detail regardless of console verbosity --
    that's where the actual failing-request diagnostics (status code,
    response body snippet) end up for later inspection."""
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
    ap = argparse.ArgumentParser(description="Enrich POIs with wiki metadata.")
    ap.add_argument("--in", dest="infile", required=True)
    ap.add_argument("--out", dest="outfile", required=True)
    ap.add_argument("--cache", default="data/interim/meta_cache.json")
    ap.add_argument("--with-commons", action="store_true",
                    help="Also count Commons category files (slow, low signal).")
    ap.add_argument("--sleep", type=float, default=0.1,
                    help="Seconds to wait between per-article requests.")
    ap.add_argument("--refresh", action="store_true",
                    help="Ignore the cache and refetch everything.")
    ap.add_argument("--limit", type=int, default=None,
                    help="Only process the first N Q-IDs (for testing).")
    ap.add_argument("--log-file", default="enrich_meta.log",
                    help="Write per-request diagnostics (status codes, response "
                         "bodies on failure) here. Pass '' to disable file logging.")
    ap.add_argument("--verbose", action="store_true",
                    help="Also print DEBUG-level detail (e.g. every 404-as-zero) "
                         "to the console, not just to --log-file.")
    args = ap.parse_args()

    _setup_logging(args.log_file or None, args.verbose)

    df = pd.read_csv(args.infile)
    enriched = enrich(
        df, Path(args.cache),
        with_commons=args.with_commons, sleep=args.sleep,
        refresh=args.refresh, limit=args.limit,
    )
    enriched.to_csv(args.outfile, index=False)

    have = enriched["sitelinks"].notna().sum()
    print(f"\nWrote {len(enriched)} rows -> {args.outfile}")
    print(f"sitelinks present: {have}/{len(enriched)}")
    for m in ("sitelinks", "article_chars", "pageviews"):
        s = pd.to_numeric(enriched[m], errors="coerce").dropna()
        if len(s):
            print(f"  {m:14s} median={s.median():.0f}  max={s.max():.0f}")
    if args.log_file:
        print(f"Diagnostics for any failed fetches: {args.log_file}")


if __name__ == "__main__":
    main()