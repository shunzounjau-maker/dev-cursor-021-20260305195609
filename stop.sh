#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
for f in backend.pid frontend.pid; do
  if [ -f "$ROOT_DIR/$f" ]; then
    PID="$(cat "$ROOT_DIR/$f")"
    if kill -0 "$PID" 2>/dev/null; then
      kill "$PID" || true
      echo "stopped $f ($PID)"
    fi
    rm -f "$ROOT_DIR/$f"
  fi
done
