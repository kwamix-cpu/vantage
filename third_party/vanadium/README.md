# Vanadium

Overglow carries Vanadium, KwamiX's own FPS mod, unchanged and as its own mod (`vanadium`) inside Overglow's jar.

- Licence: GNU LGPL 3.0 (`LICENSE`, and the GPL 3.0 it builds on in `GPL`). Parts come from Ephemera (MIT); that notice
  is inside Vanadium's jar.
- Source: https://github.com/kwamix-cpu/Vanadium, folder `vanadium`, tag `v1.0.0`
- `version.txt`: the release that goes in, and the SHA-1 of its jar for each Minecraft version. The build downloads them
  from Vanadium's GitHub releases and stops if a jar isn't the one on the list.

To update it, release Vanadium first, then change the version and the three SHA-1s here. A beta of Vanadium that isn't
released goes in `jars/`, which the build looks in first. It holds 1.0.1-beta.1 now, built from Vanadium's branch
`claude/project-thread-9eg3si`; once that version is released, `jars/` can go.

A newer Vanadium in the mods folder wins, as Fabric loads the newest copy. On 1.21.11 Overglow switches Vanadium's own
Vulkan renderer off once, the first time the two start together (`vantage.compat.Vanadium`): it hasn't been tried on a
real graphics card yet. Players can switch it on under Options > Video Settings > Screen.
