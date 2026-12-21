#!/usr/bin/env bash
# ==============================================================================
# SwarmForge - Immediate macOS Release Deployment & Packaging Script
# Generates standalone macOS release bundles (.tar.gz and .zip) with double-clickable .command launchers.
# ==============================================================================

set -euo pipefail

SCRIPT_DIR_INIT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
VERSION="$(sed -n 's:.*<version>\(.*\)</version>.*:\1:p' "$SCRIPT_DIR_INIT/../../pom.xml" | head -n 1)"
if [[ -z "$VERSION" ]]; then
  echo "ERROR: Could not resolve project version from pom.xml. Pass --version explicitly." >&2
  exit 1
fi
SKIP_BUILD=false

while [[ $# -gt 0 ]]; do
  case "$1" in
    --skip-build)
      SKIP_BUILD=true
      shift
      ;;
    --version)
      VERSION="$2"
      shift 2
      ;;
    -v|--ver)
      VERSION="$2"
      shift 2
      ;;
    *)
      if [[ "$1" =~ ^[0-9] ]]; then
        VERSION="$1"
      fi
      shift
      ;;
  esac
done

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
cd "$REPO_ROOT"

echo "=============================================================================="
echo "   🚀 SwarmForge v${VERSION} - macOS Release Packager & Deployer             "
echo "=============================================================================="

if ! command -v java &>/dev/null; then
  echo "[ERROR] 'java' command not found. Please install JDK 21+ and ensure it is on PATH." >&2
  exit 1
fi
if ! command -v mvn &>/dev/null; then
  echo "[ERROR] 'mvn' command not found. Please install Apache Maven 3.9+ and ensure it is on PATH." >&2
  exit 1
fi

if [ "$SKIP_BUILD" = false ]; then
  echo ""
  echo "[1/4] Building Maven modules (Core, Server, Editor, Client, Compute, Plugins)..."
  mvn clean install -pl swarmforge-editor,swarmforge-server,swarmforge-client,swarmforge-compute,swarmforge-plugins -am -DskipTests
  echo ""
  echo "[2/4] Resolving runtime dependencies..."
  mvn dependency:copy-dependencies \
    -pl swarmforge-editor,swarmforge-server,swarmforge-client,swarmforge-compute \
    -am \
    -DincludeScope=runtime \
    -DoutputDirectory=target/libs
else
  echo ""
  echo "[SKIP] Skipping Maven build (--skip-build specified)."
fi

DIST_DIR="$REPO_ROOT/dist"
RELEASE_DIR="$DIST_DIR/release"
STAGING_DIR="$DIST_DIR/staging/macos-bundle"

rm -rf "$STAGING_DIR"
mkdir -p "$STAGING_DIR/lib"
mkdir -p "$RELEASE_DIR"

echo ""
echo "[3/4] Assembling macOS distribution bundle..."

# Copy Module JARs
for mod in server editor client compute core plugins; do
  JAR_FILE=$(find "swarmforge-$mod/target" -maxdepth 1 -name "swarmforge-$mod-*.jar" ! -name "*original*" ! -name "*sources*" ! -name "*javadoc*" 2>/dev/null | head -1 || true)
  if [ -n "$JAR_FILE" ] && [ -f "$JAR_FILE" ]; then
    cp "$JAR_FILE" "$STAGING_DIR/swarmforge-$mod.jar"
  fi
done

