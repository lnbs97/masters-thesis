#!/usr/bin/env bash
# Starts a Cloudflare quick tunnel to Caddy. The metrics port lets invite.sh
# look up the (random) public hostname.
exec cloudflared tunnel --url http://localhost:8081 --metrics localhost:20241
