package vantix.config;

/** Vantix's settings: the FPS boosts, the screen, and how its menu looks. */
public final class Prefs {
    private Prefs() {}

    /** Makes every option, so the saved values reach them. */
    public static void init() {
        Performance.BACKGROUND_FPS.get();
        Video.TEXT_SHADOW.get();
        World.BLOCK_SHADOWS.get();
        Looks.init();
        Appearance.ACCENT.get();
    }

    private static String pct(int v) { return v + "%"; }

    /** The ids are the ones these had in Vantage, so settings from there carry over. */
    public static final class Performance {
        private static String blocks(int v) { return v + " blocks"; }

        public static final BoolOption BACKGROUND_FPS = new BoolOption("perf.backgroundFps", "Lower FPS in the background",
                "Cap the frame rate while you're tabbed out, so your PC stays cool and fast for when you come back", true);
        public static final IntOption BACKGROUND_LIMIT = new IntOption("perf.backgroundLimit", "Background FPS",
                "The frame rate while the game isn't the window you're using", 30, 5, 60, 5, v -> v + " FPS");
        // 1.3.6-beta.18: frame-rate states after Dynamic FPS (MIT, ideas only): minimized, idle, and a clean-up on tab-out
        public static final BoolOption MINIMIZED_PAUSE = new BoolOption("perf.minimizedPause", "Almost stop when minimized",
                "Draw 1 frame a second while the game is minimized, instead of the game's 10", true);
        public static final BoolOption IDLE_FPS = new BoolOption("perf.idleFps", "Lower FPS when idle",
                "Cap the frame rate when you haven't touched the mouse or keyboard for a while (never during a fight)", true);
        public static final IntOption IDLE_MINUTES = new IntOption("perf.idleMinutes", "Idle after",
                "How long without input before the idle cap starts", 3, 1, 15, 1, v -> v + (v == 1 ? " minute" : " minutes"));
        public static final IntOption IDLE_LIMIT = new IntOption("perf.idleLimit", "Idle FPS",
                "The frame rate while you're idle", 30, 5, 60, 5, v -> v + " FPS");
        // 1.3.14
        public static final BoolOption WALL_CULL = new BoolOption("perf.wallCull", "Hide what's behind walls",
                "Don't draw mobs, objects, chests, signs, heads, banners and particles you can't see because a wall is in the way. Players always show", true);
        // 1.3.14-beta.9
        public static final BoolOption STILL = new BoolOption("perf.still", "Keep still blocks drawn",
                "Chests, signs, beds, shulker boxes, pots, bells and heads that don't move are drawn once and reused", true);
        // Vantix 2.0.0-beta.2
        public static final BoolOption FLAT_ITEMS = new BoolOption("perf.flatItems", "Faster items",
                "Held, dropped and framed items are read once and drawn in one go, without the faces you can't see", true);
        public static final BoolOption FAST_MODELS = new BoolOption("perf.fastModels", "Faster mobs and armour",
                "Mobs, players and armour are drawn without the sides you can't see", true);
        // Vantix 2.0.0-beta.4
        public static final BoolOption KEEP_HUD = new BoolOption("perf.keepHud", "Keep the HUD drawn",
                "The HUD is put together only as often as set below, and drawn again as it was in the frames between", true);
        public static final IntOption HUD_RATE = new IntOption("perf.hudRate", "HUD updates",
                "How often a second the HUD is put together, and enchanted items in menus move", 60, 20, 240, 10, v -> v + " a second");
        // Vantix 2.0.0-beta.5
        public static final BoolOption KEEP_TEXT = new BoolOption("perf.keepText", "Faster text",
                "Name tags, signs and other text are laid out once and reused while they stay the same", true);
        public static final BoolOption MAP_SHEET = new BoolOption("perf.mapSheet", "Faster maps",
                "All maps share one texture, so a wall of them is drawn in one go", true);
        // Vantix 2.0.0-beta.6
        public static final BoolOption LOW_DELAY = new BoolOption("perf.lowDelay", "Less input delay",
                "Stops finished frames from waiting in line, so clicks and mouse moves show sooner. For Vulkan", true);
        // Vantix's own game speed
        public static final BoolOption KEEP_TIME = new BoolOption("perf.keepTime", "Keep time when the world lags",
                "In your own worlds: eating, mining, potions, cooldowns and the day take as long as always, even when the world can't keep up", true);
        public static final BoolOption EASE_OFF = new BoolOption("perf.easeOff", "Ease off when the world lags",
                "In your own worlds: while the world can't keep up, fewer new mobs spawn and less of the land far from players keeps going. It goes back by itself", false);
        public static final BoolOption FAR_MOBS = new BoolOption("perf.farMobs", "Slow down far mobs",
                "In your own worlds: mobs more than 48 blocks from every player that aren't up to anything move only every fourth tick", false);
        public static final BoolOption SHADER_SHADOWS = new BoolOption("perf.shaderShadows", "Faster shader shadows",
                "With a shader pack, leave out what can't be seen in a shadow: sign text, banner patterns, maps and the enchanted shine", true);
        public static final BoolOption PARTICLE_CORES = new BoolOption("perf.particleCores", "Move particles on more cores",
                "With a lot of particles around, other processor cores move them while the game goes on", true);
        public static final BoolOption LIGHT_SPREAD = new BoolOption("perf.lightSpread", "Spread light updates",
                "With ScalableLux: when a lot of blocks change at once, their light follows over a few frames and not all in one", true);
        public static final BoolOption NVIDIA_SHARE = new BoolOption("perf.nvidiaShare", "Share memory with NVIDIA cards",
                "With OpenGL, for more FPS. The game stopped doing this since some NVIDIA cards stutter with it, so turn it off again if yours does. From the next start on", false);
        public static final BoolOption AUTO_BOOST = new BoolOption("perf.autoBoost", "Boost when FPS drops",
                "While your FPS is under the target, stop drawing far mobs, objects and particles a step at a time. Players always show", true);
        public static final IntOption AUTO_TARGET = new IntOption("perf.autoTarget", "Keep me above",
                "The FPS to stay above", 60, 30, 240, 10, v -> v + " FPS");
        public static final BoolOption MENU_FPS = new BoolOption("perf.menuFps", "Lower FPS in menus",
                "Cap the frame rate while a menu is open (never during a fight)", false);
        public static final IntOption MENU_LIMIT = new IntOption("perf.menuLimit", "Menu FPS",
                "The frame rate while a menu is open", 120, 30, 240, 10, v -> v + " FPS");
        public static final BoolOption FIGHT_BOOST = new BoolOption("perf.fightBoostAuto", "Fight boost",
                "While you're in a fight, draw mobs, objects, chests, signs and particles only half as far. Works by itself, whatever else is on. Players, projectiles, crystals and lit TNT always show", true);
        public static final BoolOption KEEP_STANDS = new BoolOption("perf.keepStands", "Always show armour stands",
                "Servers use armour stands for floating text", true);
        public static final BoolOption ITEM_CULL = new BoolOption("perf.itemCull", "Hide far dropped items",
                "Don't draw dropped items and XP past the distance below", false);
        public static final IntOption ITEM_DISTANCE = new IntOption("perf.itemDistance", "Dropped item distance",
                "How far away dropped items still show", 24, 4, 64, 4, Performance::blocks);
        public static final IntOption PARTICLE_LIMIT = new IntOption("perf.particleLimit", "Most new particles",
                "At most this many new particles each tick", 0, 0, 500, 25, v -> v == 0 ? "No limit" : v + " a tick");
        public static final BoolOption CLEAN_ON_TABOUT = new BoolOption("perf.cleanOnTabOut", "Free memory when you tab out",
                "Tidy up unused memory once each time you leave the game window, so it isn't done mid-fight later", false);
        public static final BoolOption ENTITY_CULL = new BoolOption("perf.entityCull", "Hide far mobs and objects",
                "Don't draw mobs, dropped items, armour stands and other objects past the distance below. Players and projectiles always show", false);
        public static final IntOption ENTITY_DISTANCE = new IntOption("perf.entityDistance", "Mob and object distance",
                "How far away mobs and objects are still drawn", 48, 16, 128, 8, Performance::blocks);
        public static final BoolOption PARTICLE_CULL = new BoolOption("perf.particleCull", "Hide far particles",
                "Don't make particles past the distance below. Big fights and lobbies spawn thousands", false);
        public static final IntOption PARTICLE_DISTANCE = new IntOption("perf.particleDistance", "Particle distance",
                "How far away particles still show", 24, 8, 64, 4, Performance::blocks);
        // 1.3.6-beta.20: block entities, after Titanium's block entity culling (LGPL, ideas only)
        public static final BoolOption BLOCK_ENTITY_CULL = new BoolOption("perf.blockEntityCull", "Hide far chests, signs and heads",
                "Don't draw chests, signs, heads, banners, beds and other block entities past the distance below. Lobbies are full of them. Beacons always show", false);
        public static final IntOption BLOCK_ENTITY_DISTANCE = new IntOption("perf.blockEntityDistance", "Chest, sign and head distance",
                "How far away block entities are still drawn", 32, 8, 96, 4, Performance::blocks);
        // 1.3.6-beta.22: culling after MoreCulling's ideas (none of its code): leaf faces, sign text, item frames
        public static final ChoiceOption LEAF_CULL = new ChoiceOption("perf.leafCull", "Hide hidden leaf faces",
                "Leaves keep their see-through look, but faces pressed against other leaves aren't drawn. Tops and bottoms only is hard to spot; all of them is fastest",
                1, "Off", "Tops and bottoms", "All of them");
        public static final BoolOption SIGN_TEXT_CULL = new BoolOption("perf.signTextCull", "Hide sign text you can't read",
                "Don't draw the writing on the side of a sign facing away from you, or on signs past the distance below", true);
        public static final IntOption SIGN_TEXT_DISTANCE = new IntOption("perf.signTextDistance", "Sign text distance",
                "How far away the writing on signs still shows", 24, 8, 64, 4, Performance::blocks);
        public static final BoolOption FRAME_CULL = new BoolOption("perf.frameCull", "Hide items in far item frames",
                "Don't draw the item or map in an item frame seen from behind, or past the distance below. The frame itself still shows", true);
        public static final IntOption FRAME_DISTANCE = new IntOption("perf.frameDistance", "Item frame distance",
                "How far away items and maps in frames still show", 32, 8, 96, 4, Performance::blocks);
        public static final BoolOption NAMETAG_CULL = new BoolOption("perf.nametagCull", "Hide far nametags",
                "Don't draw nametags past the distance below. Busy lobbies have dozens", false);
        public static final IntOption NAMETAG_DISTANCE = new IntOption("perf.nametagDistance", "Nametag distance",
                "How far away nametags still show", 32, 8, 64, 4, Performance::blocks);

