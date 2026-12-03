#!/usr/bin/env bash
# ==============================================================================
# SwarmForge Universal 5-Language I18n, Tooltip & Hardcoded String Audit Launcher
# ==============================================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/../.." && pwd)"
cd "$ROOT_DIR"

# Run native Bash 5-Language & UI Audit first
./scripts/i18n/audit-i18n-and-hardcoded-strings.sh "$@"

# If --sync or --fix-encoding is requested and Python 3 is installed, run Python synchronizer
if [[ "$*" == *"--sync"* || "$*" == *"--fix-encoding"* || "$*" == *"--all"* ]]; then
    if command -v python3 >/dev/null 2>&1; then
        python3 scripts/i18n/i18n_validator_and_translator.py "$@"
    elif command -v python >/dev/null 2>&1; then
        python scripts/i18n/i18n_validator_and_translator.py "$@"
    fi
fi
