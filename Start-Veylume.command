#!/usr/bin/env bash
set -euo pipefail
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$DIR"
chmod +x "$DIR/setup.sh" "$DIR/start.sh"
if [ ! -f "$DIR/.env" ] || [ ! -f "$DIR/backend/target/backend-0.0.1-SNAPSHOT.jar" ]; then
  "$DIR/setup.sh"
fi
(sleep 5 && open "http://localhost:8080") >/dev/null 2>&1 &
exec "$DIR/start.sh"