        // the drawing code shared with Vantage asks for these; Vantix always does both
        public static final BoolOption HUD_BATCH = new BoolOption("menu.batch", "", "", true);
        public static final BoolOption TEXT_CACHE = new BoolOption("menu.textCache", "", "", true);
    }

    /** How the world looks (2.0.0-beta.6). */
    public static final class World {
        public static final IntOption BLOCK_SHADOWS = new IntOption("world.blockShadows", "Shadows on path and slabs",
                "How strong the shadow is on blocks that don't fill their space, next to taller ones. At 100% it's the game's own, or a little darker", 85, 0, 100, 5, v -> v == 0 ? "Off" : v + "%");
        public static final BoolOption PATHS_ONLY = new BoolOption("world.pathsOnly", "Only shadows on path",
                "Give path the shadow above and leave other blocks that don't fill their space without it", false);
        public static final BoolOption EXACT_PATHS = new BoolOption("world.exactPaths", "Path shadows like Minecraft",
                "Light path exactly the way Minecraft does, whatever the strength above", false);
        public static final BoolOption CONNECTED = new BoolOption("world.connected", "Connected textures",
                "Blocks next to each other look like one, with resource packs that have textures for it", true);
        public static final BoolOption GLOWING = new BoolOption("world.glowing", "Glowing textures",
                "Parts of blocks and items glow in the dark, with resource packs that have textures for it", true);
        public static final BoolOption OWN_TILES = new BoolOption("world.ownTiles", "Connected glass and sandstone",
                "Also without a resource pack for it: glass, sandstone and bookshelves next to each other look like one. The game loads its textures again when you close the menu", false);
        public static final BoolOption PANES = new BoolOption("world.panes", "Seamless glass panes",
                "Don't draw the edges between glass panes on top of each other", true);
    }

