<#
.SYNOPSIS
    SwarmForge Workspace Hygiene & Maintenance Script (PowerShell).
.DESCRIPTION
    Safely purges temporary build artifacts, old simulation logs, staging directories,
    and orphan test snapshots while preserving empirical data, sample nests, and sources.
#>

param(
    [switch]$DryRun = $false,
    [switch]$IncludeTarget = $false
)

$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RootPath = (Resolve-Path "$ScriptDir\..").Path
Set-Location $RootPath

Write-Host "================================================================================" -ForegroundColor Cyan
Write-Host " SWARMFORGE WORKSPACE HYGIENE & CLEANUP" -ForegroundColor Cyan
Write-Host "================================================================================" -ForegroundColor Cyan

$cleanedCount = 0

# 1. Clean temporary staging in dist/staging
$stagingDir = Join-Path $RootPath "dist\staging"
if (Test-Path $stagingDir) {
    if ($DryRun) {
        Write-Host "[DRY-RUN] Would remove dist\staging" -ForegroundColor Yellow
    } else {
        Remove-Item -Recurse -Force $stagingDir
        Write-Host "  [CLEAN] Removed dist\staging" -ForegroundColor Green
    }
    $cleanedCount++
}

# 2. Clean old log files in logs/
$logsDir = Join-Path $RootPath "logs"
if (Test-Path $logsDir) {
    $logFiles = Get-ChildItem -Path $logsDir -Filter "*.log*" -File
    foreach ($lf in $logFiles) {
        if ($DryRun) {
            Write-Host "[DRY-RUN] Would remove log: $($lf.Name)" -ForegroundColor Yellow
        } else {
            Remove-Item -Force $lf.FullName
        }
        $cleanedCount++
    }
}

# 3. Clean Maven target directories if requested
if ($IncludeTarget) {
    $targets = Get-ChildItem -Path $RootPath -Directory -Recurse -Filter "target" | Where-Object {
        $_.FullName -notmatch "\\node_modules\\"
    }
    foreach ($t in $targets) {
        if ($DryRun) {
            Write-Host "[DRY-RUN] Would remove $($t.FullName)" -ForegroundColor Yellow
        } else {
            Remove-Item -Recurse -Force $t.FullName
            Write-Host "  [CLEAN] Removed $($t.FullName.Substring($RootPath.Length + 1))" -ForegroundColor Green
        }
        $cleanedCount++
    }
}

Write-Host "================================================================================" -ForegroundColor Cyan
Write-Host " Workspace cleanup completed ($cleanedCount item(s) processed)." -ForegroundColor Green
Write-Host "================================================================================" -ForegroundColor Cyan
