#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

if [ ! -f "$ROOT_DIR/.env" ]; then
  echo "Missing .env file. Run ./setup.sh first."
  exit 1
fi

set -a
# shellcheck disable=SC1091
. "$ROOT_DIR/.env"
set +a

# Ensure Ollama is running
if command -v ollama >/dev/null 2>&1; then
  if ! curl -sf http://127.0.0.1:11434/api/tags >/dev/null 2>&1; then
    echo "Starting Ollama..."
    nohup ollama serve >/tmp/veylume-ollama.log 2>&1 &
    sleep 2
  fi
fi

# Ensure Docker PostgreSQL is running (if Docker is installed & running)
if command -v docker >/dev/null 2>&1 && docker info >/dev/null 2>&1; then
  if docker ps -a --format '{{.Names}}' | grep -qx 'veylume-postgres'; then
    docker start veylume-postgres >/dev/null
  fi
fi

JAR_PATH="$ROOT_DIR/backend/target/backend-0.0.1-SNAPSHOT.jar"
if [ ! -f "$JAR_PATH" ]; then
  echo "Backend JAR not found. Run ./setup.sh first."
  exit 1
fi

export FRAUDGPT_FRONTEND_DIR="$ROOT_DIR/frontend/dist"
export SPRING_WEB_RESOURCES_STATIC_LOCATIONS="classpath:/static/,file:${ROOT_DIR}/frontend/dist/"
export FRAUDGPT_CORS_ALLOWED_ORIGINS="${FRAUDGPT_CORS_ALLOWED_ORIGINS:-http://localhost:8080,http://127.0.0.1:8080,http://localhost:5173}"
export FRAUDGPT_AUTH_COOKIE_SECURE="${FRAUDGPT_AUTH_COOKIE_SECURE:-false}"
export FRAUDGPT_OLLAMA_MODEL="${FRAUDGPT_OLLAMA_MODEL:-qwen3.5:4b}"

echo "Starting Veylume on http://localhost:8080 (Ctrl+C to stop)"
echo "Model: $FRAUDGPT_OLLAMA_MODEL"
exec java -jar "$JAR_PATH"
