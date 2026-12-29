#!/usr/bin/env bash
set -euo pipefail

# Veylume — One-Command Local Setup (macOS & Linux)
# Installs/checks Ollama, picks a model matching your system RAM,
# generates local secrets in .env, starts PostgreSQL via Docker,
# and builds the React UI + Spring Boot backend.

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

echo "=========================================="
echo "  Veylume — Private Local AI Setup"
echo "  100% local. Zero cloud. Free forever."
echo "=========================================="
echo ""
echo "PRIVACY & LOCAL EXECUTION GUARANTEE:"
echo "  - We do NOT connect to OpenAI, NVIDIA, Meta, or any cloud AI server."
echo "  - The entire AI model is downloaded directly onto YOUR computer."
echo "  - All prompts, replies, files, and saved chats stay 100% local."
echo "  - You can pick ANY Ollama model that fits your system's RAM."
echo ""

# 1. Detect System RAM (in GB)
OS_NAME="$(uname -s)"
if [ "$OS_NAME" = "Darwin" ]; then
  RAM_BYTES="$(sysctl -n hw.memsize)"
  RAM_GB=$(( RAM_BYTES / 1024 / 1024 / 1024 ))
elif [ -f /proc/meminfo ]; then
  RAM_KB="$(awk '/MemTotal/ {print $2}' /proc/meminfo)"
  RAM_GB=$(( RAM_KB / 1024 / 1024 ))
else
  RAM_GB=8
fi

echo "Detected OS:  $OS_NAME"
echo "Detected RAM: ${RAM_GB} GB"

# 2. Recommend model based on RAM
if [ "$RAM_GB" -le 5 ]; then
  DEFAULT_MODEL="qwen2.5:0.5b"
  TIER_NOTE="4 GB tier — lightweight chat & basic Q&A"
elif [ "$RAM_GB" -le 10 ]; then
  DEFAULT_MODEL="qwen2.5:3b"
  TIER_NOTE="8 GB tier — fast everyday chat, emails & notes"
elif [ "$RAM_GB" -le 20 ]; then
  DEFAULT_MODEL="qwen3.5:4b"
  TIER_NOTE="16 GB tier — balanced reasoning, coding & Tamil/English"
elif [ "$RAM_GB" -le 48 ]; then
  DEFAULT_MODEL="qwen2.5:14b"
  TIER_NOTE="32 GB tier — strong coding, long documents & complex tasks"
elif [ "$RAM_GB" -le 96 ]; then
  DEFAULT_MODEL="qwen2.5:32b"
  TIER_NOTE="64 GB+ tier — high-capability local reasoning"
else
  DEFAULT_MODEL="llama3.3:70b"
  TIER_NOTE="125 GB+ tier — largest flagship open-weight local models"
fi

echo "Recommended:  $DEFAULT_MODEL ($TIER_NOTE)"
echo "Browse all models anytime at: https://ollama.com/library"
echo ""
read -r -p "Use model [$DEFAULT_MODEL]? (Press Enter to accept or type any Ollama model): " USER_MODEL
MODEL="${USER_MODEL:-$DEFAULT_MODEL}"

# 3. Check & optionally install required tools
OS_NAME_CHECK="$(uname -s)"
if ! command -v java >/dev/null 2>&1 && [ "$OS_NAME_CHECK" = "Darwin" ] && command -v brew >/dev/null 2>&1; then
  read -r -p "Java 21 not found. Install via Homebrew now? [Y/n]: " INSTALL_JAVA
  INSTALL_JAVA="${INSTALL_JAVA:-Y}"
  if [[ "$INSTALL_JAVA" =~ ^[Yy]$ ]]; then
    brew install openjdk@21
    export PATH="/opt/homebrew/opt/openjdk@21/bin:/usr/local/opt/openjdk@21/bin:$PATH"
  fi
fi
if ! command -v node >/dev/null 2>&1 && [ "$OS_NAME_CHECK" = "Darwin" ] && command -v brew >/dev/null 2>&1; then
  read -r -p "Node.js not found. Install via Homebrew now? [Y/n]: " INSTALL_NODE
  INSTALL_NODE="${INSTALL_NODE:-Y}"
  if [[ "$INSTALL_NODE" =~ ^[Yy]$ ]]; then
    brew install node
  fi
fi

