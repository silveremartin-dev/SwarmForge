<#
.SYNOPSIS
    SwarmForge Automated Architecture & Zero-Defect Compliance Audit Script.
.DESCRIPTION
    Audits all Java source files across the SwarmForge multi-module repository against
    the standards defined in AGENTS.md and docs/CODE_EXCELLENCE_AND_ZERO_DEFECT_DIRECTIVES.md:
      1. Class Size Ceiling (<= 500 lines across all Java files)
      2. Zero Silent Exception Swallowing (no empty catch blocks)
      3. Zero Duplicate Class Names across production packages
      4. Pure Stateless *Helper / *Util / *Validator / *Formatting Contract (public final, private ctor, zero instance fields)
      5. Canonical Singleton Contract (public final, private ctor, private static final INSTANCE)
      6. *Engine, *System & *Manager Structural Consistency
      7. Explicit Public Visibility & Encapsulation Drift
#>

param(
    [switch]$StrictExitCode = $false
)

$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$rootPath = (Resolve-Path "$ScriptDir\..\..").Path
Set-Location $rootPath

$allJavaFiles = Get-ChildItem -Path $rootPath -Recurse -Filter "*.java" | Where-Object {
    $_.FullName -notmatch "\\(target|build|node_modules|\.git)\\"
}

$mainJavaFiles = $allJavaFiles | Where-Object {
    $_.FullName -notmatch "\\src\\test\\" -and $_.Name -ne "package-info.java" -and $_.Name -ne "module-info.java"
}
$testJavaFiles = $allJavaFiles | Where-Object {
    $_.FullName -match "\\src\\test\\"
}
$metaJavaFiles = $allJavaFiles | Where-Object {
    $_.Name -eq "package-info.java" -or $_.Name -eq "module-info.java"
}

Write-Host "================================================================================" -ForegroundColor Cyan
Write-Host " SWARMFORGE ARCHITECTURE & ZERO-DEFECT COMPLIANCE AUDIT" -ForegroundColor Cyan
Write-Host " Reference: AGENTS.md & docs/CODE_EXCELLENCE_AND_ZERO_DEFECT_DIRECTIVES.md" -ForegroundColor Cyan
Write-Host "================================================================================" -ForegroundColor Cyan
Write-Host ("Total Java Files Scanned : {0} (Main: {1} | Test: {2} | Package/Module-Info: {3})" -f $allJavaFiles.Count, $mainJavaFiles.Count, $testJavaFiles.Count, $metaJavaFiles.Count)

$totalViolations = 0

# ------------------------------------------------------------------------------
# 1. CLASS SIZE CEILING (<= 500 LINES)
# ------------------------------------------------------------------------------
$over500 = @()
$near500 = @()
foreach ($f in $allJavaFiles) {
    $raw = [System.IO.File]::ReadAllText($f.FullName)
    $lineCount = ($raw -split "\r?\n").Count
    $relPath = $f.FullName.Substring($rootPath.Length + 1)
    if ($lineCount -gt 500) {
        $over500 += [PSCustomObject]@{ Class = $f.Name; Lines = $lineCount; Path = $relPath }
    } elseif ($lineCount -ge 475) {
        $near500 += [PSCustomObject]@{ Class = $f.Name; Lines = $lineCount; Path = $relPath }
    }
}

Write-Host "`n[R1] CLASS SIZE CEILING (<= 500 lines)" -ForegroundColor Yellow
if ($over500.Count -eq 0) {
    Write-Host "  STATUS: PASS (100% of $($allJavaFiles.Count) files are <= 500 lines)" -ForegroundColor Green
} else {
    $totalViolations += $over500.Count
    Write-Host "  STATUS: FAIL ($($over500.Count) file(s) exceed 500 lines; $($allJavaFiles.Count - $over500.Count)/$($allJavaFiles.Count) compliant)" -ForegroundColor Red
    $over500 | Sort-Object Lines -Descending | ForEach-Object {
        Write-Host ("    - {0,-38} : {1,4} lines ({2})" -f $_.Class, $_.Lines, $_.Path)
    }
}
if ($near500.Count -gt 0) {
    Write-Host "  INFO: $($near500.Count) file(s) are in the watch zone (475-500 lines):" -ForegroundColor DarkYellow
    $near500 | Sort-Object Lines -Descending | Select-Object -First 10 | ForEach-Object {
        Write-Host ("    ~ {0,-38} : {1,4} lines ({2})" -f $_.Class, $_.Lines, $_.Path)
    }
}

