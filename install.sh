#!/usr/bin/env bash
set -euo pipefail

# Veylume — One-Line Terminal Installer (macOS & Linux)
# Usage: curl -fsSL https://raw.githubusercontent.com/defnmeharix/Veylume/main/install.sh | bash

INSTALL_DIR="${VEYLUME_DIR:-$HOME/Veylume}"
REPO_URL="https://github.com/defnmeharix/Veylume.git"

echo "=========================================="
echo "  Veylume — 100% Local AI Installer"
echo "  Zero cloud. Your machine. Free forever."
echo "=========================================="
echo ""

if ! command -v git >/dev/null 2>&1; then
  echo "git is required. Please install git and re-run."
  exit 1
fi

if [ -d "$INSTALL_DIR/.git" ]; then
  echo "Updating existing Veylume folder at $INSTALL_DIR..."
  git -C "$INSTALL_DIR" pull --ff-only
else
  echo "Downloading Veylume to $INSTALL_DIR..."
  git clone --depth 1 "$REPO_URL" "$INSTALL_DIR"
fi

chmod +x "$INSTALL_DIR/setup.sh" "$INSTALL_DIR/start.sh" "$INSTALL_DIR/Start-Veylume.command"
exec "$INSTALL_DIR/setup.sh"
