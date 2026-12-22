# Ephemera

Vantage ships Ephemera 1.12.1 by Kalib, an engine that speeds up drawing, loading and memory use. It is a separate mod
(`ephemera`) inside Vantage's jar, under `META-INF/jars/`, for Minecraft 26.2 and 26.3. It doesn't exist for 1.21.11.

- Licence: MIT (`LICENSE`)
- Source: `Ephemera-1.12.1-source.zip`, from https://github.com/kalibsolomon-pixel/Ephemera
- `maven/`: the built jar for each Minecraft version, which Vantage's build puts in its own jar
- `tools/build.sh <Minecraft version>...`: builds those jars from the source zip

## What Vantage's build changes

`tools/prepare.py` makes these changes. The first two only affect the settings a new player starts with:

- Its visual effects (smooth fog, dynamic lights, chunk fade and so on) start off. Players can turn them on in Video
  Settings.
- It leaves hiding what's behind walls to Vantage, which hides more, so it isn't worked out twice.
- Next to Polydium 1.4.48 on 26.2 it leaves out the parts in `tools/polydium-clashes.txt`, which crash the game or make it
  slower together. Next to any other Polydium it changes nothing.

Ephemera needs Fabric Loader 0.20.0. On an older one, Vantage starts without it.

To use another version of it, put its jar in the mods folder: Fabric loads the newest one.
