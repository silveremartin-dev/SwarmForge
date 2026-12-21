@echo off
REM SwarmForge Benchmarks Launcher (Windows)

echo ========================================
echo   SwarmForge - Benchmarks Launcher
echo ========================================
echo.

cd /d "%~dp0..\.."

echo Building and Running SwarmForge Benchmarks...
call mvn clean package -pl swarmforge-benchmarks -am -DskipTests
if errorlevel 1 (
    echo ERROR: Failed to build SwarmForge Benchmarks.
    pause
    exit /b 1
)

echo Executing Benchmarks...
for %%f in (swarmforge-benchmarks\target\swarmforge-benchmarks-*.jar) do (
    echo %%~nxf | findstr /I "original" >nul || java --add-modules jdk.incubator.vector --enable-native-access=ALL-UNNAMED -jar "%%f" %*
)
