"""Offline analysis of the Slider profiles (read-only, changes nothing in the system).

Question: why are the Slider profiles of all participants nearly identical, and
would centering the category prototypes make them distinct?

Variants of the Slider profile, all computed from the stored slider values:
  original   normalize(sum_c s_c * normalize(p_c))            (as in SliderProfileService)
  proto-mean the prototypes are centered on their own mean before the sum
  item-mean  prototypes and POI embeddings are centered on the mean POI embedding
For each variant: pairwise cosine similarity of the profiles, overlap of the top-20
candidates between participants, and the Spearman correlation between a
participant's slider values and the category shares of their top-20 candidates.
Only the ranking stage is reproduced, not MMR and the optimizer.

Run from the repo root: python apps/thesis/analysis/slider_profiles.py  (needs psycopg and numpy; reads
the DB credentials from the server's application.properties).
"""
import itertools
import json
import re

import numpy as np
import psycopg

CATEGORIES = ["NATURE", "ART", "HISTORY", "ARCHITECTURE", "RELIGION", "LEISURE", "GASTRONOMY", "URBAN_LIFE"]
TOP_N = 20


def unit(v):
    return v / np.linalg.norm(v)


def connect():
    props = open("apps/server/src/main/resources/application.properties").read()
    password = re.search(r"spring.datasource.password=(.*)", props).group(1).strip()
    return psycopg.connect(host="localhost", dbname="swipesight-thesis", user="swipesight-thesis", password=password)


def spearman(a, b):
    ra, rb = (np.argsort(np.argsort(x)).astype(float) for x in (a, b))
    # average ranks for ties
    for r, x in ((ra, a), (rb, b)):
        for value in set(x):
            idx = [i for i, y in enumerate(x) if y == value]
            r[idx] = np.mean(r[idx])
    return float(np.corrcoef(ra, rb)[0, 1])


def main():
    c = connect()
    proto = {k: unit(np.array(json.loads(v))) for k, v in c.execute(
        "select category, item_embedding::text from user_profiling.category_prototype")}
    pois = c.execute("select id, category, item_embedding::text from poi_catalog.poi").fetchall()
    poi_ids = [p[0] for p in pois]
    poi_cat = [p[1] for p in pois]
    items = np.array([unit(np.array(json.loads(p[2]))) for p in pois])
    item_mean = items.mean(axis=0)

    rows = c.execute("""
        select p.label, s.category_vector::text, g.trace->'profileVector', g2.trace->'profileVector'
        from research.participant p
        join user_profiling.slider_profile s on s.user_id = p.id::text
        join research.route_result r on r.participant_id = p.id and r.block_type = 'SLIDER'
        join trip_planning.generated_route g on g.id = r.route_id
        join research.route_result r2 on r2.participant_id = p.id and r2.block_type = 'SWIPE'
        join trip_planning.generated_route g2 on g2.id = r2.route_id
        where p.label ~ '^P[0-9]+$' order by p.label""").fetchall()
    sliders = {l: np.array(json.loads(v)) for l, v, _, _ in rows}
    stored = {l: unit(np.array(t)) for l, _, t, _ in rows}
    swipe = {l: unit(np.array(t)) for l, _, _, t in rows}
    labels = list(sliders)

    P = np.array([proto[k] for k in CATEGORIES])
    variants = {
        "original": (P, items),
        "proto-mean": (np.array([unit(p) for p in P - P.mean(axis=0)]), items),
        "item-mean": (np.array([unit(p) for p in P - item_mean]), np.array([unit(i) for i in items - item_mean])),
    }

    off = [P[i] @ P[j] for i, j in itertools.combinations(range(8), 2)]
    print(f"prototype similarity (raw): min {min(off):.2f} mean {np.mean(off):.2f} max {max(off):.2f}")
    print(f"mean POI embedding norm: {np.linalg.norm(item_mean):.2f}  (1.0 = all POIs identical)")
    print("check: original vs stored profile:", {l: round(float(unit(sliders[l] @ P) @ stored[l]), 4) for l in labels})
    print()

    def report(name, profiles, item_matrix):
        sims = [profiles[a] @ profiles[b] for a, b in itertools.combinations(labels, 2)]
        tops = {l: set(np.argsort(-(item_matrix @ profiles[l]))[:TOP_N]) for l in labels}
        jac = [len(tops[a] & tops[b]) / len(tops[a] | tops[b]) for a, b in itertools.combinations(labels, 2)]
        print(f"{name:11s} profile cos min {min(sims):.2f} mean {np.mean(sims):.2f} max {max(sims):.2f} | "
              f"top-{TOP_N} Jaccard mean {np.mean(jac):.2f}")
        for l in sorted(tops):
            shares = [sum(poi_cat[i] == cat for i in tops[l]) / TOP_N for cat in CATEGORIES]
            rho = spearman(list(sliders[l]), shares) if name != "swipe" else float("nan")
            top5 = [poi_ids[i] for i in np.argsort(-(item_matrix @ profiles[l]))[:5]]
            print(f"   {l}: rho(slider, top-{TOP_N} categories) {rho:+.2f}  shares " +
                  " ".join(f"{cat[:3]}={s:.2f}" for cat, s in zip(CATEGORIES, shares)))
        return tops

    out = {}
    for name, (protos, item_matrix) in variants.items():
        profiles = {l: unit(sliders[l] @ protos) for l in labels}
        out[name] = report(name, profiles, item_matrix)
    out["swipe"] = report("swipe", swipe, items)

    names = dict(c.execute("select id, display_name from poi_catalog.poi").fetchall())
    print()
    for l in labels:
        for name in ("original", "proto-mean", "item-mean"):
            protos, item_matrix = variants[name]
            order = np.argsort(-(item_matrix @ unit(sliders[l] @ protos)))[:8]
            print(f"{l} {name:10s}: " + " | ".join(f"{names[poi_ids[i]]} ({poi_cat[i][:3]})" for i in order))
        print()


if __name__ == "__main__":
    main()