    public static final class Video {
        public static final ChoiceOption TEXT_SHADOW = new ChoiceOption("app.textShadow", "Text shadow", "The shadow under the game's text", 0, "Normal", "Soft", "Off");
        /** The kind of fullscreen on Minecraft 1.21.11; newer ones save it in the game's own options. */
        public static final BoolOption BORDERLESS = new BoolOption("video.borderless", "Borderless fullscreen", "", false);
        public static final BoolOption RECORDABLE = new BoolOption("video.recordable", "Borderless you can record",
                "Turn this on if Discord or another recorder shows a frozen picture in borderless fullscreen. It costs FPS on some graphics cards, and is used from the next F11 on", false);
    }

    /** How the menu looks: the same settings as Vantage's own menu, and Vantage's values while it's installed ({@link Settings#look}). */
    public static final class Appearance {
        public static final ColorOption ACCENT = new ColorOption("app.accent", "Accent colour", "The highlight colour of the menu", 0xFF22C3E6, false);
        public static final BoolOption BLUR = new BoolOption("app.blur", "Blur behind the menu", "Blur the game behind the menu (off: just darken it)", true);
        public static final IntOption DIM = new IntOption("app.dim", "Background dim", "How dark the game gets behind the menu", 45, 0, 90, 5, Prefs::pct);
        public static final BoolOption SOUNDS = new BoolOption("app.sounds", "Click sounds", "Play a soft click when you press buttons in the menu", true);
        public static final BoolOption ANIMATIONS = new BoolOption("app.animations", "Animations", "Smooth hover and switch animations", true);
        public static final IntOption OPACITY = new IntOption("app.menuOpacity", "Menu opacity", "How solid the menu is. Lower lets the game show through", 50, 20, 100, 5, Prefs::pct);
        public static final ChoiceOption MENU_SCALE = new ChoiceOption("app.menuScaleV2", "Menu scale", "Size of the menu, like Minecraft's GUI Scale. Auto follows the game",
                2, "Auto", "1", "2", "3", "4");
        public static final BoolOption ROUNDED = new BoolOption("app.rounded", "Rounded corners", "Round the corners of the menu and its buttons", true);
        public static final IntOption RADIUS = new IntOption("app.radius", "Corner radius", "How round the corners are when Rounded corners is on", 6, 2, 8, 1, v -> v + " px");
        public static final ColorOption GLASS = new ColorOption("app.glass", "Menu colour", "The colour of the menu's glass", 0xFF0C1219, false);
        public static final IntOption ANIM_SPEED = new IntOption("app.animSpeed", "Animation speed", "How quickly hovers and switches move", 100, 40, 300, 20, Prefs::pct);
        public static final IntOption CLICK_VOLUME = new IntOption("app.clickVolume", "Click volume", "How loud the menu's clicks are", 100, 10, 200, 10, Prefs::pct);
        public static final IntOption CLICK_PITCH = new IntOption("app.clickPitch", "Click pitch", "How high the menu's clicks sound", 100, 50, 200, 10, Prefs::pct);
        public static final IntOption TOAST_SECONDS = new IntOption("app.toastSeconds", "Messages stay for", "How long the menu's messages at the bottom stay", 5, 2, 15, 1, v -> v + " s");
    }
}
