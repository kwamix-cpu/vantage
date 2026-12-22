# Bundled mods

Every jar in `<Minecraft version>/` goes into Vantage's jar for that version as its own mod, unchanged. To add or remove
one, add or delete its jar (named after its mod id) and update `NOTICES.md`, which lists who made each one, its licence
and where its source is. Check the licence first: some don't allow bundling.

Fabric loads the newest copy, so a player's own newer one in the mods folder wins.

26.3 carries only the ones that load on it; the rest of the 26.2 ones crash or refuse to start there.
