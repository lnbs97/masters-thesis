# infra

Docker setup of the study system (`docker-compose.yml`).

| Service | Port | Content |
|---|---|---|
| `postgis` | 5432 | PostgreSQL 18 with PostGIS and pgvector (`postgis/Dockerfile`) |
| `osrm-car`, `osrm-foot`, `osrm-bicycle` | 5100, 5101, 5102 | One OSRM instance per transport mode (`osrm/`); not 5000, which macOS uses for AirPlay |
| `caddy` | 8081 | Reverse proxy for remote study sessions, profile `study` (`caddy/`) |

```bash
docker compose up -d                          # database and routing engines
docker compose --profile study up -d caddy    # remote study sessions, see caddy/README.md
```

On the first start, each OSRM container downloads the OpenStreetMap extract of the Düsseldorf region from Geofabrik, crops it to a 20 km box around Düsseldorf Hauptbahnhof and preprocesses it for its profile. The result is kept in a volume and reused on later starts. `OSRM_EXTRACT_URL`, `OSRM_CENTER_LON`, `OSRM_CENTER_LAT` and `OSRM_RADIUS_KM` change the area.
