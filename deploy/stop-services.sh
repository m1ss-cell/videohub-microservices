#!/usr/bin/env bash
set -euo pipefail

RUN_DIR="/opt/videohub/run"
SERVICES=(hub-gateway hub-business hub-analytics hub-community hub-media-worker hub-video hub-user)

echo "=== Stopping VideoHub 7 Microservices ==="
for svc in "${SERVICES[@]}"; do
  pid_file="$RUN_DIR/$svc.pid"
  if [ -f "$pid_file" ]; then
    pid=$(cat "$pid_file" 2>/dev/null || true)
    if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
      kill "$pid" 2>/dev/null || true
      for _ in $(seq 1 15); do
        kill -0 "$pid" 2>/dev/null || break
        sleep 1
      done
      if kill -0 "$pid" 2>/dev/null; then
        kill -9 "$pid" 2>/dev/null || true
      fi
      echo "[STOP] $svc (PID $pid)"
    fi
    rm -f "$pid_file"
  fi
done

# Fallback: clean up any lingering jars on ports 8080-8086
for port in 8080 8081 8082 8083 8084 8085 8086; do
  pid=$(ss -tlnp "sport = :$port" 2>/dev/null | sed -n 's/.*pid=\([0-9]*\).*/\1/p' | head -n 1 || true)
  if [ -n "$pid" ]; then
    kill -9 "$pid" 2>/dev/null || true
    echo "[STOP] killed remaining PID $pid on port $port"
  fi
done

echo "All 7 VideoHub microservices stopped."
