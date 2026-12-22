#!/bin/sh
# Rebuilds the jars in ../maven from ../Animatium-4.4.1-source.zip. Needs Java 25 and Python 3.
# Usage: build.sh <Minecraft version>...
set -e
here=$(cd "$(dirname "$0")" && pwd)
vantage=$(cd "$here/../../.." && pwd)
work=${WORK:-$(mktemp -d)}
[ -n "$WORK" ] || trap 'rm -rf "$work"' EXIT
for mc in "$@"; do
    mkdir -p "$work/src" && unzip -qo "$here/../Animatium-4.4.1-source.zip" "$mc/*" -d "$work/src"
    rm -rf "$work/$mc"
    python3 -I "$here/prepare.py" "$work/src/$mc" "$work/$mc" "$mc" "$(sed -n 's/^loader_min=//p' "$vantage/versions/$mc/gradle.properties")"
    # Mod Menu's API: compiled against Vantage's stand-ins, left out of the jar
    mkdir -p "$work/$mc/stubs" && cp -r "$vantage/src/main/java/com" "$work/$mc/stubs/"
    mkdir -p "$work/p-$mc" && cp "$here/build.gradle" "$here/settings.gradle" "$work/p-$mc/"
    echo "kotlin.stdlib.default.dependency=false" > "$work/p-$mc/gradle.properties"
    "$vantage/gradlew" -p "$work/p-$mc" build --console=plain -Pvantage="$vantage" -Pmc="$mc" -Psrc="$work/$mc"
    v="4.4.1+$mc-fabric"
    mkdir -p "$here/../maven/org/visuals/legacy/animatium/$v"
    cp "$work/p-$mc/build/libs/animatium-$v.jar" "$here/../maven/org/visuals/legacy/animatium/$v/"
done
