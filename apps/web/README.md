# web

Web app of the study system: React 19, TypeScript, Vite, Mantine, TanStack Query and MapLibre GL.

A participant redeems an invite and goes through the blocks Baseline, Swipe and Slider (preferences → route → questionnaire), followed by a final comparison. The backend decides which step is shown (`GET /api/research/progress`). The admin view under `/admin` shows the participants, the POI catalog and the recommendation trace of each route; it needs the admin secret of the backend.

## Structure

| Path | Content |
|---|---|
| `src/study/` | Study flow and its screens |
| `src/admin/` | Admin view |
| `src/api/` | API client and DTO types (mirrors of the backend DTOs) |
| `src/components/`, `src/routes/` | Shared components, routing |

## Run

Requires Node.js and the backend on `http://localhost:8080`.

```bash
npm install
npm run dev     # http://localhost:5173
npm test
npm run build   # npm run build -- --mode study for the remote study setup (infra/caddy)
```

Environment variables (see `.env.example`): `VITE_API_URL`, `VITE_MAP_STYLE_URL`.
