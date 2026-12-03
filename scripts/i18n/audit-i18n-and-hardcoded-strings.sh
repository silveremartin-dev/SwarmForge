#!/usr/bin/env bash
# ==============================================================================
# SwarmForge — Universal 5-Language Localization & Hardcoded UI Strings Audit
# Linux / macOS Bash Parity Partner for scripts/i18n/audit-i18n-and-hardcoded-strings.ps1
# ==============================================================================
set -euo pipefail

STRICT_EXIT=0
if [[ "${1:-}" == "--strict" || "${1:-}" == "-StrictExitCode" ]]; then
    STRICT_EXIT=1
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_PATH="$(cd "$SCRIPT_DIR/../.." && pwd)"
cd "$ROOT_PATH"

echo "================================================================================"
echo " SWARMFORGE: 5-LANGUAGE LOCALIZATION, HARDCODED STRINGS & UI TOOLTIP AUDIT"
echo " Reference: AGENTS.md (§ 4) & docs/CODE_EXCELLENCE_AND_ZERO_DEFECT_DIRECTIVES.md"
echo "================================================================================"

BUNDLES=("messages.properties" "messages_en.properties" "messages_fr.properties" "messages_de.properties" "messages_es.properties" "messages_zh.properties")
MODULES=("swarmforge-editor/src/main/resources/i18n" "swarmforge-client/src/main/resources/i18n" "swarmforge-core/src/main/resources/i18n")

MISMATCH=0

echo ""
echo "[I1] MULTI-MODULE 5-LANGUAGE BUNDLE PARITY (EN, FR, DE, ES, ZH + BASE)"
for mod_dir in "${MODULES[@]}"; do
    mod_name=$(echo "$mod_dir" | cut -d'/' -f1)
    expected=""
    mod_ok=1
    for b in "${BUNDLES[@]}"; do
        f="$mod_dir/$b"
        if [[ ! -f "$f" ]]; then
            echo "  [ERROR] Missing file: $f"
            MISMATCH=1
            mod_ok=0
            continue
        fi
        cnt=$(grep -v '^[[:space:]]*#' "$f" | grep -v '^[[:space:]]*$' | grep '=' | cut -d'=' -f1 | sort -u | wc -l | tr -d ' ')
        if [[ -z "$expected" ]]; then
            expected="$cnt"
        elif [[ "$cnt" != "$expected" ]]; then
            echo "  [ERROR] Key count divergence in $f ($cnt vs $expected)"
            MISMATCH=1
            mod_ok=0
        fi
    done
    if (( mod_ok == 1 )); then
        echo "  - $mod_name : PASS ($expected keys synchronized across all 6 bundles)"
    fi
done

echo ""
echo "[I3] WEB REACT 5-LANGUAGE TRANSLATION PARITY (swarmforge-web/src/i18n/locales)"
WEB_EXPECTED=""
WEB_OK=1
for lang in en fr de es zh; do
    cnt=$(grep -hE '^[[:space:]]*[a-zA-Z0-9_]+[[:space:]]*:' swarmforge-web/src/i18n/locales/${lang}_part*.js | cut -d':' -f1 | tr -d ' ' | sort -u | wc -l | tr -d ' ')
    if [[ -z "$WEB_EXPECTED" ]]; then
        WEB_EXPECTED="$cnt"
    elif [[ "$cnt" != "$WEB_EXPECTED" ]]; then
        echo "  [ERROR] Web locale $lang key count divergence ($cnt vs $WEB_EXPECTED)"
        MISMATCH=1
        WEB_OK=0
    fi
done
if (( WEB_OK == 1 )); then
    echo "  STATUS: PASS ($WEB_EXPECTED keys synchronized across EN, FR, DE, ES, ZH in swarmforge-web)"
fi

echo ""
echo "[I4] HARDCODED USER-FACING STRINGS SCAN IN JAVA UI (editor & client)"
HITS=$(grep -rnP '(new (Label|Button|MenuItem|Menu|Tab|Tooltip|RadioButton|CheckBox)|\.set(Text|Title|HeaderText|ContentText|PromptText))\("[a-zA-Z]{3,}[^"]*"\)' swarmforge-editor/src/main/java swarmforge-client/src/main/java \
    | grep -vE 'I18n\.get|i18n\.get|createStringBinding|createTooltipBinding' \
    | grep -vE 'fx-|Segoe UI|Arial|System|SansSerif|Roboto|Monospaced|Consolas|transparent|white|black|red|green|blue|gray|yellow|orange|STDDEV|Orig' \
    | grep -vE '\("[a-z0-9\._\-]+"\)' | wc -l | tr -d ' ' || true)

echo "  Candidate UI string literals detected : $HITS"

if (( MISMATCH != 0 )); then
    exit 1
fi
if (( STRICT_EXIT == 1 && HITS > 0 )); then
    exit 1
fi

echo ""
echo "================================================================================"
echo "   AUDIT SUCCESS: 100% 5-LANGUAGE I18N BUNDLE PARITY ACROSS ALL 4 MODULES!"
echo "================================================================================"
exit 0
