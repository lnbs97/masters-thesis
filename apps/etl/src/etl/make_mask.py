"""Generate a spatial mask (circle around a lon/lat point) as GeoJSON.

Center/radius come from the Makefile's CENTER_LON/CENTER_LAT/RADIUS_KM
variables (no geocoding — look coordinates up once yourself, e.g. via
nominatim.openstreetmap.org/ui/search.html or by right-clicking a point on
openstreetmap.org).
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path

from pyproj import Transformer
from shapely.geometry import Point, mapping
from shapely.ops import transform

to_utm = Transformer.from_crs("EPSG:4326", "EPSG:25832", always_xy=True).transform
to_wgs = Transformer.from_crs("EPSG:25832", "EPSG:4326", always_xy=True).transform


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--lon", type=float, default=6.7943)
    ap.add_argument("--lat", type=float, default=51.2198)
    ap.add_argument("--radius-km", type=float, default=5.0)
    ap.add_argument("--out", type=Path, default=Path("mask.geojson"))
    args = ap.parse_args()

    circle = transform(to_wgs, transform(to_utm, Point(args.lon, args.lat)).buffer(args.radius_km * 1000))
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(json.dumps({"type": "Feature", "properties": {}, "geometry": mapping(circle)}))
    print(f"center=({args.lon:.5f}, {args.lat:.5f}) radius={args.radius_km}km -> {args.out}")


if __name__ == "__main__":
    main()
