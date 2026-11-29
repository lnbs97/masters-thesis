#!/usr/bin/env bash
# Creates invites on the local backend and prints the public links for the
# currently running quick tunnel (tunnel.sh).
# Usage: ./invite.sh [count] [label]
# Env:   RESEARCH_ADMIN_SECRET (default: local-dev-secret), BACKEND_URL (default: http://localhost:8080)
set -euo pipefail

count="${1:-1}"
label="${2:-}"
backend="${BACKEND_URL:-http://localhost:8080}"
secret="${RESEARCH_ADMIN_SECRET:-local-dev-secret}"

hostname=$(curl -fsS -m 5 localhost:20241/quicktunnel \
  | python3 -c 'import json,sys; print(json.load(sys.stdin)["hostname"])') \
  || { echo "No tunnel found - is tunnel.sh running?" >&2; exit 1; }

body=$(COUNT="$count" LABEL="$label" python3 -c \
  'import json,os; print(json.dumps({"count": int(os.environ["COUNT"]), "label": os.environ["LABEL"] or None}))')

curl -fsS -m 10 -X POST "$backend/admin/invites" \
  -H "Content-Type: application/json" \
  -H "X-Admin-Secret: $secret" \
  -d "$body" \
  | python3 -c '
import json, sys
host = sys.argv[1]
for invite in json.load(sys.stdin):
    print("https://" + host + "/invite/" + invite["token"])
' "$hostname"