# ------------------------------------------------------------------------------
# 2. ZERO SILENT EXCEPTION SWALLOWING (EMPTY CATCH BLOCKS)
# ------------------------------------------------------------------------------
$emptyCatchFiles = @()
$totalEmptyCatches = 0
foreach ($f in $allJavaFiles) {
    $raw = [System.IO.File]::ReadAllText($f.FullName)
    $matches = [regex]::Matches($raw, "catch\s*\([^)]+\)\s*\{\s*(?:\/\/[^\r\n]*\s*|\/\*[\s\S]*?\*\/\s*)*\}")
    if ($matches.Count -gt 0) {
        $totalEmptyCatches += $matches.Count
        $emptyCatchFiles += [PSCustomObject]@{
            Class = $f.Name
            Count = $matches.Count
            Path  = $f.FullName.Substring($rootPath.Length + 1)
        }
    }
}

Write-Host "`n[R2] ZERO SILENT EXCEPTION SWALLOWING (Empty catch blocks)" -ForegroundColor Yellow
if ($totalEmptyCatches -eq 0) {
    Write-Host "  STATUS: PASS (0 empty catch blocks found)" -ForegroundColor Green
} else {
    $totalViolations += $totalEmptyCatches
    Write-Host "  STATUS: FAIL ($totalEmptyCatches empty catch block(s) across $($emptyCatchFiles.Count) files)" -ForegroundColor Red
    $emptyCatchFiles | Sort-Object Count -Descending | Select-Object -First 15 | ForEach-Object {
        Write-Host ("    - {0,-38} : {1,2} empty catch(es) ({2})" -f $_.Class, $_.Count, $_.Path)
    }
}

# ------------------------------------------------------------------------------
# 3. ZERO DUPLICATE CLASS NAMES ACROSS PACKAGES
# ------------------------------------------------------------------------------
$duplicates = $mainJavaFiles | Group-Object BaseName | Where-Object { $_.Count -gt 1 }
Write-Host "`n[R3] ZERO DUPLICATE CLASS NAMES ACROSS PACKAGES" -ForegroundColor Yellow
if ($duplicates.Count -eq 0) {
    Write-Host "  STATUS: PASS (0 duplicate class names across main sources)" -ForegroundColor Green
} else {
    $totalViolations += $duplicates.Count
    Write-Host "  STATUS: FAIL ($($duplicates.Count) duplicate class name(s) found)" -ForegroundColor Red
    foreach ($d in $duplicates) {
        Write-Host "    - $($d.Name) ($($d.Count) occurrences):"
        foreach ($item in $d.Group) {
            Write-Host "        * $($item.FullName.Substring($rootPath.Length + 1))"
        }
    }
}

# ------------------------------------------------------------------------------
# 4. PURE STATELESS *Helper / *Util / *Validator / *Formatting CONTRACT
# ------------------------------------------------------------------------------
$helperFiles = $mainJavaFiles | Where-Object { $_.BaseName -match "(Helper|Util|Utils|Validator|Formatting|Formatter)$" }
$helperViolations = @()
foreach ($f in $helperFiles) {
    $raw = [System.IO.File]::ReadAllText($f.FullName)
    $isPublicFinal = $raw -match "(?m)^public\s+final\s+class\s+$($f.BaseName)\b"
    $hasPrivCtor = $raw -match "private\s+$($f.BaseName)\s*\("
    $instFields = [regex]::Matches($raw, "(?m)^[ \t]{2,8}(?:private|protected|public)\s+(?!static\b)(?:final\s+)?[A-Za-z0-9_<>\[\]\.]+\s+[a-z][A-Za-z0-9_]*\s*[;=]")
    $reasons = @()
    if (-not $isPublicFinal) { $reasons += "not 'public final class'" }
    if (-not $hasPrivCtor)   { $reasons += "missing private constructor" }
    if ($instFields.Count -gt 0) { $reasons += "has $($instFields.Count) instance field(s) (stateful/injected)" }
    if ($reasons.Count -gt 0) {
        $helperViolations += [PSCustomObject]@{
            Class   = $f.BaseName
            Issues  = ($reasons -join ", ")
            Path    = $f.FullName.Substring($rootPath.Length + 1)
        }
    }
}

Write-Host "`n[R4] PURE STATELESS *Helper / *Util / *Validator / *Formatter CONTRACT ($($helperFiles.Count) classes)" -ForegroundColor Yellow
if ($helperViolations.Count -eq 0) {
    Write-Host "  STATUS: PASS (All $($helperFiles.Count) helper/util/formatter classes are pure static with private constructor)" -ForegroundColor Green
} else {
    $totalViolations += $helperViolations.Count
    Write-Host "  STATUS: FAIL ($($helperViolations.Count)/$($helperFiles.Count) helper/util classes violate pure utility contract)" -ForegroundColor Red
    $helperViolations | ForEach-Object {
        Write-Host ("    - {0,-42} : {1}" -f $_.Class, $_.Issues)
    }
}

