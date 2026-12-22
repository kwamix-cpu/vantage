#!/bin/sh
# Makes the jar in ../maven from Polyfrost's Polydium 1.4.48 for Minecraft 26.2. Needs Java 25.
# Usage: build.sh <polydium-1.4.48+26.2.jar> <class path with Minecraft, Fabric Loader, their libraries and asm-commons>
set -e
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/original" "$work/jar"
unzip -qo "$1" -d "$work/original"
cp -R "$work/original/." "$work/jar"
rm "$work/jar/org/polyfrost/polydium/client/"PolydiumConfig*.class
javac -proc:none -nowarn --release 21 -cp "$work/original:$2" -d "$work/jar" "$here"/../src/org/polyfrost/polydium/client/*.java
java -cp "$2" "$here/Port.java" "$work/jar"
cp "$here/../LICENSE.md" "$work/jar/LICENSE_polydium.md"
out="$here/../maven/org/polyfrost/polydium/1.4.48+26.2"
mkdir -p "$out"
jar cfm "$out/polydium-1.4.48+26.2.jar" "$work/jar/META-INF/MANIFEST.MF" -C "$work/jar" .
