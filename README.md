# Vantage

A client-side PvP companion for Fabric, by **KwamiX**.
Vantage tracks every fight live, shows it on a HUD you can lay out however you like, coaches you while you play,
grades your skills per kit, checks your connection, and saves each fight so you can watch it
again in 3D, export it as an MP4 or share it as a link.

This repository is also the home of **[Vantix](#vantix)**, KwamiX's FPS mod. It's a mod of its own: use it with Vantage
or without it.

## Downloads

Every release has one Vantage jar per Minecraft version and, from Vantage 1.3.14 on, one Vantix jar per Minecraft version
too. Get them from the [Releases](https://github.com/kwamix-cpu/Vantage/releases) page, and install either one or both.

| Minecraft | Jar ends in | Java | Fabric Loader |
|---|---|---|---|
| 26.3 | `+26.3.jar` | 25 or newer | 0.20.1 or newer |
| 26.2 | `+26.2.jar` | 25 or newer | 0.20.1 or newer |
| 1.21.11 | `+1.21.11.jar` | 21 or newer | 0.20.1 or newer |

All of them also need [Fabric API](https://modrinth.com/mod/fabric-api) for the same Minecraft version.
Features are the same on every version.

## Getting started

Press **Right Shift** (or type `/vantage`) to open Vantage. The HUD editor comes first: move your HUD elements around
over the game, or press **Mods** for the full menu. Settings > General can make the key open the menu directly, and
**Keybinds** at the top of the menu changes the key.

Fight someone: a fight starts on the first hit between you and a player. Killing them is a win, dying to them is a loss,
and a fight that stops with neither is **Ended**. Duel servers that end a round without a death are read from their
titles, chat and scoreboard messages. It's saved automatically, and you can correct a result by clicking it under Replays > Fights.

## The menu

| Page | What it's for |
|---|---|
| **HUD** | Turn HUD elements on or off and open each one's settings, plus Crosshair, Nametags, Old Animations, Time & Weather, Hitboxes, Chat and Damage tint |
| **Coach** | Live gamesense coaching for the gamemode and kit you're playing |
| **Overview** | Your fights at a glance: record, accuracy, reach, best combo and jump resets for this session and all time |
| **Skill Tier** | Your skill grades per kit, an overall PvP tier, and how they're moving |
| **Leaderboard** | Points for wins this season, from every signed-in Vantage player |
| **Replays** | Your 3D replays, saved fights in a folder per player, everyone you've fought, your recordings, and the replay settings |
| **Settings** | Profiles, Combat, Look, Connection, General and Accounts |
| **Vantix** | Opens Vantix's menu. Only there while Vantix is installed |

**Edit layout** and **Reset layout** sit at the bottom of the sidebar on every page, and the search box finds any setting.

The game menu (Esc), the server list and the main menu have Vantage's look too, with all of Minecraft's and other mods'
buttons still there. Each can be switched back under Settings > Look.

## HUD

HUD elements draw what you need on screen:

* **Fights:** Fight panel, Fight summary, Direction light, Combo counter, Hit indicator, Reach display, Hit registration,
  CPS counter, Aim HUD
* **Coaching:** Coach, Hit map, Aim angle, Skill Tier
* **Keys and status:** Keystrokes, Toggle Sprint, Armour status, Potion effects, FPS, Ping, Memory
* **World and server:** Scoreboard, Coordinates, Speed, Day and time, Clock, Play time, Server
* **Your own:** Custom text, Watermark

In the HUD editor, drag an element to move it, drag its corner or scroll to resize it, and double-click it for its
settings. Only elements that are on are shown there. Every element has its own colours, background, corners, padding and
rainbow, and can hide outside fights, during fights, in third person, in singleplayer or while the player list is open.

**Scoreboard** replaces the server's sidebar with one you can move, resize and recolour, with your own title and spacing,
fewer lines or no red numbers. Switch it off to get the game's own back.

## Game tweaks

Cards on the **HUD** page. Only what you see changes; the server sees nothing different.

* **Crosshair:** a custom crosshair that changes colour on a player in reach and when your next hit would crit.
* **Toggle Sprint:** toggle sprint and sneak with their own keys. They're kept after a restart, and sneak turns off when
  you start flying.
* **Old Animations:** 1.7 and 1.8 animations and visuals, with presets and well over a hundred settings. Done by the mod
  Animatium 4.4.1, included in Vantage's jar.
* **Time & Weather:** pick the time of day (or follow your real clock), and clear, rain or thunder with a strength slider.
* **Damage tint:** the colour and strength of the flash players and mobs get when they're hurt.
* **Nametags:** size, background, health and ping, your own nametag in third person, Vantage badges and tiers, and a nick hider.
* **Hitboxes:** colours for the F3 + B hitboxes, with their own colours for what you're looking at and for players
  and mobs that can't be hit yet.
* **Chat:** repeated messages stack as "(x3)", and messages can have timestamps.

## Connection

**Settings > Connection** keeps vanilla's network setting on, shows which of your hits the server registered, and has the
settings for how Vantage's HUD is drawn.

## Vantix

**Vantix** is KwamiX's FPS mod: more FPS, and every video setting on one screen. It has its own jar, version and settings,
and works with or without Vantage. Up to Vantage 1.3.13 the FPS boosts were part of Vantage. When you move to Vantix, it
takes over your FPS settings from there.

Open it from **Options > Video Settings**, or from Vantage's sidebar.

| Page | What it's for |
|---|---|
| **Boost** | **Boost my FPS** in one click (and undo), or a preset, plus the boosts themselves |
| **Screen**, **Quality**, **Details**, **Performance** | Minecraft's video settings and Vantix's own, sorted by what they change |
| **Distances** | How far mobs, objects, chests, signs, nametags and particles are drawn |
| **Advanced** | The engine's switches, and resetting Vantix |

* **Hide what's behind walls:** mobs, objects, chests, signs, heads and banners you can't see aren't drawn. Players always are.
* **Boost when FPS drops:** while you're under the FPS you want, far things stop drawing a step at a time.
* **Fight boost:** with Vantage installed, mobs, objects and particles are drawn half as far while you fight.
* **Quicker drawing:** still blocks, items, mobs, armour, text, maps and the HUD take less work to draw.
* **Less input delay:** on Vulkan, clicks and mouse moves show sooner.
* **Lower FPS when you don't need it:** in the background, when minimized, when idle and, if you want, in menus.
* **Your own worlds:** eating, mining and cooldowns keep their time when the world lags.
* **Looks:** connected and glowing textures from resource packs, and softer shadows on path and slabs.

## Accounts

**Settings > Accounts** switches between your Minecraft accounts without a restart, using In-Game Account Switcher, which is
included in Vantage's jar. Your logins stay on your computer.

## Commands

| Command | What it does |
|---|---|
| `/vantage` | Opens Vantage's menu |

Everything else is in the menu. Vantage staff have more commands.

## Replays

A saved fight can be watched in 3D, rebuilt from the recorded blocks with client-only blocks that disappear when
you leave. On a server, the free camera stays within 12 blocks of the fight, so it can't be used as a freecam.

* **Hitboxes and reach:** both fighters' hitboxes, and on every hit a line from the attacker's eyes to the closest
  point of the other hitbox with the reach. Your hits use your tier colour. Your opponent's hits are orange, red and
  marked LONG over 3.3 blocks, or a grey "?" with the reason (high ping or launched) when they couldn't be measured.
  Their average and max reach are shown, and long hits get a tall red mark on the timeline.
* **Ghost hits:** hits the server never registered are violet, with a marked tick on the timeline, a "GHOST" reach
  line, the game's "no damage" swing sound, and a "Ghost hits N of M" count.
* **Sounds:** the game's own combat sounds play where each hit lands, or your hit tier sounds (Replays > Settings).
* **Names and result:** small, readable names over every player, and a banner at the end saying who won.

Controls: **P** or **K** play/pause, **Left/Right** seek 2 seconds, **1** to **5** camera, **WASD**, **Space** and
**Shift** fly the free camera (**Ctrl** faster), drag to look around, scroll for fly speed or orbit distance,
**F** flips the broadcast side, **H** hides the controls, **B** hitboxes, **N** reach lines, **R** restarts,
**V** records an MP4, **Esc** exits.

MP4 export needs [ffmpeg](https://ffmpeg.org/) installed.

## Sharing

Stats links open on [kwamix-cpu.github.io/Vantage](https://kwamix-cpu.github.io/Vantage/). Nothing is uploaded:
the stats ride in the link itself, after the `#`, so the page needs no server. Links fit in one Discord message.
See [docs/README.md](docs/README.md).

## How it works

Fights are tracked on your own game, and the servers you play on see nothing different. Vantage itself goes online for
these, and most can be switched off under **Settings > General**:

* **Updates and announcements** are read from this repository on GitHub, along with settings the Vantage team can change
  or lock for everyone. A locked HUD element or page is gone from your menu until it's unlocked, and your settings for it are kept.
* **Checking in** tells Vantage's own server that you use Vantage (your Minecraft UUID, and your tier if you share it), so
  other players see your badge. Signing in with your Minecraft account there is what the leaderboard and messages use.
* **Crash reports** send the error, not your files or name, when Vantage crashed the game.
* **What you send yourself:** reports, ideas and fights you share with the team.

1. **Tracking.** Every attack is checked the moment you click: how far away the target was (reach), whether the
   swing was fully charged, a crit, a sprint hit or a 3-block hit, and where on the hitbox it landed. Your opponent's
   reach on you is measured too, corrected for both pings. Jump resets are timed to the moment the server says you
   were hit.
2. **HUD.** The elements above draw the current fight live.
3. **Connection.** Vanilla already turns Nagle's algorithm off (TCP_NODELAY) on your connection, but only tries
   once. Vantage checks every second and puts vanilla's setting back if a proxy or another mod changed it. It changes
   nothing the server sees: packets, timing, reach and clicks stay vanilla. It also checks whether each of your hits
   was accepted by the server by watching for the opponent's hurt animation (read-only).
4. **Recording.** Twenty times a second during a fight, Vantage notes where both players are, where they look and
   what they hold, plus the blocks around the fight (4 chunks out by default, up to 8) and every block placed or
   broken. It reads chunks directly and stays under 1.5 ms a tick.
5. **Replays.** A saved fight can be watched in 3D, exported to MP4, or shared as a stats link.

## Files

Vantix keeps its settings in `config/vantix/settings.json`, and its engine's in `config/vantix.json`.

Everything of Vantage's is stored in `config/vantage/` (the Old Animations settings are in `config/animatium3.json`):
`settings.json` (options and HUD layout), `profiles/`, `backups/`, `notebook.json` (fights and opponents), `arenas/` (recorded blocks),
`pages/`, `videos/`.

## Building

    ./gradlew build                  # Minecraft 26.2 (the default)
    ./gradlew build -Pmc=26.3        # Minecraft 26.3
    ./gradlew build -Pmc=1.21.11     # Minecraft 1.21.11

Building needs Java 25 for every version. Vantage's jar is in `build/libs/` and
Vantix's is in `vantix/build/libs/`. `./gradlew :vantix:build` builds only Vantix.

All shared code is in `src/main`. Each Minecraft version has a folder under `versions/` with its own
`gradle.properties` (Minecraft, Fabric Loader, Fabric API, Java and Loom versions) and its own `vantage.compat`
classes, the only code that differs between versions. A change to the shared code ships for every version.
To add a Minecraft version, copy a folder under `versions/` and port its `vantage.compat` classes.

CI builds every version on each pull request and keeps the jars as downloads on the run.

Releases are made only on request: Actions > **release** > **Run workflow** builds a Vantage and a Vantix jar for every
Minecraft version and publishes them together on one release (`.github/workflows/release.yml`). Its **mc** field (default
`all`) can name just some versions, to add only those jars to an existing release. Bump `mod_version` (and
`vantix_version` if Vantix changed) in `gradle.properties` first for a new release. Running it again with the same version replaces that release's jars.

## Code layout

| Package | What's in it |
|---|---|
| `vantage` | Entry point and commands |
| `vantage.compat` | Drawing, screens and game calls that differ between Minecraft versions, one copy per version in `versions/<minecraft>/` |
| `vantage.config` | Typed options (`Prefs`) saved to `settings.json` |
| `vantage.data` | Saved fights and opponents (`Store`) |
| `vantage.combat` | Hit grading, fight tracking, who won (`FightJudge`, `KillText`), opponent reach, jump resets, connection check |
| `vantage.remote` | Updates, locks, announcements and the Vantage team's tools |
| `vantage.badge` | Badges, tiers and checking in |
| `vantage.session` | Gameplay recordings |
| `vantage.coach` | Live coaching, gamemode and kit detection, Skill Tier |
| `vantage.crosshair` | The custom crosshair |
| `vantage.tweaks` | Toggle sprint and sneak, time, weather, damage tint, nametags, hitbox colours, chat stacking, opening Old Animations |
| `vantage.hud` | HUD elements and the HUD editor |
| `vantage.replay` | Block recording (`WorldTape`, `Arena`), 3D replay and its overlay, MP4 |
| `vantage.ui` | Menu screen, widgets, theme, the look of the game menu and server list; `ui.pages` has one class per sidebar page |
| `vantage.share` | Shareable stats links (`ShareCodec` packs a fight or your stats into the link) |
| `vantage.mixin` | Hooks into the game |

`vantix/` is Vantix, with its own code under the `vantix` package. `docs/` is the stats page, served by GitHub Pages.
`presence/` is the check-in server. `third_party/` has the mods included
in Vantage's jar, with their sources and licences.

## Credits

Made by **KwamiX**. Inspired by builtdoor's mods **Combat Tracker**, **Directional Momentum** and **KWAMSTER**.
Hit tiers and their default colours follow KWAMSTER (MIT), the jump reset detection approach is adapted from
Combat Tracker (MIT), and the opponent reach check is adapted from Recon: see
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). The account switcher is **In-Game Account Switcher** by The_Fireplace and VidTu (LGPL), and the old animations are
**Animatium** by Mixces and lowercasebtw (GPL with a linking exception). Both are separate mods in Vantage's jar.
Ideas for the game tweaks and the info HUD elements come from
Polyfrost's PolySprint, PolyTime, PolyWeather, DamageTint, PolyNametag, PolyHitbox, Chatting, VanillaHUD and
EvergreenHUD; Vantage's versions are written from scratch and use none of their code.

**Vantix** is made by **KwamiX** too. Work by others that's inside its jar is listed, with the licences, in
[vantix/THIRD_PARTY_NOTICES.md](vantix/THIRD_PARTY_NOTICES.md).

## License

Vantage and Vantix are source-available, not open source: all rights are reserved. You can use official builds for personal play and
read the code, but not copy, change or share it without KwamiX's permission. See [LICENSE](LICENSE). The mods and code
from others keep their own licences, listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for Vantage and
[vantix/THIRD_PARTY_NOTICES.md](vantix/THIRD_PARTY_NOTICES.md) for Vantix.
