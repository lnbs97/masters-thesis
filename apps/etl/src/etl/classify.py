"""Scoring stage of the ETL pipeline.

Computes two scores per POI:
    popularity_score       how well-known the POI is (Wikipedia pageviews,
                           sitelinks, article length, a small tag prior), 0..100
    tourism_score          popularity_score * sightseeing_relevance, where the
                           relevance in [0, 1] says whether the POI is a
                           sightseeing target or, e.g., an office with a
                           Wikidata entry

tourism_score is the inclusion criterion (filter_threshold.py). All tunable
numbers are in config/config.yaml.

Usage:
    python -m etl.classify --in 05_meta.csv --out 06_scored.csv [--config other.yaml]
"""

from __future__ import annotations

import argparse
import ast
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

import pandas as pd

from .config import load_config as _load_raw_config


# ---------------------------------------------------------------------------
# Config loading
# ---------------------------------------------------------------------------

@dataclass(frozen=True)
class RelevanceBand:
    """Range [base, max] of sightseeing_relevance for a primary (key, value);
    fame_rescue: see config.yaml."""
    base: float
    max: float
    fame_rescue: str = "none"  # "none" | "gated" | "street"


@dataclass(frozen=True)
class ScoringConfig:
    primary_key_priority: list[str]
    tag_prior_table: dict[str, dict[str, float]]
    key_relevance: dict[str, RelevanceBand]
    value_relevance: dict[tuple[str, str | None], RelevanceBand]
    ambiguous_default: RelevanceBand
    merits: dict[str, float]
    street_rescue: dict[str, float]
    pop_weights: dict[str, float]
    score_scale: float
    min_tourism: float
    visit_duration_table: dict[str, dict[str, int]]
    visit_duration_default: int
    manual_metadata_fixes: dict[str, dict[str, float]] = field(default_factory=dict)

    @classmethod
    def from_dict(cls, cfg: dict) -> "ScoringConfig":
        key_relevance = {
            key: RelevanceBand(base=band["base"], max=band["max"],
                               fame_rescue=band.get("fame_rescue", "none"))
            for key, band in cfg["relevance"]["keys"].items()
        }
        value_relevance: dict[tuple[str, str | None], RelevanceBand] = {}
        for row in cfg["relevance"]["values"]:
            value_relevance[(row["key"], row.get("value"))] = RelevanceBand(
                base=row["base"], max=row["max"],
                fame_rescue=row.get("fame_rescue", "none"))
        ad = cfg["relevance"]["ambiguous_default"]
        visit_duration = cfg.get("visit_duration_minutes", {})
        visit_duration_table = {k: v for k, v in visit_duration.items() if k != "default"}
        return cls(
            primary_key_priority=cfg["primary_key_priority"],
            tag_prior_table=cfg["tag_prior"],
            key_relevance=key_relevance,
            value_relevance=value_relevance,
            ambiguous_default=RelevanceBand(base=ad["base"], max=ad["max"]),
            merits=cfg["merits"],
            street_rescue=cfg["street_rescue"],
            pop_weights=cfg["popularity_weights"],
            score_scale=float(cfg["score"]["scale"]),
            min_tourism=float(cfg["score"].get("min_tourism", 10.0)),
            visit_duration_table=visit_duration_table,
            visit_duration_default=int(visit_duration.get("default", 30)),
            manual_metadata_fixes=cfg.get("manual_metadata_fixes", {}),
        )


def load_config(path: Path | str | None = None) -> ScoringConfig:
    """Typed view of config.yaml (default: apps/etl/config/config.yaml)."""
    try:
        raw = _load_raw_config(Path(path) if path else None)
    except FileNotFoundError as exc:
        raise FileNotFoundError(
            f"{exc} classify.py needs the relevance/merits/popularity_weights/"
            f"tag_prior/manual_metadata_fixes sections of config.yaml -- see "
            f"etl.config.ROOT for the default search path, or pass --config."
        ) from exc
    return ScoringConfig.from_dict(raw)


# Fallback for an empty name column: after dedup the name can come from a
# member without a name tag, while the merged tags still carry one.
NAME_TAG_PRIORITY = ["name", "official_name", "alt_name", "short_name", "loc_name"]


def resolve_name(name: Any, tags: dict) -> Any:
    if isinstance(name, str) and name.strip():
        return name
    for key in NAME_TAG_PRIORITY:
        val = tags.get(key)
        if isinstance(val, str) and val.strip():
            return val
    return name


# ---------------------------------------------------------------------------
# Helpers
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


def primary_tag(tags: dict, priority: list[str]) -> tuple[str | None, str | None]:
    for key in priority:
        if key in tags:
            return key, tags[key]
    return None, None


def has_any_prefixed(tags: dict, prefix: str) -> bool:
    return any(k == prefix or k.startswith(prefix + ":") for k in tags)


