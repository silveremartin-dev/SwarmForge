@echo off
REM ==============================================================================
REM SwarmForge Universal 5-Language I18n, Tooltip & Hardcoded String Audit Launcher
REM ==============================================================================

cd /d "%~dp0..\.."

REM Always run native PowerShell 5-Language & UI Audit first (zero external dependencies)
powershell -NoProfile -ExecutionPolicy Bypass -File "scripts\i18n\audit-i18n-and-hardcoded-strings.ps1" %*
set AUDIT_EXIT=%ERRORLEVEL%

REM If --sync or --fix-encoding is requested and Python is available, also run Python synchronizer
echo %* | findstr /I "sync fix-encoding all" >nul
if %ERRORLEVEL% EQU 0 (
    where python >nul 2>&1
    if %ERRORLEVEL% EQU 0 (
        python scripts\i18n\i18n_validator_and_translator.py %*
    )
)

exit /b %AUDIT_EXIT%
