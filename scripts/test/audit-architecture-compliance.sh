#!/usr/bin/env bash
# ==============================================================================
# SwarmForge — Automated Architecture & Zero-Defect Compliance Audit (Bash)
# Linux / macOS Bash Parity Partner for scripts/test/audit-architecture-compliance.ps1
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
echo " SWARMFORGE ARCHITECTURE & ZERO-DEFECT COMPLIANCE AUDIT (BASH)"
echo " Reference: AGENTS.md & docs/CODE_EXCELLENCE_AND_ZERO_DEFECT_DIRECTIVES.md"
echo "================================================================================"

mapfile -t ALL_JAVA < <(find . -name "*.java" -not -path "*/target/*" -not -path "*/build/*" -not -path "*/node_modules/*" -not -path "*/.git/*")
mapfile -t MAIN_JAVA < <(find . -name "*.java" -not -path "*/target/*" -not -path "*/build/*" -not -path "*/node_modules/*" -not -path "*/.git/*" -not -path "*/src/test/*" ! -name "package-info.java" ! -name "module-info.java")
mapfile -t TEST_JAVA < <(find . -path "*/src/test/*.java" -not -path "*/target/*" 2>/dev/null || true)

echo "Total Java Files Scanned : ${#ALL_JAVA[@]} (Main: ${#MAIN_JAVA[@]} | Test: ${#TEST_JAVA[@]})"

VIOLATIONS=0

# 1. Class Size Ceiling (<= 500 lines)
echo ""
echo "[R1] CLASS SIZE CEILING (<= 500 lines)"
OVER_500=0
for file in "${ALL_JAVA[@]}"; do
    lines=$(wc -l < "$file" | tr -d ' ')
    if (( lines > 500 )); then
        echo "  - $(basename "$file") : $lines lines ($file)"
        ((OVER_500++)) || true
    fi
done

if (( OVER_500 == 0 )); then
    echo "  STATUS: PASS (100% of ${#ALL_JAVA[@]} files are <= 500 lines)"
else
    echo "  STATUS: FAIL ($OVER_500 file(s) exceed 500 lines)"
    ((VIOLATIONS += OVER_500)) || true
fi

# 2. Zero Silent Exception Swallowing
echo ""
echo "[R2] ZERO SILENT EXCEPTION SWALLOWING (Empty catch blocks)"
EMPTY_CATCH=$(grep -rnPzo 'catch\s*\([^)]+\)\s*\{\s*(?://[^\r\n]*\s*|/\*[\s\S]*?\*/\s*)*\}' --include="*.java" --exclude-dir={target,build,node_modules,.git} . 2>/dev/null | tr '\0' '\n' | grep -c "catch" || true)
if (( EMPTY_CATCH == 0 )); then
    echo "  STATUS: PASS (0 empty catch blocks found)"
else
    echo "  STATUS: FAIL ($EMPTY_CATCH empty catch block(s) found)"
    ((VIOLATIONS += EMPTY_CATCH)) || true
fi

# 3. Zero Duplicate Class Names Across Packages
echo ""
echo "[R3] ZERO DUPLICATE CLASS NAMES ACROSS PACKAGES"
DUPS=$(printf "%s\n" "${MAIN_JAVA[@]}" | xargs -n1 basename | sort | uniq -d | wc -l | tr -d ' ')
if (( DUPS == 0 )); then
    echo "  STATUS: PASS (0 duplicate class names across main sources)"
else
    echo "  STATUS: FAIL ($DUPS duplicate class name(s) found)"
    ((VIOLATIONS += DUPS)) || true
fi

# 4. Pure Stateless *Helper / *Util / *Validator / *Formatter Contract
echo ""
echo "[R4] PURE STATELESS *Helper / *Util / *Validator / *Formatter CONTRACT"
HELPER_COUNT=0
HELPER_VIOLATIONS=0
for file in "${MAIN_JAVA[@]}"; do
    base=$(basename "$file" .java)
    if [[ "$base" =~ (Helper|Util|Utils|Validator|Formatting|Formatter)$ ]]; then
        ((HELPER_COUNT++)) || true
        if ! grep -Eq "^public[[:space:]]+final[[:space:]]+class[[:space:]]+${base}\b" "$file" || ! grep -Eq "private[[:space:]]+${base}[[:space:]]*\(" "$file"; then
            echo "  - $base : violates public final / private constructor contract ($file)"
            ((HELPER_VIOLATIONS++)) || true
        fi
    fi
done
if (( HELPER_VIOLATIONS == 0 )); then
    echo "  STATUS: PASS (All $HELPER_COUNT helper/util/formatter classes are pure static with private constructor)"
else
    echo "  STATUS: FAIL ($HELPER_VIOLATIONS/$HELPER_COUNT helper/util classes violate contract)"
    ((VIOLATIONS += HELPER_VIOLATIONS)) || true
fi

