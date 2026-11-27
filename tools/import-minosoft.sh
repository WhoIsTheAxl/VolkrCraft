#!/usr/bin/env bash
# Carves the portable core out of a Minosoft checkout.
#
# Minosoft ships as a single Gradle module, so "core" is a package-level cut
# rather than a module that already exists. The excludes below were chosen by
# grepping which packages touch JavaFX, LWJGL, Clikt, JLine or OSHI.
#
# Usage: tools/import-minosoft.sh /path/to/Minosoft-master
set -euo pipefail

SRC="${1:?usage: import-minosoft.sh <minosoft-checkout>}"
HERE="$(cd "$(dirname "$0")/.." && pwd)"
PKG="$HERE/core/src/main/java/de/bixilon/minosoft"

if [ ! -d "$SRC/src/main/java/de/bixilon/minosoft" ]; then
  echo "not a Minosoft checkout: $SRC" >&2
  exit 1
fi

rm -rf "$HERE/core/src/main/java/de"
mkdir -p "$HERE/core/src/main/java/de/bixilon"

echo "copying de/bixilon from $SRC"
cp -a "$SRC/src/main/java/de/bixilon" "$HERE/core/src/main/java/de/"
# Minosoft keeps a couple of vendored classes in a root-level package.
if [ -d "$SRC/src/main/java/example" ]; then
  cp -a "$SRC/src/main/java/example" "$HERE/core/src/main/java/"
fi

# Nothing is excluded: the baseline is "Minosoft compiles as one JVM module".
# Subtracting the desktop parts is the porting work, tracked in
# tools/boundary-allowlist.txt and docs/STATUS.md.

# Resources: mappings, block models, texture lists, tool metadata.
mkdir -p "$HERE/core/src/main/resources"
if [ -d "$SRC/src/main/resources" ]; then
  cp -a "$SRC/src/main/resources/." "$HERE/core/src/main/resources/"
fi

echo "core packages: $(ls "$PKG" | tr '\n' ' ')"
echo "files: $(find "$PKG" -name '*.kt' -o -name '*.java' | wc -l)"
