#!/usr/bin/env bash
export MAVEN_OPTS="${MAVEN_OPTS:--Xmx4g -XX:+UseG1GC --add-modules jdk.incubator.vector --enable-native-access=ALL-UNNAMED}"
# SwarmForge Editor (Studio) Launcher (Linux/Mac)

echo "========================================"
echo "  SwarmForge - Editor (Studio) Launcher"
echo "========================================"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR/../.."

DEBUG_OPT=""
HEADLESS_OPT=""
PASSED_ARGS=""

for arg in "$@"; do
    case $arg in
        --debug)
            echo "[INFO] Debug mode active (JDWP agent on port 5006)"
            DEBUG_OPT="-Dexec.jvmArgs=-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5006"
            ;;
        --nogui)
            echo "[INFO] Running editor in No-GUI/Headless mode"
            HEADLESS_OPT="-Djava.awt.headless=true"
            PASSED_ARGS="$PASSED_ARGS --nogui"
            ;;
        *)
            PASSED_ARGS="$PASSED_ARGS $arg"
            ;;
    esac
done

echo "Compiling and installing SwarmForge Core & Editor..."
mvn install -pl swarmforge-editor -am -DskipTests -Dmaven.shade.skip=true -Dmdep.skip=true -q
echo "Launching SwarmForge Editor..."
mvn exec:java -pl swarmforge-editor -q $DEBUG_OPT $HEADLESS_OPT -Dexec.args="$PASSED_ARGS"
