"""Read-only analysis of the POI catalog in the local database (thesis chapter 3).

Prints: candidates and category distribution within the study radius, nearest
neighbours of example POIs (3.3), and the effect of MMR on the candidate pool (3.5).
Study configuration: Duesseldorf Hbf, 5 km radius (apps/web/src/config.ts).
MMR replicates RoutingService.selectByMmr (lambda 0.7, pool 50, raw scores).
Connection via PGHOST/PGDATABASE/PGUSER/PGPASSWORD, defaults = local docker setup.
Usage: python analysis/catalog_analysis.py
"""
import os

import numpy as np
import psycopg2
from pgvector.psycopg2 import register_vector
c = psycopg2.connect(
    host=os.environ.get("PGHOST", "localhost"),
    dbname=os.environ.get("PGDATABASE", "swipesight-thesis"),
    user=os.environ.get("PGUSER", "swipesight-thesis"),
    password=os.environ.get("PGPASSWORD", "swipesight-thesis"),
)
register_vector(c)
cur = c.cursor()
LAT, LON, R = 51.22, 6.7943, 5000
cur.execute("""select id, display_name, category, popularity_score, item_embedding, category_vector
  from poi_catalog.poi
  where location is not null and st_dwithin(location::geography, st_setsrid(st_makepoint(%s,%s),4326)::geography, %s)""", (LON, LAT, R))
rows = cur.fetchall()
ids=[r[0] for r in rows]; names=[r[1] for r in rows]; cats=[r[2] for r in rows]
pop=np.array([r[3] or 0 for r in rows]); E=np.stack([r[4].to_numpy() for r in rows])
print("candidates:", len(rows))
cur.execute("select count(*) from poi_catalog.poi"); print("total pois in db:", cur.fetchone()[0])
from collections import Counter
print("category dist:", Counter(cats).most_common())
print("embedding norms min/max:", np.linalg.norm(E,axis=1).min(), np.linalg.norm(E,axis=1).max())
En = E/np.linalg.norm(E,axis=1,keepdims=True)
S = En@En.T
off = S[~np.eye(len(S),dtype=bool)]
print("pairwise cos sim all POIs mean/median/p5/p95: %.3f %.3f %.3f %.3f"%(off.mean(),np.median(off),np.percentile(off,5),np.percentile(off,95)))

print("\n== B8 nearest neighbours")
for q in ["Rheinturm","Königsallee","Kunstsammlung","Altstadt","Schloss Benrath","Rheinufer"]:
    idx=[i for i,n in enumerate(names) if n and q.lower() in n.lower()]
    if not idx: print(q,"-> not found"); continue
    i=idx[0]; order=np.argsort(-S[i])[1:6]
    print(f"{names[i]} [{cats[i]}]:", "; ".join(f"{names[j]} [{cats[j]}] {S[i,j]:.2f}" for j in order))

print("\n== B9 MMR effect")
cur.execute("select category, item_embedding from user_profiling.category_prototype")
proto={cat:v.to_numpy() for cat,v in cur.fetchall()}
print("prototype categories:", list(proto))
def mmr(scores, count=50, lam=0.7):
    remaining=list(range(len(scores))); sel=[]
    first=max(remaining,key=lambda i:scores[i]); sel.append(first); remaining.remove(first)
    while len(sel)<count and remaining:
        nxt=max(remaining,key=lambda i: lam*scores[i]-(1-lam)*max(S[i,j] for j in sel))
        sel.append(nxt); remaining.remove(nxt)
    return sel
def report(label, scores):
    top=list(np.argsort(-scores)[:50]); m=mmr(scores)
    def stats(sel):
        sub=S[np.ix_(sel,sel)]; o=sub[~np.eye(len(sel),dtype=bool)]
        return o.mean(), len(set(cats[i] for i in sel)), Counter(cats[i] for i in sel).most_common(3)
    a=stats(top); b=stats(m)
    print(f"{label}: top50 mean pairwise sim {a[0]:.3f}, {a[1]} categories, {a[2]} | MMR50 {b[0]:.3f}, {b[1]} cats, {b[2]} | overlap {len(set(top)&set(m))}/50")
def norm(v): return v/np.linalg.norm(v)
for combo in [("ARCHITECTURE",),("NATURE",),("ART","HISTORY"),("GASTRONOMY","URBAN_LIFE")]:
    prof=norm(sum(norm(proto[k]) for k in combo))
    scores=En@prof
    report("sliders "+"+".join(combo), scores)
mn=(pop-pop.min())/(pop.max()-pop.min())
report("baseline popularity", mn)
