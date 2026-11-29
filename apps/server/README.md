# server

Backend of the study system: Spring Boot 4, Kotlin, PostgreSQL with PostGIS and pgvector, OSRM for travel times and OR-Tools for the route optimization.

## Structure

One package per bounded context under `src/main/kotlin/de/swipesight/research/backend/`:

| Package | Responsibility |
|---|---|
| `poicatalog` | POI catalog and swipe deck |
| `userprofiling` | Slider and Swipe profiles |
| `recommendation` | Ranking of the candidates against the profile |
| `routing` | MMR selection, OSRM distance matrix, route optimization |
| `tripplanning` | Route generation use case, stored routes and recommendation traces |
| `research` | Study flow: invites, participants, steps, questionnaire |
| `admin` | Read-only API for the admin view of the web app |
| `security`, `web`, `persistence`, `shared` | Session and admin secret, error handling, JSON mapping, shared value types |

The database schema is managed by Flyway (`src/main/resources/db/migration`).

## Run

Requires JDK 25 and the containers from `infra/docker-compose.yml` (PostGIS, OSRM).

```bash
./gradlew bootRun   # http://localhost:8080
./gradlew test      # the integration tests need the PostGIS container
```

The ETL pipeline loads the POI catalog into the `import` schema (`make load-catalog` or `make load` in `apps/etl`); starting the backend with `--args='--spring.profiles.active=import'` then copies it into the app tables. Configuration is in `src/main/resources/application.properties`; for a deployment set `RESEARCH_ADMIN_SECRET`, `INVITE_LINK_BASE` and `WEB_ORIGIN`. Example requests are in `requests/` (IntelliJ HTTP client).
