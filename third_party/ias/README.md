# In-Game Account Switcher

Vantage ships In-Game Account Switcher by The_Fireplace and VidTu as its account switcher. It is a separate mod
(`ias`) inside Vantage's jar, under `META-INF/jars/`, and its code is not changed.

- Licence: GNU LGPL 3.0 or later (`LICENSE`, `GPL`)
- Source: `In-Game-Account-Switcher-source.zip`, version 9.0.9-SNAPSHOT, from
  https://github.com/The-Fireplace-Minecraft-Mods/In-Game-Account-Switcher
- `maven/`: the built jar for each Minecraft version, which Vantage's build puts in its own jar
- `tools/build.sh <Minecraft version>...`: builds those jars from the source zip

To use another version of it, put its jar in the mods folder: Fabric loads the newest one. Or replace the jar inside
Vantage's.
