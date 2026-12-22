# Polydium

Vantage's combined 26.2 jar ships Polydium 1.4.48 by Polyfrost. It is a separate mod (`polydium`) inside Vantage's jar,
under `META-INF/jars/`. `-Ppolydium=true` puts it in.

- Licence: PolyForm Shield 1.0.0 (`LICENSE.md`). It doesn't allow use in a product that competes with Polyfrost's, so Vantage
  carries it with the owner's permission, given to KwamiX in December 2026.
- `maven/`: the jar that Vantage's build puts in its own jar
- `tools/build.sh <polydium-1.4.48+26.2.jar> <launch classpath>`: makes that jar from Polyfrost's own

## What Vantage changes

- It runs without OneConfig. Its settings are in `config/polydium-vantage.json`, and Vantage's Performance page has switches
  for the main ones.
- Its warnings show as Minecraft toasts.

Ephemera leaves out the parts that clash with it (see `third_party/ephemera/README.md`).
