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


## Text fonts

The Menu font and HUD font settings offer Inter, Roboto, Open Sans, Lato, Montserrat, Poppins, Arimo, Carlito, Source Sans 3 and
Rubik (`assets/vantage/font`). Each is used under the SIL Open Font License 1.1; the licence with its copyright line is beside
the fonts in `assets/vantage/licenses`. Lato, Carlito and Source Sans are the unchanged original files. The others only carry the
Latin letters.

## Aurora Client

The main menu's background pictures (`assets/vantage/panoramas`) come from Aurora Client by Kalib, and so do the way they're
loaded (`vantage.ui.SceneLoader`), how a block becomes a colour on the map (`vantage.map.WorldMap`, after Aurora's
`ChunkCapturer`) and the ideas for the minimap and world map. Aurora Client is released under the same MIT License as above
(Copyright (c) 2026 Kalib).

## Vantage's own versions of other mods

These parts of Vantage were written for it, with the settings and ideas of the mods named here. None of their code is in
Vantage.

- Light, Held items, Screen overlays, View shake, World, Chat, Slot locks, Kill sounds, Stream mode and Screenshots: BetterGamma,
  Better Night Vision, Held Item Tweaks, Overlay Tweaks, Vignette Tweaks, Shake Tweaks, Render Tweaks, ChatBlock, Favorita,
  OofMod, StreamHider, Screencapper, Confirm Disconnect and Confirm Reset Keys
- Armour HUD: uku's Armor HUD by BerdinskiyBear and uku
- Keybinds: Controlling and Searchables by Jaredlll08
- Zoom: Zoomify
- Waypoints: Waypoints Plus
- Motion blur: Natural Motion Blur, and Motion Blur by wavy
- Hitboxes: PolyHitbox
- Damage tint: DamageTint

## Other bundled mods

The jar also carries Simple Voice Chat, unchanged. Who made it, its licence and its source are in
`NOTICES.md_bundled` in the jar and `third_party/mods/NOTICES.md` in the repository.

## JCodec

The MP4 backgrounds on the main menu (`vantage.ui.FilmMp4`) are read by JCodec 0.2.5, which ships unchanged inside
Overglow's jar. JCodec is released under the FreeBSD License:

```
Copyright (c) 2008-2019, The JCodec Project
All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are met:

Redistributions of source code must retain the above copyright notice, this
list of conditions and the following disclaimer. Redistributions in binary form
must reproduce the above copyright notice, this list of conditions and the
following disclaimer in the documentation and/or other materials provided with
the distribution.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR
ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
(INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON
ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
(INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
```

## Vanadium

Overglow's jar carries Vanadium 1.0.0 by KwamiX, unchanged and as its own mod under `META-INF/jars/`. Vanadium is under the
GNU LGPL 3.0 (`LICENSE_vanadium` and `GPL_vanadium` in the jar), and Overglow's licence doesn't apply to it. Parts of it
come from Ephemera (MIT); that notice is inside Vanadium's own jar. Source: https://github.com/kwamix-cpu/Vanadium
