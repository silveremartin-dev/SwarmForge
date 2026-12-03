@echo off
REM ==============================================================================
REM SwarmForge Workspace Hygiene & Maintenance Launcher (Windows Batch)
REM ==============================================================================
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0clean_workspace.ps1" %*
