# Third-party notices

## KWAMSTER

Vantage's hit tiers (their order, labels, default colours and default sounds) follow
KWAMSTER 1.1.0 by builtdoor. The custom crosshair (`vantage.crosshair`: its shapes and pixel geometry,
which `CrosshairShapes` is ported from, its four colour states and defaults, the hit flash, and drawing it
through vanilla's crosshair sprites in `CrosshairMixin`) is adapted from KWAMSTER's crit-aware crosshair.
KWAMSTER is released under the MIT License:

```
MIT License

Copyright (c) builtdoor

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Combat Tracker

Vantage's jump reset detection (`vantage.combat.JumpResets`: timing the real jump against the
damage event on the client's clock, the lookback, cooldown and air/ground windows) and the idea of
carrying shared stats in the link fragment are adapted from Combat Tracker by builtdoor, released
under the same MIT License as above (Copyright (c) 2026 builtdoor).

## Recon

Vantage's measurement of the opponent's reach on hits they land on you (`vantage.combat.OppReach`:
the hitbox and eye history, the ping-sized window, lining up their eye a few ticks after the hit with
your hitbox from about one ping earlier, the motion allowance, and throwing out launched, laggy or
teleporting samples) is adapted from Recon 1.0.0-rc.2 by Liba (`track/ReachTracker.java`), released
under the MIT License:

```
MIT License

Copyright (c) Liba

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Dynamic FPS (ideas only)

The frame-rate states on the Performance tab (a lower cap while minimized, in the background or idle, and tidying
memory when you leave the window, in `vantage.perf.Performance`) follow the idea of Dynamic FPS by Julian Dunskus
(MIT License). No Dynamic FPS code is used.

## In-Game Account Switcher

Vantage's account switcher is In-Game Account Switcher 9.0.9-SNAPSHOT, a separate mod included unchanged in Vantage's
jar (`META-INF/jars/`).

Copyright (C) 2015-2022 The_Fireplace
Copyright (C) 2021-2026 VidTu

It is free software under the GNU Lesser General Public License, version 3 or (at your option) any later version. The
licence texts are in the jar as `LICENSE_IAS` and `GPL_IAS`. Its full source code and how to rebuild or replace it are at
https://github.com/kwamix-cpu/vantage/tree/main/third_party/ias, and the original project is at
https://github.com/The-Fireplace-Minecraft-Mods/In-Game-Account-Switcher.

## Animatium

Vantage's jar carries Animatium 4.4.1 by Mixces and lowercasebtw as a separate mod, for 1.7 and 1.8 visuals. It is
released under the GNU General Public License 3.0 with a linking exception for Minecraft (`LICENSE_animatium` in the
jar). Its complete source, Vantage's changes to it and the build scripts are in `third_party/animatium` of
https://github.com/kwamix-cpu/vantage, and the original is at https://github.com/Legacy-Visuals-Project/Animatium.
Animatium's jar carries MixinConstraints by Moulberry and MixinSquared by Bawnorton (both MIT License).

Vantage's jar also carries Fabric Language Kotlin by FabricMC (Apache License 2.0), which Animatium needs:
https://github.com/FabricMC/fabric-language-kotlin.

## Vantix (Polydium)

Vantage's jar carries Vantix, a separate mod made from Polydium 1.4.48 by Polyfrost. Polydium is under the PolyForm Shield
License 1.0.0 (`LICENSE-Polydium.md_vantix` in the jar), and Vantage carries it with the owner's permission, given to KwamiX
in December 2026. Its sources and Vantage's changes are in `third_party/vantix` of https://github.com/kwamix-cpu/vantage.
Its jar carries MixinSquared by Bawnorton (MIT License) and, for Minecraft 1.21.11, LWJGL (BSD 3-Clause License) with MoltenVK
(Apache License 2.0).

## Vantage's own versions of other mods

These parts of Vantage were written for it, with the settings and ideas of the mods named here. None of their code is in
Vantage.

- Light, Held items, Screen overlays, View shake, World, Chat, Slot locks, Kill sounds, Stream mode and Screenshots: BetterGamma,
  Better Night Vision, Held Item Tweaks, Overlay Tweaks, Vignette Tweaks, Shake Tweaks, Render Tweaks, ChatBlock, Favorita,
  OofMod, StreamHider, Screencapper, Confirm Disconnect and Confirm Reset Keys
- Armour HUD: uku's Armor HUD by BerdinskiyBear and uku
- Keybinds: Controlling and Searchables by Jaredlll08

## Other bundled mods

The jars also carry other people's mods, unchanged. Who made each one, its licence and its source are in
`NOTICES.md_bundled` in the jar and `third_party/mods/NOTICES.md` in the repository.
