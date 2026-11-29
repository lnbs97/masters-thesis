# Caddy: single origin for remote study sessions

Participants reach the study through a Cloudflare Tunnel. Caddy gives the web
app and the API one origin, so there is no CORS and the session cookie works.

```
participant -> Cloudflare Tunnel -> Caddy :8081 -> /api/*, POST /invite/*  -> Spring backend (host :8080)
                                                -> everything else        -> static web build (SPA)
```

`/admin/*` is not routed to the backend; it falls through to the SPA.

## Run

1. Build the web app for same-origin API calls (`apps/web/.env.study`):
   `cd apps/web && npm run build -- --mode study`
2. Start the backend with a non-default admin secret (`INVITE_LINK_BASE` is optional, see below):
   `RESEARCH_ADMIN_SECRET=<secret>`
3. `cd infra && docker compose --profile study up -d caddy`
4. `./tunnel.sh` (from `infra/caddy`)
5. `./invite.sh` creates invites against the backend directly (not through the tunnel) and prints the public links.

The `caddy` service is in the `study` profile, so a plain `docker compose up`
does not start it.

## Quick-tunnel helper scripts

- `./tunnel.sh` starts the quick tunnel (step 4) and prints the random
  `*.trycloudflare.com` address. It also exposes the address on
  `localhost:20241`.
- `./invite.sh [count] [label]` creates invites on the local backend and prints
  the full public links for the running tunnel. `RESEARCH_ADMIN_SECRET` must match
  the backend's value (default `local-dev-secret`).

With these, `INVITE_LINK_BASE` is not needed: the app uses relative API paths,
so the tunnel address only matters for the link you send to participants.
Quick-tunnel addresses change on every restart; for the real sessions use a
named tunnel with a fixed hostname.