def _building_older_than(tags: dict, years: int) -> bool:
    from datetime import datetime
    raw = tags.get("start_date") or tags.get("year_of_construction")
    if not raw:
        return False
    digits = "".join(c for c in str(raw) if c.isdigit())[:4]
    if len(digits) != 4:
        return False
    return (datetime.now().year - int(digits)) >= years


# ---------------------------------------------------------------------------
# Scoring
# ---------------------------------------------------------------------------

def apply_manual_fixes(df: pd.DataFrame, config: ScoringConfig) -> pd.DataFrame:
    """Overwrite pageviews/sitelinks for the handful of known-mislinked QIDs."""
    out = df.copy()
    if "wikidata" not in out.columns:
        return out
    for qid, fix in config.manual_metadata_fixes.items():
        mask = out["wikidata"] == qid
        for metric, value in fix.items():
            if metric in out.columns:
                out.loc[mask, metric] = value
    return out


def _pct_rank(df: pd.DataFrame, col: str) -> tuple[pd.Series, pd.Series]:
    """Percentile rank in [0, 1] (0.0 for missing values) and a mask of the
    missing values."""
    if col not in df.columns:
        return pd.Series(0.0, index=df.index), pd.Series(True, index=df.index)
    numeric = pd.to_numeric(df[col], errors="coerce")
    missing = numeric.isna()
    return numeric.rank(pct=True).fillna(0.0), missing


def tag_prior(tags: dict, config: ScoringConfig) -> float:
    key, value = primary_tag(tags, config.primary_key_priority)
    if key is None:
        return 0.0
    table = config.tag_prior_table.get(key, {"__default__": 0.15})
    return table.get(value, table["__default__"])


def estimate_visit_duration_minutes(key: str | None, value: str | None, config: ScoringConfig) -> int:
    if key is None:
        return config.visit_duration_default
    table = config.visit_duration_table.get(key)
    if table is None:
        return config.visit_duration_default
    return table.get(value, table.get("__default__", config.visit_duration_default))


def _renormalized_popularity(
        pv_rank: pd.Series, pv_missing: pd.Series,
        sl_rank: pd.Series, sl_missing: pd.Series,
        art_rank: pd.Series, art_missing: pd.Series,
        prior: pd.Series, config: ScoringConfig,
) -> pd.Series:
    """Weighted popularity; the weight of a missing metric is spread over the
    available ones instead of counting it as 0. tag_prior is never missing."""
    w = config.pop_weights
    w_pv = (~pv_missing) * w["pageviews"]
    w_sl = (~sl_missing) * w["sitelinks"]
    w_art = (~art_missing) * w["article_chars"]
    w_prior = pd.Series(w["tag_prior"], index=prior.index)

    total_weight = w_pv + w_sl + w_art + w_prior
    weighted_sum = w_pv * pv_rank + w_sl * sl_rank + w_art * art_rank + w_prior * prior
    return (weighted_sum / total_weight) * config.score_scale


def relevance_bounds(key: str | None, value: str | None, config: ScoringConfig) -> RelevanceBand:
    """Band for a primary (key, value): value override, then key, then (1.0, 1.0)."""
    if key is None:
        return RelevanceBand(base=0.0, max=0.0)
    override = config.value_relevance.get((key, value))
    if override is not None:
        return override
    return config.key_relevance.get(key, RelevanceBand(base=1.0, max=1.0))


def sightseeing_relevance(
        tags: dict, pv_rank: float, art_rank: float, sl_rank: float, config: ScoringConfig
) -> tuple[float, str]:
    key, tag_value = primary_tag(tags, config.primary_key_priority)
    band = relevance_bounds(key, tag_value, config)

    if band.base == band.max == 1.0:
        return 1.0, "unambiguous_sightseeing_tag"

    has_historic = bool(tags.get("historic") or has_any_prefixed(tags, "heritage"))

    # hard-gated (base == max): stays there unless a historic or heritage tag
    # moves it to the ambiguous default band
    if band.max <= band.base:
        if not has_historic:
            reason = "no_primary_tag" if key is None else "hard_gated"
            return round(band.base, 3), reason
        band = config.ambiguous_default

    value = band.base
    reason = "ambiguous_primary_tag"

    has_architect = bool(tags.get("architect"))
    is_old = _building_older_than(tags, int(config.merits["old_building_years"]))

    if has_historic:
        value += config.merits["historic"]
        reason += "+historic"
    if is_old:
        value += config.merits["old_building"]
        reason += "+old_building"
    if has_architect:
        value += config.merits["architect"]
        reason += "+notable_architect"

    if band.fame_rescue == "street":
        # lower thresholds, combined with OR (see config.yaml)
        sr = config.street_rescue
        if (pv_rank >= sr["pv_rank"] or art_rank >= sr["art_rank"]
                or sl_rank >= sr["sitelinks_rank"]):
            value += sr["merit"]
            reason += "+street_notable"
    elif band.fame_rescue == "gated":
        # fame counts only after an architectural or heritage merit, since it
        # often reflects the occupant (e.g. a corporate headquarters)
        if has_historic or has_architect or is_old:
            if pv_rank >= config.merits["high_views_pv_rank"]:
                value += config.merits["high_views"]
                reason += "+high_views"
            if art_rank >= config.merits["long_article_art_rank"]:
                value += config.merits["long_article"]
                reason += "+long_article"
    elif band.fame_rescue == "open":
        if pv_rank >= config.merits["high_views_pv_rank"]:
            value += config.merits["high_views"]
            reason += "+high_views"
        if art_rank >= config.merits["long_article_art_rank"]:
            value += config.merits["long_article"]
            reason += "+long_article"

    raw_value = value
    value = min(value, band.max)
    if raw_value > band.max:
        reason += "*capped"
    value = max(value, band.base)

    if tags.get("access") in {"private", "no"}:
        value *= config.merits["access_penalty"]
        reason += "*access_restricted"

    return round(value, 3), reason


