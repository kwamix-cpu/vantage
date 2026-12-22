# Vantix

The FPS engine in Vantage. It is its own mod (`vantix`) inside Vantage's jar, for Minecraft 26.3, 26.2 and 1.21.11, and
its settings are on Vantage's Vantix page.

It is made from Polydium 1.4.48 by Polyfrost. Vantage's FPS mods (Sodium, Lithium, Entity Culling and the others in
`third_party/mods`) run next to it unchanged, and Vantix is set up to work with all of them at once. Ephemera 1.12.1 by
Kalib was tried inside it in December 2026 and left out, because the game ran slower with it.

- `Polydium-1.4.48-source.zip`: Polyfrost's sources. Licence: PolyForm Shield 1.0.0 (`LICENSE-Polydium.md`). It doesn't
  allow use in a product that competes with Polyfrost's, so Vantage carries it with the owner's permission, given to
  KwamiX in December 2026.
- `src/`: files that take the place of Polydium's own
- `changes.json`: smaller edits to Polydium's files
- `maven/`: the built jars that Vantage's build puts in its own jar
- `tools/build.sh <Minecraft version>...`: builds those jars

## What Vantage changes

- It runs without OneConfig. Its settings are in `config/vantix.json`, and its warnings are Minecraft toasts.
- Polytone and Animatium no longer switch off its faster ways to draw entities, items and particles.

`tools/stonecut.py` resolves the version comments in the sources, as Stonecutter does in Polydium's own build. The part of
Polydium that runs Iris shaders on Vulkan (`iris-vulkan`) isn't in it.
