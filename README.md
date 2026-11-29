# Master's Thesis

Supplementary material of the master's thesis "Towards Solving the Tourist Trip Design Problem: A Comparison of Attribute-Based and Item-Based Preference Elicitation" — Leo Nobis, M.Sc. Media Informatics, Hochschule Düsseldorf, 2026.

The study system recommends a walking route through Düsseldorf from preferences that a user states either per category (Slider) or per POI (Swipe). Appendix F of the thesis lists this material.

[`docs/demo.mp4`](docs/demo.mp4) is a demo video that goes through the study system, so it can be seen without running it.

https://github.com/user-attachments/assets/2693d47c-91ad-4737-95c4-662f7c16139c



## Structure

| Path | Content |
|------|---------|
| `apps/web/` | Web app of the study system (React, TypeScript) |
| `apps/server/` | Backend of the study system (Spring Boot, Kotlin) |
| `apps/etl/` | ETL pipeline that builds the POI catalog from OpenStreetMap and Wikidata (Python); `catalog/` holds the catalog of the study |
| `infra/` | Deployment: PostGIS database, OSRM routing engine, Caddy reverse proxy |
| `apps/thesis/analysis/` | Scripts for the result figures and the offline analysis of the Slider profiles |
| `apps/thesis/latex/` | LaTeX source of the thesis |

## Running the study system locally

Requires Docker, JDK 25, Node.js and [uv](https://docs.astral.sh/uv/) (plus osmium-tool for the ETL pipeline).

```bash
docker compose -f infra/docker-compose.yml up -d     # PostGIS and OSRM
cd apps/server && ./gradlew bootRun                   # creates the schema; stop it (Ctrl+C) once it has started
cd apps/etl && make load-catalog                      # load the POI catalog of the study into the import schema
cd apps/server && ./gradlew bootRun --args='--spring.profiles.active=import'   # copy the catalog into the app tables, backend on :8080
cd apps/web && npm install && npm run dev             # web app on :5173
```

`make load-catalog` only fills the `import` schema. The backend copies the POIs and category prototypes into its own tables when it starts with the `import` profile, and keeps running afterwards. Later starts need no profile.

The study is only reachable through a single-use invite link. To go through it, create an invite on the backend (`local-dev-secret` is the default admin secret):

```bash
curl -X POST localhost:8080/admin/invites \
  -H 'Content-Type: application/json' -H 'X-Admin-Secret: local-dev-secret' \
  -d '{"label": "local test"}'
```

Open the returned `inviteLink` (`http://localhost:5173/invite/<token>`) in the browser. Each link works once; create a new invite for every run. `"count": n` creates several at once, and `apps/server/requests/research.http` has the same request for the IntelliJ HTTP client.

To rebuild the catalog from OpenStreetMap and Wikidata instead, run the ETL pipeline (`make all && make load`, see `apps/etl/README.md`). Each app and `infra/` have their own README with details; `infra/caddy/README.md` describes remote study sessions and invite links.

## Not included

To protect personal data, the repository does not contain the registration form of the thesis or any data of the study participants. The questionnaire, the interview guide and the consent text are in the appendix of the thesis.