# ------------------------------------------------------------------------------
# 5. CANONICAL SINGLETON CONTRACT
# ------------------------------------------------------------------------------
$singletonViolations = @()
$singletonCount = 0
foreach ($f in $mainJavaFiles) {
    $raw = [System.IO.File]::ReadAllText($f.FullName)
    if ($raw -match "public\s+static\s+(?:synchronized\s+)?$($f.BaseName)\s+getInstance\s*\(") {
        $singletonCount++
        $isFinal = $raw -match "(?m)^public\s+final\s+class\s+$($f.BaseName)\b"
        $hasPrivCtor = $raw -match "private\s+$($f.BaseName)\s*\("
        $hasStaticFinal = $raw -match "private\s+static\s+final\s+$($f.BaseName)\s+INSTANCE"
        $reasons = @()
        if (-not $isFinal) { $reasons += "missing 'final' on class" }
        if (-not $hasPrivCtor) { $reasons += "missing private constructor" }
        if (-not $hasStaticFinal) { $reasons += "missing 'private static final INSTANCE'" }
        if ($reasons.Count -gt 0) {
            $singletonViolations += [PSCustomObject]@{
                Class  = $f.BaseName
                Issues = ($reasons -join ", ")
                Path   = $f.FullName.Substring($rootPath.Length + 1)
            }
        }
    }
}

Write-Host "`n[R5] CANONICAL SINGLETON CONTRACT ($singletonCount Singletons)" -ForegroundColor Yellow
if ($singletonViolations.Count -eq 0) {
    Write-Host "  STATUS: PASS (All $singletonCount Singletons are canonical)" -ForegroundColor Green
} else {
    $totalViolations += $singletonViolations.Count
    Write-Host "  STATUS: FAIL ($($singletonViolations.Count)/$singletonCount Singletons deviate from canonical contract)" -ForegroundColor Red
    $singletonViolations | ForEach-Object {
        Write-Host ("    - {0,-38} : {1}" -f $_.Class, $_.Issues)
    }
}

# ------------------------------------------------------------------------------
# 6. *Engine, *System & *Manager STRUCTURAL CONSISTENCY
# ------------------------------------------------------------------------------
$engineSystemManagerIssues = @()

foreach ($f in ($mainJavaFiles | Where-Object { $_.BaseName -match "Engine$" })) {
    $raw = [System.IO.File]::ReadAllText($f.FullName)
    if ($raw -match "interface\s+$($f.BaseName)") { continue }
    $extendsEcs = $raw -match "extends\s+(?:IteratingSystem|BaseSystem|DeterministicParallelIteratingSystem)"
    $implementsSimEngine = $raw -match "implements\s+[^{]*(?:SimulationEngine|SimulationSubsystem)"
    $onlyStatic = ($raw -notmatch "public\s+(?!static\b|class\b|final\b)[A-Za-z0-9_<>\[\],\s]+\s+[a-z][A-Za-z0-9_]*\s*\(") -and ($raw -match "static\s+void|static\s+float|static\s+int|static\s+double")
    if ($extendsEcs) {
        $engineSystemManagerIssues += [PSCustomObject]@{ Class = $f.BaseName; Category = "*Engine"; Issue = "Extends ECS System (should be named *System)" }
    } elseif ($onlyStatic) {
        $engineSystemManagerIssues += [PSCustomObject]@{ Class = $f.BaseName; Category = "*Engine"; Issue = "Purely static utility class masquerading as *Engine (should be *Kernel/*Calculator or stateful Engine)" }
    } elseif (-not $implementsSimEngine) {
        $engineSystemManagerIssues += [PSCustomObject]@{ Class = $f.BaseName; Category = "*Engine"; Issue = "Standalone domain engine without common SimulationSubsystem/Engine contract" }
    }
}

foreach ($f in ($mainJavaFiles | Where-Object { $_.BaseName -match "System$" })) {
    $raw = [System.IO.File]::ReadAllText($f.FullName)
    if ($raw -match "interface\s+$($f.BaseName)") { continue }
    $extendsEcs = $raw -match "extends\s+(?:IteratingSystem|BaseSystem|DeterministicParallelIteratingSystem|EntitySystem)"
    $implementsSubsystem = $raw -match "implements\s+[^{]*SimulationSubsystem"
    if (-not $extendsEcs -and -not $implementsSubsystem) {
        $engineSystemManagerIssues += [PSCustomObject]@{ Class = $f.BaseName; Category = "*System"; Issue = "Does not extend ECS BaseSystem or implement SimulationSubsystem" }
    }
}

