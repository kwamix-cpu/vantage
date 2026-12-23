# Vantix's engine

Vantix's drawing engine. It's its own mod (`vantix_engine`) inside Vantix's jar, for
Minecraft 26.3, 26.2 and 1.21.11, and its settings are on Vantix's Advanced page.

Vantix's own code is in `vantix/src`. The engine is built from Polydium 1.4.48 by Polyfrost, with the changes below.
Its parts are being replaced by Vantix's own one after another.

- `Polydium-1.4.48-source.zip`: Polyfrost's sources. Licence: PolyForm Shield 1.0.0 (`LICENSE-Polydium.md`). It doesn't
  allow use in a product that competes with Polyfrost's, so Vantix carries it with the owner's permission, given to
  KwamiX in December 2026.
- `src/`: files that take the place of Polydium's own
- `changes.json`: smaller edits to Polydium's files
- `replaced.json`: parts of Polydium that Vantix has its own version of. They are left out of the engine, and the build stops if
  Vantix's version isn't there
- `maven/`: the built jars that Vantix's build puts in its jar
- `tools/build.sh <Minecraft version>...`: builds those jars

## What is changed

- It runs without OneConfig. Its settings are in `config/vantix.json`, and its warnings are Minecraft toasts.
- Polytone and Animatium no longer switch off its faster ways to draw entities, items and particles.

`tools/stonecut.py` resolves the version comments in the sources, as Stonecutter does in Polydium's own build. The part of
Polydium that runs Iris shaders on Vulkan (`iris-vulkan`) isn't in it.
