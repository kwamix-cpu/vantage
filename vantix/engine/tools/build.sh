#!/bin/sh
# Rebuilds the jars in ../maven from ../Polydium-1.4.48-source.zip and Vantage's changes. Needs Java 25, Python 3 and curl.
# Usage: build.sh <Minecraft version>...
set -e
here=$(cd "$(dirname "$0")" && pwd)
vantage=$(cd "$here/../../.." && pwd)
version=$(sed -n 's/^vantix_engine_version=//p' "$vantage/gradle.properties")
work=${WORK:-$(mktemp -d)}
[ -n "$WORK" ] || trap 'rm -rf "$work"' EXIT
for mc in "$@"; do
    mkdir -p "$work/mods-$mc" "$work/p-$mc" "$work/source"
    unzip -qo "$here/../Polydium-1.4.48-source.zip" -d "$work/source"
    names=
    while read -r v name project id sha1; do
        [ "$v" = "$mc" ] || continue
        jar="$work/mods-$mc/$name.jar"
        [ -f "$jar" ] || curl -sfL -o "$jar" "https://api.modrinth.com/maven/maven/modrinth/$project/$id/$project-$id.jar"
        echo "$sha1  $jar" | sha1sum -c --quiet
        names="$names $name"
    done < "$here/mods.txt"
    python3 -I "$here/prepare.py" "$work/source/Polydium-main" "$work/$mc" "$mc" "$version" "$(sed -n 's/^loader_min=//p' "$vantage/versions/$mc/gradle.properties")" $names
    cp "$here/build.gradle" "$here/settings.gradle" "$work/p-$mc/"
    echo "org.gradle.jvmargs=-Xmx2G" > "$work/p-$mc/gradle.properties"
    "$vantage/gradlew" -p "$work/p-$mc" build --console=plain -Pvantage="$vantage" -Pmc="$mc" -Psrc="$work/$mc" -Pmods="$work/mods-$mc" -Pvantix="$version"
    mkdir -p "$here/../maven/vantix/engine/$version+$mc"
    cp "$work/p-$mc/build/libs/vantix-$version+$mc.jar" "$here/../maven/vantix/engine/$version+$mc/engine-$version+$mc.jar"
done
