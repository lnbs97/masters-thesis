FROM ghcr.io/project-osrm/osrm-backend:v26.8.0-debian

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl ca-certificates osmium-tool \
    && update-ca-certificates \
    && rm -rf /var/lib/apt/lists/*

COPY entrypoint.sh /entrypoint.sh
RUN chmod +x /entrypoint.sh

ENTRYPOINT ["/entrypoint.sh"]