missing=0
if ! command -v java >/dev/null 2>&1; then
  echo "MISSING: Java 21 is required. Install from https://adoptium.net/"
  missing=1
fi
if ! command -v node >/dev/null 2>&1 || ! command -v npm >/dev/null 2>&1; then
  echo "MISSING: Node.js 18+ and npm are required. Install from https://nodejs.org/"
  missing=1
fi
if ! command -v openssl >/dev/null 2>&1; then
  echo "MISSING: openssl is required to generate local secrets."
  missing=1
fi
if [ "$missing" -ne 0 ]; then
  echo ""
  echo "Please install the missing prerequisite(s) above and re-run ./setup.sh"
  exit 1
fi

# 4. Install Ollama if missing
if ! command -v ollama >/dev/null 2>&1; then
  echo ""
  echo "Ollama is not installed."
  read -r -p "Install Ollama now from https://ollama.com? [Y/n]: " INSTALL_OLLAMA
  INSTALL_OLLAMA="${INSTALL_OLLAMA:-Y}"
  if [[ "$INSTALL_OLLAMA" =~ ^[Yy]$ ]]; then
    if [ "$OS_NAME" = "Darwin" ] && command -v brew >/dev/null 2>&1; then
      brew install --cask ollama || brew install ollama
    else
      curl -fsSL https://ollama.com/install.sh | sh
    fi
  else
    echo "Skipped Ollama installation. Install it manually from https://ollama.com before running ./start.sh."
  fi
fi

# 5. Start Ollama & pull selected model
if command -v ollama >/dev/null 2>&1; then
  if ! curl -sf http://127.0.0.1:11434/api/tags >/dev/null 2>&1; then
    echo "Starting Ollama in the background..."
    nohup ollama serve >/tmp/veylume-ollama.log 2>&1 &
    sleep 3
  fi
  echo "Downloading full AI model '$MODEL' directly onto YOUR machine..."
  echo "(No cloud API is used — once downloaded, it runs completely offline from your hardware.)"
  ollama pull "$MODEL"
fi

# 6. Create .env with fresh local secrets (never overwrites existing .env)
if [ ! -f "$ROOT_DIR/.env" ]; then
  JWT_SECRET="$(openssl rand -base64 48 | tr -d '\n')"
  DB_PASS="$(openssl rand -hex 20)"
  umask 077
  cat > "$ROOT_DIR/.env" <<EOF
# Auto-generated local secrets — NEVER commit this file.
DB_PASSWORD=${DB_PASS}
VEYLUME_JWT_SECRET=${JWT_SECRET}
VEYLUME_OLLAMA_MODEL=${MODEL}
VEYLUME_CORS_ALLOWED_ORIGINS=http://localhost:8080,http://127.0.0.1:8080,http://localhost:5173
VEYLUME_AUTH_COOKIE_SECURE=false
EOF
  chmod 600 "$ROOT_DIR/.env"
  echo "Created .env with fresh local secrets (permissions 600)."
else
  echo "Keeping existing .env file unchanged."
fi

# 7. Start local PostgreSQL database via Docker Compose (if available)
if command -v docker >/dev/null 2>&1 && docker info >/dev/null 2>&1; then
  echo "Starting local PostgreSQL 17 database (Docker)..."
  docker compose up -d db
  echo "Waiting for PostgreSQL to be ready..."
  for i in $(seq 1 20); do
    if docker exec veylume-postgres pg_isready -U veylume_app -d veylume >/dev/null 2>&1; then
      echo "PostgreSQL is ready!"
      break
    fi
    sleep 1
  done
else
  echo ""
  echo "NOTE: Docker is not running. Make sure you have local PostgreSQL 17 running:"
  echo "  Database: veylume | User: veylume_app | Host: 127.0.0.1:5432"
  echo "  Password: matches DB_PASSWORD in your .env file"
fi

# 8. Build frontend (same-origin root serving)
echo ""
echo "Building React frontend..."
(cd "$ROOT_DIR/frontend" && npm ci && VITE_BASE_PATH=/ VITE_API_BASE_URL=/api npm run build)

# 9. Build Spring Boot backend JAR
echo ""
echo "Building Spring Boot backend..."
(cd "$ROOT_DIR/backend" && ./mvnw package -DskipTests)

echo ""
echo "=========================================="
echo "  Setup complete!"
echo "  Run:  ./start.sh"
echo "  Open: http://localhost:8080"
echo "=========================================="
