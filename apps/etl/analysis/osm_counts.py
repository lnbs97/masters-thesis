"""Counts how much descriptive information OSM offers for tourist places.

Usage: python analysis/osm_counts.py <01_cropped.osm.pbf> [data/cache/meta_cache.json]

Compares two ways of selecting POIs from the extract: the attraction tag list
("attr_*") and the wikidata tag ("wd_*"). With the meta cache of the pipeline,
it also counts the wikidata objects whose entity has a German or English
Wikipedia article (the text the item vector needs). Entities that the pipeline
dropped before enrichment are looked up on Wikidata in memory; the cache file
is not changed.

Operational definition of "attraction-tagged": an object carries one of the
classic attraction tags (the commented-out list in config/attractions_whitelist.txt).
Objects that match config/attractions_blacklist.txt (types that are not a place
to visit) are skipped in all counts, as the pipeline drops them too.
Used for the table in thesis section 4.2.
"""
import json, osmium, sys
from pathlib import Path
from collections import Counter
ATTR = {
 "tourism": "aquarium,artwork,attraction,gallery,museum,picnic_site,theme_park,viewpoint,wilderness_hut,zoo",
 "historic": "archaeological_site,castle,church,fort,monument,ruins,battlefield,aircraft,ship,tank,memorial,city_gate,gate,manor,tower",
 "leisure": "garden,nature_reserve,park",
 "natural": "volcano,cliff,cave_entrance,spring,beach,peak,waterfall",
 "man_made": "lighthouse,obelisk,tower,watermill,windmill,bridge,pier",
 "building": "bunker,castle,church,pagoda,ruins,tower,windmill,lighthouse,cathedral,chapel,monastery,temple",
 "amenity": "fountain,theatre,arts_centre,concert_hall,marketplace,townhall,place_of_worship,pub,bar,cafe,restaurant,biergarten",
 "place": "square",
}
ATTR = {k:set(v.split(",")) for k,v in ATTR.items()}
# blacklist expressions as in osmium tags-filter: "key" (any value) or "key=v1,v2"
EXCL = {}
for line in (Path(__file__).resolve().parent.parent / "config/attractions_blacklist.txt").read_text().splitlines():
    line = line.split("#")[0].strip()
    if not line: continue
    k, _, v = line.partition("=")
    EXCL[k.strip()] = set(x.strip() for x in v.split(",")) if v else None
def excluded(t):
    return any(k in t and (vals is None or t[k] in vals) for k, vals in EXCL.items())
DESC = ("description","description:de","wikipedia","inscription","artist_name","architect","start_date","heritage")
# OSM types for which the share with a wikidata tag is reported (section 4.2)
TYPES = [("amenity","cafe"),("amenity","restaurant"),("tourism","hotel"),
         ("tourism","artwork"),("amenity","place_of_worship")]
META = json.load(open(sys.argv[2])) if len(sys.argv) > 2 else None
c = Counter()
qids = set()
wd_objects = []  # (qid, has wikipedia tag) per wikidata-tagged object
attr_objects = []  # (qid or None, has wikipedia tag) per attraction-tagged object
class H(osmium.SimpleHandler):
    def visit(self, o, kind):
        t = o.tags
        if len(t)==0: return
        c["tagged_objects"]+=1
        if excluded(t):
            c["excluded"]+=1
            return
        has_wd = "wikidata" in t
        for k, v in TYPES:
            if t.get(k) == v:
                c[f"type {k}={v}"]+=1
                if has_wd: c[f"type {k}={v} with wikidata"]+=1
        if has_wd: c["wikidata_all"]+=1
        attr = any(k in t and t[k] in vals for k,vals in ATTR.items())
        if attr:
            c["attr"]+=1
            if has_wd: c["attr_wikidata"]+=1
            if "description" in t or "description:de" in t or "wikipedia" in t: c["attr_description_or_wikipedia"]+=1
            if "description" in t or "description:de" in t: c["attr_description"]+=1
            if "wikipedia" in t: c["attr_wikipedia"]+=1
            if "name" in t: c["attr_name"]+=1
            attr_objects.append((t["wikidata"].split(";")[0].strip() if has_wd else None, "wikipedia" in t))
            c["attr_tagcount_sum"]+=len(t)
            if len(t)>3: c["attr_gt3tags"]+=1
        elif has_wd: c["wikidata_nonattr"]+=1
        if has_wd:
            qid = t["wikidata"].split(";")[0].strip()
            qids.add(qid)
            if "name" in t: c["wd_name"]+=1
            if len(t)>3: c["wd_gt3tags"]+=1
            if "description" in t or "description:de" in t: c["wd_description"]+=1
            if "description" in t or "description:de" in t or "wikipedia" in t: c["wd_description_or_wikipedia"]+=1
            wd_objects.append((qid, "wikipedia" in t))
    def node(self,o): self.visit(o,"n")
    def way(self,o): self.visit(o,"w")
    def relation(self,o): self.visit(o,"r")
H().apply_file(sys.argv[1])
for k,v in sorted(c.items()): print(k,v)
print("distinct wikidata ids", len(qids))
if META is not None:
    from etl.enrich_meta import fetch_sitelinks, make_session, pick_article
    has_article = {q: m["has_article"] for q, m in META.items() if "has_article" in m}
    missing = [q for q in qids if q not in has_article and q.startswith("Q")]
    sl = fetch_sitelinks(missing, make_session()) if missing else {}
    for q in missing:
        if q in sl: has_article[q] = pick_article(sl[q]["titles"]) is not None
    print("wikidata ids looked up live", len(missing), "resolved", sum(q in sl for q in missing))
    print("wd_article", sum(1 for q, wp in wd_objects if wp or has_article.get(q)))
    print("wd_article_unknown", sum(1 for q, _ in wd_objects if q not in has_article))
    # attraction objects reach an article via a resolvable wikidata id or a wikipedia tag
    print("attr_article", sum(1 for q, wp in attr_objects if wp or has_article.get(q)))
    print("distinct wikidata ids with article", sum(1 for q in qids if has_article.get(q)))
print("mean tags per attr object: %.2f" % (c["attr_tagcount_sum"]/c["attr"]))
