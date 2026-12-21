#!/bin/sh
# Rebuilds the jars in ../maven from ../In-Game-Account-Switcher-source.zip. Needs Java 25 and Python 3.
# Usage: build.sh <Minecraft version>...
set -e
here=$(cd "$(dirname "$0")" && pwd)
vantage=$(cd "$here/../../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/src"
unzip -q "$here/../In-Game-Account-Switcher-source.zip" -d "$work/src"
for mc in "$@"; do
    python3 -I "$here/prepare.py" "$work/src/In-Game-Account-Switcher-main" "$work/$mc" "$mc"
    # Mod Menu's API: compiled against Vantage's stand-ins, left out of the jar
    mkdir -p "$work/$mc/stubs" && cp -r "$vantage/src/main/java/com" "$work/$mc/stubs/"
    mkdir "$work/p-$mc" && cp "$here/build.gradle" "$here/settings.gradle" "$work/p-$mc/"
    "$vantage/gradlew" -p "$work/p-$mc" build -Pvantage="$vantage" -Pmc="$mc" -Psrc="$work/$mc"
    v="9.0.9-SNAPSHOT+$mc-fabric"
    mkdir -p "$here/../maven/ru/vidtu/ias/IAS/$v"
    cp "$work/p-$mc/build/libs/IAS-$v.jar" "$here/../maven/ru/vidtu/ias/IAS/$v/"
done
