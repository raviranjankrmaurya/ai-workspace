#!/usr/bin/env bash
# Reclaims Docker disk space before a rebuild. Safe by default: it never touches named volumes
# (your Postgres data lives in one), only build cache, dangling images and stopped containers.
set -euo pipefail

echo "== disk before =="
df -h /var/lib/docker 2>/dev/null || df -h /
docker system df || true

echo
echo "== removing build cache, unused images and stopped containers =="
docker builder prune -af || true
docker image prune -af || true
docker container prune -f || true

echo
echo "== disk after =="
df -h /var/lib/docker 2>/dev/null || df -h /
docker system df || true

cat <<'NOTE'

Named volumes (ratvic_postgres-data, ratvic_redis-data, ratvic_artifact-data) were NOT touched.
If you still need space and accept losing local data:  docker compose down -v
NOTE