foreach ($f in ($mainJavaFiles | Where-Object { $_.BaseName -match "Manager$" })) {
    $raw = [System.IO.File]::ReadAllText($f.FullName)
    $hasPrivCtor = $raw -match "private\s+$($f.BaseName)\s*\("
    $isSingleton = $raw -match "getInstance\s*\("
    if ($hasPrivCtor -and -not $isSingleton) {
        $engineSystemManagerIssues += [PSCustomObject]@{ Class = $f.BaseName; Category = "*Manager"; Issue = "Static utility class with private constructor named *Manager (should be *Helper or *Executor)" }
    }
}

Write-Host "`n[R6] *Engine, *System & *Manager STRUCTURAL CONSISTENCY" -ForegroundColor Yellow
if ($engineSystemManagerIssues.Count -eq 0) {
    Write-Host "  STATUS: PASS (All *Engine, *System and *Manager classes follow unified contracts)" -ForegroundColor Green
} else {
    $totalViolations += $engineSystemManagerIssues.Count
    Write-Host "  STATUS: FAIL ($($engineSystemManagerIssues.Count) structural pattern drifts detected)" -ForegroundColor Red
    $engineSystemManagerIssues | ForEach-Object {
        Write-Host ("    - [{0,-8}] {1,-36} : {2}" -f $_.Category, $_.Class, $_.Issue)
    }
}

# ------------------------------------------------------------------------------
# 7. PACKAGE-PRIVATE TOP-LEVEL CLASSES & ENCAPSULATION DRIFT
# ------------------------------------------------------------------------------
$pkgPrivateClasses = @()
foreach ($f in $mainJavaFiles) {
    $raw = [System.IO.File]::ReadAllText($f.FullName)
    if ($raw -notmatch "(?m)^public\s+(?:abstract\s+|final\s+|sealed\s+|non-sealed\s+)?(?:class|interface|enum|record)\s+$($f.BaseName)\b") {
        $pkgPrivateClasses += [PSCustomObject]@{
            Class = $f.BaseName
            Path  = $f.FullName.Substring($rootPath.Length + 1)
        }
    }
}

Write-Host "`n[R7] EXPLICIT PUBLIC VISIBILITY & ENCAPSULATION" -ForegroundColor Yellow
if ($pkgPrivateClasses.Count -eq 0) {
    Write-Host "  STATUS: PASS (0 package-private top-level classes)" -ForegroundColor Green
} else {
    $totalViolations += $pkgPrivateClasses.Count
    Write-Host "  STATUS: FAIL ($($pkgPrivateClasses.Count) package-private top-level classes lacking explicit 'public' contract)" -ForegroundColor Red
    $pkgPrivateClasses | Select-Object -First 15 | ForEach-Object {
        Write-Host ("    - {0,-42} ({1})" -f $_.Class, $_.Path)
    }
}

Write-Host "`n================================================================================" -ForegroundColor Cyan
Write-Host " AUDIT SUMMARY" -ForegroundColor Cyan
Write-Host "================================================================================" -ForegroundColor Cyan
Write-Host ("  R1. Classes > 500 lines               : {0}" -f $over500.Count)
Write-Host ("  R2. Empty catch blocks                : {0} (across {1} files)" -f $totalEmptyCatches, $emptyCatchFiles.Count)
Write-Host ("  R3. Duplicate class names             : {0}" -f $duplicates.Count)
Write-Host ("  R4. Non-compliant *Helper/*Util       : {0} / {1}" -f $helperViolations.Count, $helperFiles.Count)
Write-Host ("  R5. Non-canonical Singletons          : {0} / {1}" -f $singletonViolations.Count, $singletonCount)
Write-Host ("  R6. *Engine/*System/*Manager drifts   : {0}" -f $engineSystemManagerIssues.Count)
Write-Host ("  R7. Package-private top-level classes : {0}" -f $pkgPrivateClasses.Count)
Write-Host "================================================================================" -ForegroundColor Cyan

if ($totalViolations -eq 0) {
    Write-Host "   AUDIT SUCCESS: 100% CODEBASE ARCHITECTURAL COMPLIANCE!" -ForegroundColor Green
    exit 0
} else {
    Write-Host "   AUDIT COMPLETED: $totalViolations issue(s) flagged for remediation." -ForegroundColor Red
    if ($StrictExitCode) { exit 1 }
    exit 0
}
