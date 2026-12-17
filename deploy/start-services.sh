#!/usr/bin/env bash
set -euo pipefail

BASE_DIR="/opt/videohub"
APP_DIR="$BASE_DIR/apps"
CFG_DIR="$BASE_DIR/config"
LOG_DIR="$BASE_DIR/logs"
RUN_DIR="$BASE_DIR/run"
mkdir -p "$LOG_DIR" "$RUN_DIR"

# Load OSS credentials and shared env vars
if [ -f "$BASE_DIR/.env" ]; then
  set -a
  # shellcheck disable=SC1091
  source "$BASE_DIR/.env"
  set +a
fi

# Service definitions: "name:port:xmx"
SERVICES=(
  "hub-user:8081:256m"
  "hub-video:8082:384m"
  "hub-media-worker:8083:384m"
  "hub-community:8084:256m"
  "hub-analytics:8085:256m"
  "hub-business:8086:256m"
  "hub-gateway:8080:256m"
)

port_open() {
  (echo >/dev/tcp/127.0.0.1/"$1") >/dev/null 2>&1
}

echo "=== Starting VideoHub 7 Microservices ==="
for item in "${SERVICES[@]}"; do
  IFS=':' read -r svc port xmx <<< "$item"
  if port_open "$port"; then
    echo "[SKIP] $svc already listening on 127.0.0.1:$port"
    continue
  fi

  jar_file=$(ls "$APP_DIR"/"$svc"*.jar 2>/dev/null | head -n 1 || true)
  if [ -z "$jar_file" ]; then
    echo "[ERR]  JAR not found for $svc in $APP_DIR"
    exit 1
  fi

  nohup java \
    -Xms128m -Xmx"$xmx" \
    -XX:+UseG1GC \
    -XX:MaxMetaspaceSize=160m \
    -Dfile.encoding=UTF-8 \
    -Duser.timezone=Asia/Shanghai \
    -jar "$jar_file" \
    --spring.config.additional-location="optional:file:$CFG_DIR/$svc.properties" \
    > "$LOG_DIR/$svc.log" 2>&1 &

  echo $! > "$RUN_DIR/$svc.pid"
  echo "[START] $svc (PID $!, Xmx=$xmx) -> port $port"
done

echo ""
echo "Waiting up to 120s for all 7 services to come online..."
for _ in $(seq 1 60); do
  pending=0
  for item in "${SERVICES[@]}"; do
    IFS=':' read -r svc port _ <<< "$item"
    if ! port_open "$port"; then
      pending=$((pending + 1))
    fi
  done
  [ "$pending" -eq 0 ] && break
  sleep 2
done

echo ""
all_ok=1
for item in "${SERVICES[@]}"; do
  IFS=':' read -r svc port _ <<< "$item"
  if port_open "$port"; then
    printf "[OK]   %-18s 127.0.0.1:%s\n" "$svc" "$port"
  else
    printf "[FAIL] %-18s port %s not ready (check %s/%s.log)\n" "$svc" "$port" "$LOG_DIR" "$svc"
    all_ok=0
  fi
done

if [ "$all_ok" -ne 1 ]; then
  exit 1
fi
echo ""
echo "All 7 VideoHub microservices are UP."
