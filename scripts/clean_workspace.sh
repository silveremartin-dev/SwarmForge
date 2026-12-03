#!/usr/bin/env bash
# ==============================================================================
# SwarmForge Workspace Hygiene & Maintenance Script (Linux / macOS Bash)
# ==============================================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_PATH="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$ROOT_PATH"

echo "================================================================================"
echo " SWARMFORGE WORKSPACE HYGIENE & CLEANUP (BASH)"
echo "================================================================================"

rm -rf dist/staging
rm -f logs/*.log* 2>/dev/null || true

if [[ "${1:-}" == "--include-target" || "${1:-}" == "-IncludeTarget" ]]; then
    find . -maxdepth 2 -type d -name "target" -exec rm -rf {} +
    echo "  [CLEAN] Removed Maven target directories."
fi

echo "  [CLEAN] Workspace cleanup completed."
echo "================================================================================"
