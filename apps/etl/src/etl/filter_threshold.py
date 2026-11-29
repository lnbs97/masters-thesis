"""Inclusion gate of the ETL pipeline: keeps the POIs whose tourism_score is at
least score.min_tourism from config.yaml (or --min-tourism). It is the only
exclusion step and separate from classify.py, so the threshold can be changed
without rerunning the enrichment and scoring stages.

Usage:
    python -m etl.filter_threshold --in 06_scored.csv --out 07_filtered.csv
"""

from __future__ import annotations

import argparse

import pandas as pd
import yaml


def load_min_tourism(config_path: str) -> float:
    """Read score.min_tourism from config/config.yaml; fall back to 10.0 if absent."""
    try:
        with open(config_path, "r", encoding="utf-8") as fh:
            cfg = yaml.safe_load(fh) or {}
        return float(cfg.get("score", {}).get("min_tourism", 10.0))
    except (FileNotFoundError, ValueError, TypeError):
        return 10.0


def main() -> None:
    ap = argparse.ArgumentParser(description="Filter POIs by tourism_score.")
    ap.add_argument("--in", dest="infile", required=True)
    ap.add_argument("--out", dest="outfile", required=True)
    ap.add_argument("--config", default="config/config.yaml",
                    help="Path to config.yaml (default: config/config.yaml).")
    ap.add_argument("--min-tourism", type=float, default=None,
                    help="Override score.min_tourism from config for this run.")
    args = ap.parse_args()

    threshold = (args.min_tourism if args.min_tourism is not None
                 else load_min_tourism(args.config))

    df = pd.read_csv(args.infile)
    if "tourism_score" not in df.columns:
        raise SystemExit("Input has no 'tourism_score' column; run classify first.")

    kept = df[df["tourism_score"] >= threshold].copy()
    kept.to_csv(args.outfile, index=False)

    print(f"Threshold {threshold}: kept {len(kept)}/{len(df)} "
          f"({len(kept) / len(df) * 100:.1f}%) -> {args.outfile}")


if __name__ == "__main__":
    main()
