#!/usr/bin/env bash
set -euo pipefail

DUMP_DIR="/opt/videohub/db"
CONTAINER="videohub-postgres"

if [ ! -f "$DUMP_DIR/globals.sql" ] || [ ! -f "$DUMP_DIR/video_hub.dump" ]; then
  echo "[ERR] Missing $DUMP_DIR/globals.sql or $DUMP_DIR/video_hub.dump"
  exit 1
fi

echo "=== Waiting for PostgreSQL container ($CONTAINER) ==="
for _ in $(seq 1 30); do
  if docker exec "$CONTAINER" pg_isready -U postgres -d video_hub >/dev/null 2>&1; then
    break
  fi
  sleep 2
done

echo "=== Restoring PostgreSQL roles (globals.sql) ==="
docker cp "$DUMP_DIR/globals.sql" "$CONTAINER:/tmp/globals.sql"
docker exec -i "$CONTAINER" psql -U postgres -d postgres -f /tmp/globals.sql || true

echo "=== Restoring video_hub database (schemas + tables + data) ==="
docker cp "$DUMP_DIR/video_hub.dump" "$CONTAINER:/tmp/video_hub.dump"
docker exec -i "$CONTAINER" pg_restore -U postgres -d video_hub --clean --if-exists /tmp/video_hub.dump || true

echo "=== Verifying schemas ==="
docker exec -i "$CONTAINER" psql -U postgres -d video_hub -c "\dn"
echo "Database restore finished."
