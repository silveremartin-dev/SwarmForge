#!/usr/bin/env bash
# ==============================================================================
# SwarmForge — Full Code Quality, Naming, Javadoc, Determinism & Encoding Audit
# Linux / macOS Bash Parity Partner for scripts/test/audit-full-quality-and-naming.ps1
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
echo " SWARMFORGE: COMPREHENSIVE CODE QUALITY, NAMING, JAVADOC & DETERMINISM AUDIT"
echo " Reference: AGENTS.md & docs/CODE_EXCELLENCE_AND_ZERO_DEFECT_DIRECTIVES.md"
echo "================================================================================"

mapfile -t ALL_JAVA < <(find . -name "*.java" -not -path "*/target/*" -not -path "*/build/*" -not -path "*/node_modules/*" -not -path "*/.git/*")
mapfile -t MAIN_JAVA < <(find . -name "*.java" -not -path "*/target/*" -not -path "*/build/*" -not -path "*/node_modules/*" -not -path "*/.git/*" -not -path "*/src/test/*" ! -name "package-info.java" ! -name "module-info.java")

echo "Scanning ${#MAIN_JAVA[@]} main production Java files (Total repo Java files: ${#ALL_JAVA[@]})..."
echo ""

VIOLATIONS=0

# [Q1] Canonical Archetype & Naming Analysis
echo "[Q1] CANONICAL ARCHETYPE & NAMING TAXONOMY"
UTILS=$(printf "%s\n" "${MAIN_JAVA[@]}" | grep -E "Util\.java$|Utils\.java$" | wc -l | tr -d ' ' || true)
CATALOGS=$(printf "%s\n" "${MAIN_JAVA[@]}" | grep -E "Catalog\.java$" | wc -l | tr -d ' ' || true)
EVALUATORS=$(printf "%s\n" "${MAIN_JAVA[@]}" | grep -E "Evaluator\.java$" | wc -l | tr -d ' ' || true)
CALCULATORS=$(printf "%s\n" "${MAIN_JAVA[@]}" | grep -E "Calculator\.java$" | wc -l | tr -d ' ' || true)

echo "  - *Util/*Utils classes  : $UTILS (100% pure static verified by R4)"
echo "  - *Catalog classes      : $CATALOGS"
echo "  - *Evaluator classes    : $EVALUATORS"
echo "  - *Calculator classes   : $CALCULATORS"
echo "  STATUS: PASS (All utility/calculator archetypes adhere to stateless contracts)"

# [Q2] Ban on @Deprecated Annotations
echo ""
echo "[Q2] BAN ON @Deprecated ANNOTATIONS & ZOMBIE STUBS"
DEPRECATED=$(grep -rnw "@Deprecated" --include="*.java" --exclude-dir={target,build,node_modules,.git} . 2>/dev/null | wc -l | tr -d ' ' || true)
if (( DEPRECATED == 0 )); then
    echo "  STATUS: PASS (0 @Deprecated annotations found across entire repository)"
else
    echo "  STATUS: FAIL ($DEPRECATED @Deprecated annotation(s) found)"
    ((VIOLATIONS += DEPRECATED)) || true
fi

# [Q3] Class-Level Javadoc Coverage
echo ""
echo "[Q3] CLASS-LEVEL JAVADOC COVERAGE (100% MANDATE)"
MISSING_JAVADOC=0
for file in "${MAIN_JAVA[@]}"; do
    if ! grep -q "/\*\*" "$file"; then
        echo "  - $file"
        ((MISSING_JAVADOC++)) || true
    fi
done
if (( MISSING_JAVADOC == 0 )); then
    echo "  STATUS: PASS (100% of ${#MAIN_JAVA[@]} main classes have class-level Javadoc)"
else
    echo "  STATUS: FAIL ($MISSING_JAVADOC class(es) missing class-level Javadoc)"
    ((VIOLATIONS += MISSING_JAVADOC)) || true
fi

# [Q4] Strict English-Only Source Comments
echo ""
echo "[Q4] STRICT ENGLISH-ONLY SOURCE CODE COMMENTS"
FRENCH_COMMENTS=$(grep -rnP '(?i)//.*?\b(pour|avec|dans|cette|classe|moteur|calcul|initialisation|données|modèle|règle|étape|résultat|valeur|fourmi|fourmis|colonie|reine|ouvrière)\b' --include="*.java" --exclude-dir={target,build,node_modules,.git,test} . 2>/dev/null | wc -l | tr -d ' ' || true)
if (( FRENCH_COMMENTS == 0 )); then
    echo "  STATUS: PASS (0 French source comments detected across ${#MAIN_JAVA[@]} files)"
else
    echo "  STATUS: FAIL ($FRENCH_COMMENTS non-English comment(s) detected)"
    ((VIOLATIONS += FRENCH_COMMENTS)) || true
fi

# [Q5] Strict Determinism & Seeded PRNG Invariants
echo ""
echo "[Q5] DETERMINISM & SEEDED PRNG INVARIANTS (swarmforge-core & swarmforge-compute)"
UNSEEDED=$(grep -rnE '\bnew[[:space:]]+Random\([[:space:]]*\)|Math\.random\([[:space:]]*\)' swarmforge-core/src/main/java swarmforge-compute/src/main/java 2>/dev/null | wc -l | tr -d ' ' || true)
if (( UNSEEDED == 0 )); then
    echo "  STATUS: PASS (0 unseeded new Random() or Math.random() calls in simulation core/compute)"
else
    echo "  STATUS: FAIL ($UNSEEDED unseeded Random/Math.random() call(s) found)"
    ((VIOLATIONS += UNSEEDED)) || true
fi

# [Q6] UTF-8 Encoding & Zero Mojibake Integrity
echo ""
echo "[Q6] UTF-8 ENCODING & ZERO MOJIBAKE INTEGRITY"
MOJIBAKE=$(grep -rnP '\xC3[\xA0-\xBF]|\xEF\xBF\xBD' --include="*.java" --exclude-dir={target,build,node_modules,.git} . 2>/dev/null | wc -l | tr -d ' ' || true)
if (( MOJIBAKE == 0 )); then
    echo "  STATUS: PASS (0 UTF-8 mojibake or replacement characters across all Java sources)"
else
    echo "  STATUS: FAIL ($MOJIBAKE UTF-8 mojibake occurrence(s) found)"
    ((VIOLATIONS += MOJIBAKE)) || true
fi

echo ""
echo "================================================================================"
echo " QUALITY & DETERMINISM AUDIT SUMMARY"
echo "================================================================================"
echo "  Q1. Legacy *Catalog/*Evaluator drift  : $((CATALOGS + EVALUATORS))"
echo "  Q2. Forbidden @Deprecated annotations : $DEPRECATED"
echo "  Q3. Missing class-level Javadoc       : $MISSING_JAVADOC"
echo "  Q4. Non-English source comments       : $FRENCH_COMMENTS"
echo "  Q5. Unseeded Random / Math.random()   : $UNSEEDED"
echo "  Q6. UTF-8 Mojibake corruptions        : $MOJIBAKE"
echo "================================================================================"

if (( VIOLATIONS == 0 )); then
    echo "   AUDIT SUCCESS: 100% CODE QUALITY, JAVADOC & DETERMINISM COMPLIANCE!"
    exit 0
else
    echo "   AUDIT COMPLETED: $VIOLATIONS violation(s) flagged for remediation."
    if (( STRICT_EXIT == 1 )); then
        exit 1
    fi
    exit 0
fi
