"""Merge whitelist POIs from an OSM extract into logical POIs.

Reads every tagged object from the (already whitelist/blacklist-filtered) extract,
computes a real geometry per object, and deduplicates:
- objects sharing a `wikidata` id are merged into one logical POI (tag union),
- objects without a `wikidata` id each stay their own POI.

Geometry: nodes -> Point, ways -> Polygon or LineString, multipolygon and
boundary relations -> MultiPolygon. Other relations (e.g. type=site) fall back
to the centroid of their node and way members. Each POI stores a
representative point inside the geometry and the geometry as WKT.
"""
from __future__ import annotations
import argparse
import json
from pathlib import Path

import pandas as pd
import osmium
from shapely.geometry import Point, LineString, Polygon
from shapely import wkt as shapely_wkt

from etl.config import load_config


class _Collector(osmium.SimpleHandler):
    """Collect every tagged object with a shapely geometry. After
    `--remove-tags`, only objects that matched the whitelist have tags."""

    def __init__(self, wikidata_key: str):
        super().__init__()
        self.wikidata_key = wikidata_key
        self.wkt_factory = osmium.geom.WKTFactory()
        self.rows: list[dict] = []
        self._rel_geom: dict[int, object] = {}   # relation id -> shapely geom (from area pass)
        # member locations for the relation fallback point (also untagged ones)
        self._node_pt: dict[int, tuple[float, float]] = {}
        self._way_pt: dict[int, tuple[float, float]] = {}
        self._rel_members: dict[int, list[tuple[str, int]]] = {}

    @staticmethod
    def _tags(obj) -> dict:
        return {t.k: t.v for t in obj.tags}

    @staticmethod
    def _way_geom(coords: list[tuple[float, float]]):
        if len(coords) >= 4 and coords[0] == coords[-1]:
            try:
                poly = Polygon(coords)
                return poly if poly.is_valid else poly.buffer(0)
            except Exception:
                return LineString(coords)
        elif len(coords) >= 2:
            return LineString(coords)
        elif coords:
            return Point(coords[0])
        return None

    def _record(self, osm_type: str, osm_id: int, tags: dict, geom) -> None:
        self.rows.append({
            "osm_type": osm_type,
            "osm_id": osm_id,
            "wikidata": tags.get(self.wikidata_key),
            "geom": geom,
            "tags": tags,
        })

    def node(self, n) -> None:
        if n.location.valid():
            self._node_pt[n.id] = (n.location.lon, n.location.lat)
        tags = self._tags(n)
        if not tags:
            return
        geom = Point(n.location.lon, n.location.lat) if n.location.valid() else None
        self._record("node", n.id, tags, geom)

    def way(self, w) -> None:
        coords = [(nd.location.lon, nd.location.lat) for nd in w.nodes if nd.location.valid()]
        geom = self._way_geom(coords)
        if geom is not None and not geom.is_empty:
            p = geom.representative_point()
            self._way_pt[w.id] = (p.x, p.y)
        tags = self._tags(w)
        if not tags:
            return
        self._record("way", w.id, tags, geom)

    def area(self, a) -> None:
        # only relation-derived areas; closed-way areas are handled in way()
        if a.from_way():
            return
        try:
            geom = shapely_wkt.loads(self.wkt_factory.create_multipolygon(a))
        except Exception as e:
            print(f"WARNING: failed to assemble area geometry for relation {a.orig_id()}: {e}")
            return
        self._rel_geom[a.orig_id()] = geom

    def relation(self, r) -> None:
        tags = self._tags(r)
        if not tags:
            return
        self._rel_members[r.id] = [(m.type, m.ref) for m in r.members]
        # geometry (if this relation assembled into an area) is attached after the run
        self._record("relation", r.id, tags, None)

    def _member_fallback_point(self, rel_id: int):
        # centroid of the node and way members; nested relations are skipped
        pts = []
        for mtype, mref in self._rel_members.get(rel_id, []):
            if mtype == "n":
                pt = self._node_pt.get(mref)
            elif mtype == "w":
                pt = self._way_pt.get(mref)
            else:
                pt = None
            if pt is not None:
                pts.append(pt)
        if not pts:
            return None
        return Point(sum(p[0] for p in pts) / len(pts), sum(p[1] for p in pts) / len(pts))

    def finalize(self) -> pd.DataFrame:
        for row in self.rows:
            if row["osm_type"] == "relation" and row["geom"] is None:
                geom = self._rel_geom.get(row["osm_id"])
                if geom is None:
                    geom = self._member_fallback_point(row["osm_id"])
                row["geom"] = geom
        return pd.DataFrame(self.rows)