# Copy third-party runtime libraries (POSIX cp -f for macOS BSD cp compatibility)
find . -type d -name "libs" -path "*/target/libs" | while read -r libdir; do
  cp -f "$libdir"/*.jar "$STAGING_DIR/lib/" 2>/dev/null || true
done

# Regenerate aggregated Javadoc for every release (respecting --skip-build)
if [ "$SKIP_BUILD" = false ] && [ -f "scripts/build/generate-javadoc.sh" ]; then
    bash scripts/build/generate-javadoc.sh || echo "[WARNING] Javadoc regeneration had warnings; continuing."
fi
[ -d "javadoc" ]            && cp -r "javadoc"            "$STAGING_DIR/"
# Copy sample nests, configurations and licenses
[ -d "samplenests" ]        && cp -r "samplenests"        "$STAGING_DIR/"
[ -f "Dockerfile" ]         && cp "Dockerfile"            "$STAGING_DIR/"
[ -f "docker-compose.yml" ] && cp "docker-compose.yml"    "$STAGING_DIR/"
[ -f "envoy.yaml" ]         && cp "envoy.yaml"            "$STAGING_DIR/"
[ -f "prometheus.yml" ]     && cp "prometheus.yml"        "$STAGING_DIR/"
[ -f "LICENSE" ]            && cp "LICENSE"               "$STAGING_DIR/"
[ -f "README.md" ]          && cp "README.md"             "$STAGING_DIR/"

# Generate macOS Launcher Scripts (.command & .sh)
cat > "$STAGING_DIR/run-editor.command" << 'EOF'
#!/usr/bin/env bash
cd "$(dirname "$0")"
java -Xmx4g \
     --enable-native-access=ALL-UNNAMED \
     --add-modules jdk.incubator.vector \
     -cp "swarmforge-editor.jar:swarmforge-client.jar:swarmforge-core.jar:swarmforge-server.jar:lib/*" \
     org.swarmforge.client.Launcher "$@"
EOF

cat > "$STAGING_DIR/run-server.command" << 'EOF'
#!/usr/bin/env bash
cd "$(dirname "$0")"
java -Xmx4g \
     --enable-native-access=ALL-UNNAMED \
     --add-modules jdk.incubator.vector \
     -cp "swarmforge-server.jar:swarmforge-core.jar:lib/*" \
     org.swarmforge.server.SwarmForgeServer "$@"
EOF

cat > "$STAGING_DIR/run-client.command" << 'EOF'
#!/usr/bin/env bash
cd "$(dirname "$0")"
java -Xmx2g \
     --enable-native-access=ALL-UNNAMED \
     --add-modules jdk.incubator.vector \
     -cp "swarmforge-client.jar:swarmforge-core.jar:lib/*" \
     org.swarmforge.client.ClientLauncher "$@"
EOF

cat > "$STAGING_DIR/run-computenode.command" << 'EOF'
#!/usr/bin/env bash
cd "$(dirname "$0")"
java -Xmx4g \
     --enable-native-access=ALL-UNNAMED \
     --add-modules jdk.incubator.vector \
     -cp "swarmforge-compute.jar:swarmforge-core.jar:lib/*" \
     org.swarmforge.compute.ComputeNodeApp "$@"
EOF

cp "$STAGING_DIR/run-editor.command" "$STAGING_DIR/run-editor.sh"
cp "$STAGING_DIR/run-server.command" "$STAGING_DIR/run-server.sh"
cp "$STAGING_DIR/run-client.command" "$STAGING_DIR/run-client.sh"
cp "$STAGING_DIR/run-computenode.command" "$STAGING_DIR/run-computenode.sh"

chmod +x "$STAGING_DIR"/*.command "$STAGING_DIR"/*.sh

echo ""
echo "[4/4] Generating macOS release archives (.tar.gz and .zip)..."

TAR_NAME="SwarmForge-v${VERSION}-macOS-Universal.tar.gz"
ZIP_NAME="SwarmForge-v${VERSION}-macOS-Universal.zip"
TAR_PATH="$RELEASE_DIR/$TAR_NAME"
ZIP_PATH="$RELEASE_DIR/$ZIP_NAME"

tar -czf "$TAR_PATH" -C "$STAGING_DIR" .
if command -v zip &>/dev/null; then
  (cd "$STAGING_DIR" && zip -r -9 -q "$ZIP_PATH" .)
fi

# Checksums
CHECKSUM_FILE="$RELEASE_DIR/SHA256SUMS.txt"
cd "$RELEASE_DIR"
if command -v shasum &>/dev/null; then
  shasum -a 256 "$TAR_NAME" >> "$CHECKSUM_FILE"
  [ -f "$ZIP_NAME" ] && shasum -a 256 "$ZIP_NAME" >> "$CHECKSUM_FILE"
elif command -v sha256sum &>/dev/null; then
  sha256sum "$TAR_NAME" >> "$CHECKSUM_FILE"
  [ -f "$ZIP_NAME" ] && sha256sum "$ZIP_NAME" >> "$CHECKSUM_FILE"
fi

echo "=============================================================================="
echo "   ✅ macOS Release Packages Generated Successfully!                         "
echo "   • Archive (tar.gz) : $TAR_PATH"
[ -f "$ZIP_PATH" ] && echo "   • Archive (zip)    : $ZIP_PATH"
echo "=============================================================================="
