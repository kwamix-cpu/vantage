# Mods to build against

Vantix's jar carries no mods by other people. It does get along with some that players add themselves: with Sodium
installed, Vantix leaves the drawing of the world to it and shows its video settings on its own screen. The code for that
needs those mods when it's compiled, and only then.

`<Minecraft version>.txt` lists them for that version (`project version-id sha1 version`). The build downloads them from
Modrinth and stops if a file's SHA-1 isn't the one on the list.