def collect(pbf_path: str, wikidata_key: str) -> pd.DataFrame:
    handler = _Collector(wikidata_key)
    handler.apply_file(pbf_path, locations=True, idx="flex_mem")
    return handler.finalize()


_TYPE_ORDER = {"node": 0, "way": 1, "relation": 2}
_DIM = {"Point": 0, "MultiPoint": 0, "LineString": 1, "MultiLineString": 1,
        "LinearRing": 1, "Polygon": 2, "MultiPolygon": 2}


def _rep_point(records: list[dict]):
    # prefer a node's own point, then way, then relation; first with valid geometry wins
    for r in sorted(records, key=lambda x: _TYPE_ORDER[x["osm_type"]]):
        g = r["geom"]
        if g is not None and not g.is_empty:
            p = g.representative_point()
            return p.x, p.y
    return None, None


def _geom_dim(r: dict) -> int:
    g = r["geom"]
    return _DIM.get(g.geom_type, -1) if (g is not None and not g.is_empty) else -1


def _best_geom(records: list[dict]):
    # richest geometry: polygon > line > point (area feeds the "too large" rule later)
    best = max(records, key=_geom_dim)
    return best["geom"]


def _tag_priority_key(r: dict):
    # tags (incl. name) come from the object with the richest geometry, e.g.
    # the polygon of a square rather than a street with the same wikidata id;
    # the OSM type breaks ties
    return (-_geom_dim(r), _TYPE_ORDER[r["osm_type"]])


# priority for the display name, applied to the merged tags
NAME_TAG_PRIORITY = ["name", "official_name", "alt_name", "short_name", "loc_name"]


def _merge(records: list[dict], wid) -> dict:
    tags: dict = {}
    for r in sorted(records, key=_tag_priority_key):
        for k, v in r["tags"].items():
            tags.setdefault(k, v)  # richest-geometry source wins on conflict
    name = next((tags[k] for k in NAME_TAG_PRIORITY if tags.get(k)), None)
    lon, lat = _rep_point(records)
    geom = _best_geom(records)
    return {
        "wikidata": wid,
        "name": name,
        "tags": tags,
        "lon": lon,
        "lat": lat,
        "geometry_wkt": geom.wkt if (geom is not None and not geom.is_empty) else None,
        "osm_types": ",".join(sorted({r["osm_type"] for r in records})),
        "member_ids": [[r["osm_type"], r["osm_id"]] for r in records],
        "n_osm_objects": len(records),
    }


def dedup(df: pd.DataFrame) -> pd.DataFrame:
    out: list[dict] = []
    has_wd = df[df["wikidata"].notna()]
    no_wd = df[df["wikidata"].isna()]

    for wid, g in has_wd.groupby("wikidata", sort=False):
        out.append(_merge(g.to_dict("records"), wid))
    for rec in no_wd.to_dict("records"):
        out.append(_merge([rec], None))

    return pd.DataFrame(out)


def main() -> None:
    cfg = load_config()
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--in", dest="inp", required=True)
    ap.add_argument("--out", dest="out", required=True)
    args = ap.parse_args()

    raw = collect(args.inp, cfg["dedup"]["wikidata_key"])
    pois = dedup(raw)

    save = pois.copy()
    save["tags"] = save["tags"].apply(lambda d: json.dumps(d, ensure_ascii=False))
    save["member_ids"] = save["member_ids"].apply(lambda m: json.dumps(m, ensure_ascii=False))
    Path(args.out).parent.mkdir(parents=True, exist_ok=True)
    save.to_csv(args.out, index=False)

    with_wd = int(pois["wikidata"].notna().sum())
    print(f"{len(raw)} objects -> {len(pois)} POIs "
          f"({with_wd} with wikidata, {len(pois) - with_wd} without) -> {args.out}")


if __name__ == "__main__":
    main()