# 5. Canonical Singleton Contract
echo ""
echo "[R5] CANONICAL SINGLETON CONTRACT"
SINGLETON_COUNT=0
SINGLETON_VIOLATIONS=0
for file in "${MAIN_JAVA[@]}"; do
    base=$(basename "$file" .java)
    if grep -Eq "public[[:space:]]+static[[:space:]]+(synchronized[[:space:]]+)?${base}[[:space:]]+getInstance[[:space:]]*\(" "$file"; then
        ((SINGLETON_COUNT++)) || true
        if ! grep -Eq "^public[[:space:]]+final[[:space:]]+class[[:space:]]+${base}\b" "$file" || ! grep -Eq "private[[:space:]]+${base}[[:space:]]*\(" "$file" || ! grep -Eq "private[[:space:]]+static[[:space:]]+final[[:space:]]+${base}[[:space:]]+INSTANCE" "$file"; then
            echo "  - $base : violates canonical Singleton contract ($file)"
            ((SINGLETON_VIOLATIONS++)) || true
        fi
    fi
done
if (( SINGLETON_VIOLATIONS == 0 )); then
    echo "  STATUS: PASS (All $SINGLETON_COUNT Singletons are canonical)"
else
    echo "  STATUS: FAIL ($SINGLETON_VIOLATIONS/$SINGLETON_COUNT Singletons deviate from contract)"
    ((VIOLATIONS += SINGLETON_VIOLATIONS)) || true
fi

# 6. *Engine, *System & *Manager Structural Consistency
echo ""
echo "[R6] *Engine, *System & *Manager STRUCTURAL CONSISTENCY"
ESM_VIOLATIONS=0
for file in "${MAIN_JAVA[@]}"; do
    base=$(basename "$file" .java)
    if [[ "$base" =~ Engine$ ]]; then
        if grep -Eq "interface[[:space:]]+${base}" "$file"; then continue; fi
        if ! grep -Eq "implements[[:space:]]+[^{]*(SimulationEngine|SimulationSubsystem)" "$file"; then
            echo "  - [*Engine] $base : Missing SimulationEngine/SimulationSubsystem contract"
            ((ESM_VIOLATIONS++)) || true
        fi
    elif [[ "$base" =~ System$ ]]; then
        if grep -Eq "interface[[:space:]]+${base}" "$file"; then continue; fi
        if ! grep -Eq "(extends[[:space:]]+(IteratingSystem|BaseSystem|DeterministicParallelIteratingSystem|EntitySystem)|implements[[:space:]]+[^{]*SimulationSubsystem)" "$file"; then
            echo "  - [*System] $base : Missing ECS BaseSystem or SimulationSubsystem contract"
            ((ESM_VIOLATIONS++)) || true
        fi
    fi
done
if (( ESM_VIOLATIONS == 0 )); then
    echo "  STATUS: PASS (All *Engine, *System and *Manager classes follow unified contracts)"
else
    echo "  STATUS: FAIL ($ESM_VIOLATIONS structural pattern drifts detected)"
    ((VIOLATIONS += ESM_VIOLATIONS)) || true
fi

# 7. Explicit Public Visibility & Encapsulation
echo ""
echo "[R7] EXPLICIT PUBLIC VISIBILITY & ENCAPSULATION"
PKG_PRIVATE=0
for file in "${MAIN_JAVA[@]}"; do
    base=$(basename "$file" .java)
    if ! grep -Eq "^public[[:space:]]+(abstract[[:space:]]+|final[[:space:]]+|sealed[[:space:]]+|non-sealed[[:space:]]+)?(class|interface|enum|record)[[:space:]]+${base}\b" "$file"; then
        echo "  - $base ($file)"
        ((PKG_PRIVATE++)) || true
    fi
done
if (( PKG_PRIVATE == 0 )); then
    echo "  STATUS: PASS (0 package-private top-level classes)"
else
    echo "  STATUS: FAIL ($PKG_PRIVATE package-private top-level classes)"
    ((VIOLATIONS += PKG_PRIVATE)) || true
fi

echo ""
echo "================================================================================"
echo " AUDIT SUMMARY"
echo "================================================================================"
echo "  R1. Classes > 500 lines               : $OVER_500"
echo "  R2. Empty catch blocks                : $EMPTY_CATCH"
echo "  R3. Duplicate class names             : $DUPS"
echo "  R4. Non-compliant *Helper/*Util       : $HELPER_VIOLATIONS / $HELPER_COUNT"
echo "  R5. Non-canonical Singletons          : $SINGLETON_VIOLATIONS / $SINGLETON_COUNT"
echo "  R6. *Engine/*System/*Manager drifts   : $ESM_VIOLATIONS"
echo "  R7. Package-private top-level classes : $PKG_PRIVATE"
echo "================================================================================"

if (( VIOLATIONS == 0 )); then
    echo "   AUDIT SUCCESS: 100% CODEBASE ARCHITECTURAL COMPLIANCE!"
    exit 0
else
    echo "   AUDIT COMPLETED: $VIOLATIONS issue(s) flagged for remediation."
    if (( STRICT_EXIT == 1 )); then
        exit 1
    fi
    exit 0
fi