def classify(df: pd.DataFrame, config: ScoringConfig | None = None) -> pd.DataFrame:
    cfg = config if config is not None else load_config()

    out = apply_manual_fixes(df, cfg)
    tags_series = out["tags"].apply(parse_tags)

    out["name"] = [resolve_name(out["name"].iloc[i], tags_series.iloc[i])
                   for i in range(len(out))]

    pv_rank, pv_missing = _pct_rank(out, "pageviews")
    sl_rank, sl_missing = _pct_rank(out, "sitelinks")
    art_rank, art_missing = _pct_rank(out, "article_chars")

    primary = tags_series.apply(lambda t: primary_tag(t, cfg.primary_key_priority))
    out["primary_key"] = primary.apply(lambda kv: kv[0])
    out["primary_value"] = primary.apply(lambda kv: kv[1])

    out["visit_duration_minutes"] = [
        estimate_visit_duration_minutes(out["primary_key"].iloc[i], out["primary_value"].iloc[i], cfg)
        for i in range(len(out))
    ]

    prior = tags_series.apply(lambda t: tag_prior(t, cfg))
    popularity = _renormalized_popularity(
        pv_rank, pv_missing, sl_rank, sl_missing, art_rank, art_missing, prior, cfg)
    out["popularity_score"] = popularity.round(2)

    rel = [sightseeing_relevance(tags_series.iloc[i], pv_rank.iloc[i],
                                 art_rank.iloc[i], sl_rank.iloc[i], cfg)
           for i in range(len(out))]
    out["sightseeing_relevance"] = [r[0] for r in rel]
    out["relevance_reason"] = [r[1] for r in rel]

    out["tourism_score"] = (out["popularity_score"] * out["sightseeing_relevance"]).round(2)

    # scores first, other columns in their order
    front = ["name", "primary_key", "primary_value", "popularity_score",
             "sightseeing_relevance", "tourism_score", "relevance_reason",
             "visit_duration_minutes", "wikidata", "pageviews", "sitelinks",
             "article_chars"]
    front = [c for c in front if c in out.columns]
    rest = [c for c in out.columns if c not in front]
    return out[front + rest]


# ---------------------------------------------------------------------------
# Console report for checking the threshold
# ---------------------------------------------------------------------------

def _present(df: pd.DataFrame, cols: list[str]) -> list[str]:
    return [c for c in cols if c in df.columns]


def _report(scored: pd.DataFrame, threshold: float) -> None:
    view = _present(scored, ["name", "primary_key", "primary_value", "wikidata",
                             "pageviews", "sitelinks",
                             "popularity_score", "sightseeing_relevance", "tourism_score"])
    ranked = scored.sort_values("tourism_score", ascending=False)

    print("\ntourism_score quantiles:")
    print(scored["tourism_score"].describe(
        percentiles=[0.25, 0.5, 0.75, 0.9]).round(2).to_string())

    print(f"\nTop 20 by tourism_score:\n{ranked[view].head(20).to_string(index=False)}")

    print(f"\n--- Around threshold = {threshold} ---")
    print(ranked[(ranked['tourism_score'] >= threshold * 0.7)
                 & (ranked['tourism_score'] <= threshold * 1.3)]
          [view].to_string(index=False))

    kept = (scored["tourism_score"] >= threshold).sum()
    print(f"\nWould keep {kept}/{len(scored)} at threshold {threshold}.")


def main() -> None:
    ap = argparse.ArgumentParser(description="Score POIs (popularity + tourism).")
    ap.add_argument("--in", dest="infile", required=True)
    ap.add_argument("--out", dest="outfile", required=True)
    ap.add_argument("--config", default=None,
                    help="Path to config.yaml (default: config/config.yaml).")
    args = ap.parse_args()

    cfg = load_config(args.config)

    df = pd.read_csv(args.infile)
    scored = classify(df, cfg)
    scored.to_csv(args.outfile, index=False)

    print(f"Scored {len(scored)} POIs -> {args.outfile}")
    _report(scored, cfg.min_tourism)


if __name__ == "__main__":
    main()