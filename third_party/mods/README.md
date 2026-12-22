# Bundled mods

`<Minecraft version>.txt` lists the mods that go into Vantage's jar for that version, each as its own mod, unchanged. The
build downloads them from Modrinth and stops if a file's SHA-1 isn't the one on the list.

To add or update one, change its line (`project version-id sha1 version`) in every list, so all versions keep the same
features, and update `NOTICES.md`, which says who made each one, its licence and where its source is. Check the licence
first: some don't allow bundling.

Fabric loads the newest copy, so a player's own newer one in the mods folder wins.
