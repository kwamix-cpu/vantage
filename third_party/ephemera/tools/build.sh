#!/bin/sh
# Rebuilds the jars in ../maven from ../Ephemera-1.12.1-source.zip. Needs Java 25 and Python 3.
# Usage: build.sh <Minecraft version>...
set -e
here=$(cd "$(dirname "$0")" && pwd)
work=${WORK:-$(mktemp -d)}
[ -n "$WORK" ] || trap 'rm -rf "$work"' EXIT
unzip -qo "$here/../Ephemera-1.12.1-source.zip" -d "$work"
src="$work/Ephemera-1.12.1"
python3 -I "$here/prepare.py" "$src"
for mc in "$@"; do
    sh "$src/gradlew" -p "$src" -Pephemera.minecraft="$mc" build --console=plain
    v="1.12.1+$mc"
    out="$here/../maven/com/ephemera/ephemera/$v"
    mkdir -p "$out"
    cp "$(find "$src/build" -path '*/libs/*' -name "ephemera-1.12.1-mc$mc.jar")" "$out/ephemera-$v.jar"
done
