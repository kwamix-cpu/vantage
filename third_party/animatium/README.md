# Animatium

Vantage ships Animatium 4.4.1 by Mixces and lowercasebtw for 1.7 and 1.8 visuals. It is a separate mod (`animatium`)
inside Vantage's jar, under `META-INF/jars/`.

- Licence: GNU GPL 3.0 with a linking exception for Minecraft (`LICENSE`)
- Source: `Animatium-4.4.1-source.zip`, the project's own 4.4.1 release for each Minecraft version, from
  https://github.com/Legacy-Visuals-Project/Animatium (commits 64edbfd for 1.21.11, 673f4e7 for 26.2, ed14bee for 26.3).
  Animatium 4.5 and later use another licence and must not replace it here.
- `maven/`: the built jar for each Minecraft version, which Vantage's build puts in its own jar
- `tools/build.sh <Minecraft version>...`: builds those jars from the source zip

## What Vantage's build changes (December 2026)

- The settings screen: Animatium normally needs YetAnotherConfigLib. `tools/settings/` replaces it, so there is no extra
  mod to install. The config file (`config/animatium3.json`) keeps its format.
- It accepts every Fabric Loader that Vantage does (checked with 0.17.3 on 1.21.11 and 0.19.3 on 26.2 and 26.3).
  Fabric Language Kotlin stays at 1.13.13 for the same reason: 1.14 needs Loader 0.19.5.
- Its settings screen and its group in Minecraft's Controls are called Old Animations, the name Vantage's menu uses.
  The mod itself keeps its name and authors.
- One import in the 1.21.11 sources that named a class of a newer Minecraft.
- Mod Menu's update check is off, because this copy updates with Vantage.

These changes are under the same licence as Animatium (GPL 3.0), and `tools/prepare.py` makes all of them.

To use another version of it, put its jar in the mods folder: Fabric loads the newest one.
