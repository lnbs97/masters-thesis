#!/bin/bash
set -euo pipefail

DATA_DIR=/data
PROFILE=${OSRM_PROFILE:-car}
PROFILE_LUA="/opt/${PROFILE}.lua"
EXTRACT_URL=${OSRM_EXTRACT_URL:-https://download.geofabrik.de/europe/germany/nordrhein-westfalen/duesseldorf-regbez-latest.osm.pbf}
# The extract is cropped to a box around the center before preprocessing, which
# keeps the routing graph small. The default is Düsseldorf Hauptbahnhof with the
# largest search radius of the web app (20 km).
CENTER_LON=${OSRM_CENTER_LON:-6.7943}
CENTER_LAT=${OSRM_CENTER_LAT:-51.2198}
RADIUS_KM=${OSRM_RADIUS_KM:-20}

RAW_FILE="$DATA_DIR/$(basename "$EXTRACT_URL")"
PBF_FILE="${RAW_FILE%.osm.pbf}_${CENTER_LON}_${CENTER_LAT}_${RADIUS_KM}km.osm.pbf"
OSRM_FILE="${PBF_FILE%.osm.pbf}.osrm"
# osrm-customize writes *.osrm.mldgr last, so it marks finished preprocessing
COMPLETE_MARKER="${OSRM_FILE}.mldgr"

if [ ! -f "$PROFILE_LUA" ]; then
    echo "Unknown OSRM_PROFILE '$PROFILE' - no profile at $PROFILE_LUA" >&2
    exit 1
fi

if [ ! -f "$COMPLETE_MARKER" ]; then
    echo "No preprocessed OSRM data found for profile '$PROFILE' - preparing $EXTRACT_URL"
    mkdir -p "$DATA_DIR"
    if [ ! -f "$RAW_FILE" ]; then
        curl -fL --retry 3 -o "$RAW_FILE" "$EXTRACT_URL"
    fi
    BBOX=$(awk -v lon="$CENTER_LON" -v lat="$CENTER_LAT" -v r="$RADIUS_KM" 'BEGIN {
        pi = atan2(0, -1); dlat = r / 111.32; dlon = r / (111.32 * cos(lat * pi / 180))
        printf "%.5f,%.5f,%.5f,%.5f", lon - dlon, lat - dlat, lon + dlon, lat + dlat }')
    echo "Cropping to $BBOX"
    osmium extract -b "$BBOX" --overwrite -o "$PBF_FILE" "$RAW_FILE"
    osrm-extract -p "$PROFILE_LUA" "$PBF_FILE"
    osrm-partition "$OSRM_FILE"
    osrm-customize "$OSRM_FILE"
else
    echo "Reusing preprocessed OSRM data for profile '$PROFILE' at $OSRM_FILE"
fi

exec osrm-routed --algorithm mld "$OSRM_FILE"
