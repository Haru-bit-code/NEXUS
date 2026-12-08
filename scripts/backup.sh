#!/bin/sh
# Dumps the production database to backups/. Restore with pg_restore --clean into the db service.
set -eu
cd "$(dirname "$0")/.."
mkdir -p backups
umask 077
out="backups/nexus-$(date +%Y%m%d-%H%M%S).dump"
docker compose --env-file .env.production -f compose.prod.yaml exec -T db pg_dump -U nexus -Fc nexus > "$out"
echo "$out"
