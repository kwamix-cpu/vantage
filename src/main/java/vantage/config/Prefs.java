package vantage.config;

/**
 * Every setting outside the HUD modules (those live with their module), grouped by the menu page that
 * shows them. Ids are what the settings file uses; never rename one.
 */
public final class Prefs {
    private Prefs() {}

    /** Loads the classes below so their options register before settings are read. */
    public static void init() {
        Appearance.ACCENT.get();
        Combat.DISPLAY.get();
        Crosshair.ENABLED.get();
        Tiers.init();
        HitReg.TCP_NODELAY.get();
        Opponents.REMINDERS.get();
        Replay.CAPTURE_CHUNKS.get();
        Share.PAGE_URL.get();
        Updates.AUTO_UPDATE.get();
        Coach.FOCUS.get();
        Tweaks.TOGGLE_SPRINT.get();
        Performance.HUD_PICTURE.get();
        Community.SHOW.get();
        Extras.init();
    }

    private static String pct(int v) { return v + "%"; }

    public static final class Appearance {
        public static final ColorOption ACCENT = new ColorOption("app.accent", "Accent colour",
                "The highlight colour used across the menu and HUD", 0xFF8F9BFF, false);
        /** Exclusive menu themes the owner hands out or unlocks for giveaways (cosmetics in client.json). */
        public static final ChoiceOption EXCLUSIVE_THEME = new ChoiceOption("app.exclusiveTheme", "Exclusive theme",
                "A menu theme from the Overglow team. Only shows once it's been given to you or unlocked in a giveaway", 0,
                vantage.ui.Cosmetics.THEME_NAMES);
        /** The blue accent every version before 1.3.3-beta.20 started with. */
        static final int OLD_ACCENT = 0xFF405DFF;
        /** Set once the accent has been moved to the new cyan, so a blue picked on purpose later is kept. Not shown anywhere. */
        static final BoolOption ACCENT_MOVED = new BoolOption("app.accentMovedV20", "", "", false);

        /** Set once Open Vantage has been moved from Insert to Right Shift (1.3.14-beta.3). Not shown anywhere. */
        public static final BoolOption OPEN_KEY_MOVED = new BoolOption("app.openKeyMoved", "", "", false);
        public static final ChoiceOption OPENS = new ChoiceOption("app.opens", "Open Overglow key opens", "What the key shows first", 0, "HUD editor", "Mods menu");

        /**
         * 1.3.3-beta.20 changed the starting accent from blue to cyan. Settings files save every value, so
         * an accent that was never changed is still the old blue there: move it once, keep any other colour.
         */
        public static void migrate() {
            if (!ACCENT_MOVED.on()) {
                if (ACCENT.get() == OLD_ACCENT) ACCENT.reset();
                ACCENT_MOVED.set(true);
            }
            look2();
            // 2.0.1: the starting colour is purple-blue instead of Aurora's green
            if (LOOK_3.on()) return;
            if (ACCENT.get() == 0xFF62EFC1) ACCENT.reset();
            LOOK_3.set(true);
        }

        private static void look2() {
            if (LOOK_2.on()) return;
            // 2.0.0: what was still as 1.3 shipped it takes the new look; anything you changed stays yours
            if (ACCENT.get() == 0xFF22C3E6) ACCENT.reset();
            if (GLASS.get() == 0xFF0C1219) GLASS.reset();
            if (MENU_FONT.i() == 0) MENU_FONT.reset();
            if (HUD_FONT.i() == 0) HUD_FONT.reset();
            if (OPACITY.i() == 50) OPACITY.reset();
            if (HUD_VIEW.i() == 0) HUD_VIEW.reset();
            LOOK_2.set(true);
        }

        /** Set once the settings that were never changed have moved to the 2.0.0 look. Not shown anywhere. */
        static final BoolOption LOOK_2 = new BoolOption("app.look2", "", "", false);
        static final BoolOption LOOK_3 = new BoolOption("app.look3", "", "", false);
        /** 2.0.0: which of Aurora's backgrounds the main menu shows. */
        public static final ChoiceOption SCENE = new ChoiceOption("app.scene", "Main menu background",
                "The place behind the main menu, from Aurora", 0, vantage.ui.Scenes.NAMES);
        // 2.0.1: Make it yours, on the main menu
        public static final BoolOption SCENE_COLOUR = new BoolOption("app.sceneColour", "Main menu colours match the place",
                "The main menu's buttons and glow take the colour of its background", false);
        public static final BoolOption SCENE_DAILY = new BoolOption("app.sceneDaily", "New main menu place every day",
                "A different background each day", false);
        public static final ChoiceOption TITLE_BUTTONS = new ChoiceOption("app.titleButtons", "Main menu buttons", "Overglow's buttons or Minecraft's own", 0, "Overglow", "Minecraft");
        public static final BoolOption CORNER = new BoolOption("app.cornerLogo", "Logo in the corner of game screens",
                "Overglow's logo and version in the bottom right of Minecraft's own screens. Click it to open the menu", true);
        /** The server you were on last, for the main menu's Multiplayer button. Not shown anywhere. */
        public static final TextOption LAST_SERVER = new TextOption("app.lastServer", "", "", "");
        // 1.3.15-beta.9; Minecraft's own is the default since beta.10
        public static final ChoiceOption MENU_FONT = new ChoiceOption("app.menuLetters", "Menu font", "The letters in Overglow's menus", 1, vantage.ui.Face.NAMES);
        public static final ChoiceOption HUD_FONT = new ChoiceOption("app.hudFont", "HUD font", "The letters in your HUD mods", 1, vantage.ui.Face.NAMES);
        public static final BoolOption BLUR = new BoolOption("app.blur", "Blur behind menus",
                "Blur the game behind Overglow's menu (off: just darken it)", true);
        public static final IntOption DIM = new IntOption("app.dim", "Background dim",
                "How dark the game gets behind the menu", 45, 0, 90, 5, Prefs::pct);
        public static final BoolOption SOUNDS = new BoolOption("app.sounds", "Click sounds",
                "Play a soft click when you press buttons in the menu", true);
        public static final BoolOption ANIMATIONS = new BoolOption("app.animations", "Animations",
                "Smooth hover and switch animations", true);
        // New id so a saved 100% from before 50% became the default doesn't keep the menu solid
        public static final IntOption OPACITY = new IntOption("app.menuOpacity", "Menu opacity",
                "How solid Overglow's menus and panels are. Lower lets the game show through.", 95, 20, 100, 5, Prefs::pct);
        // New id so the Auto saved before 2 became the default doesn't keep overriding it
        public static final ChoiceOption MENU_SCALE = new ChoiceOption("app.menuScaleV2", "Menu scale",
                "Size of Overglow's menu, like Minecraft's GUI Scale. Auto follows the game. Shrinks if it won't fit.",
                2, "Auto", "1", "2", "3", "4");
        public static final BoolOption ROUNDED = new BoolOption("app.rounded", "Rounded corners",
                "Round the corners of menus, buttons and HUD panels", true);
        public static final BoolOption TITLE_MENU = new BoolOption("app.titleMenu", "Custom main menu",
                "Replace Minecraft's title screen with Overglow's menu. Its Vanilla menu button brings the normal one back.", true);
        // 1.3.14: more of how the menu looks and feels
        public static final ColorOption GLASS = new ColorOption("app.glass", "Menu colour",
                "The colour of the menu's glass", 0xFF0E1724, false);
        public static final IntOption ANIM_SPEED = new IntOption("app.animSpeed", "Animation speed",
                "How quickly hovers and switches move", 100, 40, 300, 20, Prefs::pct);
        public static final IntOption CLICK_VOLUME = new IntOption("app.clickVolume", "Click volume",
                "How loud the menu's clicks are", 100, 10, 200, 10, Prefs::pct);
        public static final IntOption CLICK_PITCH = new IntOption("app.clickPitch", "Click pitch",
                "How high the menu's clicks sound", 100, 50, 200, 10, Prefs::pct);
        public static final IntOption TOAST_SECONDS = new IntOption("app.toastSeconds", "Messages stay for",
                "How long the menu's messages at the bottom stay", 5, 2, 15, 1, v -> v + " s");
        public static final BoolOption PAUSE_MENU = new BoolOption("app.pauseMenu", "Overglow game menu",
                "Give the Esc menu the Overglow look", true);
        public static final BoolOption SERVER_LIST = new BoolOption("app.serverList", "Overglow server list",
                "Give the multiplayer screen the Overglow look", true);
        // 1.3.14-beta.7
        public static final BoolOption MENUS = new BoolOption("app.vanillaMenus", "Overglow menus",
                "Give Minecraft's other menus the Overglow look. Options stays Minecraft's own", true);
        public static final BoolOption HUD_LOOK = new BoolOption("app.hudLook", "Overglow look on the game HUD",
                "Hotbar, hearts, hunger, armour, XP bar, boss bar, chat, player list and tooltips in the Overglow look", false);
        public static final BoolOption INVENTORIES = new BoolOption("app.inventoryLook", "Overglow look on inventories",
                "Inventory, chests, crafting, furnace, anvil and the rest in the Overglow look", false);
        public static final BoolOption KEY_MENU = new BoolOption("app.keyMenu", "Overglow keybind menu",
                "Open Overglow's keybinds from Options > Controls > Key Binds, with search, conflicts and favourites", true);
        /** Keybinds with a star, and groups folded shut in the Keybinds menu, separated by |. Not shown anywhere. */
        public static final TextOption KEY_STARS = new TextOption("app.keyStars", "", "", "");
        public static final TextOption KEY_FOLDED = new TextOption("app.keyFolded", "", "", "");
        /** The key that turns each mod on or off, "CPS=321|Hitboxes=72". Not shown anywhere. */
        public static final TextOption MOD_KEYS = new TextOption("app.modKeys", "", "", "");
        /** How the HUD page sorts its cards: the Sort button there. Not in the settings lists. */
        public static final ChoiceOption HUD_SORT = new ChoiceOption("app.hudSort", "", "", 0,
                "Default", "A to Z", "Z to A", "Enabled first");
        /** Whether the HUD page lists its mods as small rows or big tiles: the button beside Sort. Not in the settings lists. */
        public static final ChoiceOption HUD_VIEW = new ChoiceOption("app.hudView", "", "", 1, "Small rows", "Big tiles");
        public static final IntOption RADIUS = new IntOption("app.radius", "Corner radius",
                "How round the corners are when Rounded corners is on", 6, 2, 8, 1, v -> v + " px");
    }

    public static final class Combat {
        public static final ChoiceOption DISPLAY = new ChoiceOption("combat.display", "Show stats as",
                "Live HUD, lines in chat, or both", 2, "HUD", "Chat", "Both");
        public static final BoolOption CHAT_SUMMARY = new BoolOption("combat.chatSummary", "Chat summary",
                "A one-line result in chat when a fight ends", true);
        public static final BoolOption CHAT_PER_HIT = new BoolOption("combat.chatPerHit", "Chat line per hit",
                "A short line in chat for every hit you land", false);
        public static final IntOption THREE_BLOCK = new IntOption("combat.threeBlock", "3-block distance",
                "Reach at which a hit counts as a 3-block hit", 300, 280, 300, 5, v -> String.format("%.2f", v / 100.0));
        public static final IntOption COMBO_TIMEOUT = new IntOption("combat.comboTimeout", "Combo resets after",
                "Time without landing a hit before your combo ends", 2500, 500, 6000, 250, v -> String.format("%.2f s", v / 1000.0));
        public static final IntOption FIGHT_END = new IntOption("combat.fightEnd", "Fight ends after",
                "Time without any hits before a fight is filed", 10, 3, 60, 1, v -> v + " s");
        public static final IntOption STOPLIGHT = new IntOption("combat.stoplight", "Direction sensitivity",
                "How fast the opponent must move for the direction light to change", 15, 3, 40, 1, v -> String.format("%.1f b/s", v / 10.0));
        // New id so an older saved window (5 or 80 ms) doesn't override the 300 ms default
        public static final IntOption RESET_WINDOW_MS = new IntOption("combat.resetWindowFullMs", "Jump reset window",
                "A jump from 0 to this many ms after being hit counts as a jump reset. Later is too late.",
                300, 0, 300, 5, v -> v + " ms");
        public static final BoolOption RESET_CHAT = new BoolOption("combat.resetChat", "Jump reset timings in chat",
                "A chat line with the ms timing of every jump reset attempt (only you see it)", false);
        public static final BoolOption HIT_SOUNDS = new BoolOption("combat.hitSounds", "Hit sounds",
                "Play each hit tier's sound when you land a hit", true);

        public static boolean hud() { return DISPLAY.i() != 1; }

        public static boolean chat() { return DISPLAY.i() != 0; }
    }

    /** The custom crosshair (Crosshair page). Shapes, states and defaults follow KWAMSTER 1.1.0 (MIT, builtdoor). */
    public static final class Crosshair {
        public static final BoolOption ENABLED = new BoolOption("crosshair.enabled", "Custom crosshair",
                "Replace the vanilla crosshair with Overglow's. Off gives you the vanilla one back.", true);
        public static final ChoiceOption SHAPE = new ChoiceOption("crosshair.shape", "Shape",
                "The crosshair's shape. The preview above shows it with your settings.", 0,
                "Cross", "T", "X", "Circle", "Dot", "Square", "Circle + cross", "Chevron", "Diamond", "Custom");
        public static final TextOption CUSTOM_GRID = new TextOption("crosshair.customGrid", "Your drawing",
                "The crosshair you drew (Custom shape)", vantage.crosshair.CustomGrid.DEFAULT);
        // New id so the old fixed default of 2 px doesn't override GUI scale as the default
        public static final IntOption CUSTOM_PIXEL = new IntOption("crosshair.customPixelV2", "Pixel size",
                "How big each square of your drawing is on screen. GUI scale matches Minecraft's GUI Scale.",
                0, 0, 10, 1, v -> v == 0 ? "GUI scale" : v + " px");
        public static final BoolOption CUSTOM_MIRROR = new BoolOption("crosshair.customMirror", "Mirror while drawing",
                "Paint all four corners at once, so your crosshair stays symmetrical", true);
        public static final IntOption SIZE = new IntOption("crosshair.size", "Arm length",
                "Length of each arm in pixels (the radius for Circle, the size for Dot)", 6, 1, 40, 1, v -> v + " px");
        public static final IntOption VERTICAL_SIZE = new IntOption("crosshair.verticalSize", "Vertical arm length",
                "Length of the top and bottom arms of a Cross or T. Same: matches Arm length.", 0, 0, 40, 1, v -> v == 0 ? "Same" : v + " px");
        public static final BoolOption ARM_TOP = new BoolOption("crosshair.armTop", "Top arm",
                "Draw the top arm (Cross and Circle + cross)", true);
        public static final BoolOption ARM_BOTTOM = new BoolOption("crosshair.armBottom", "Bottom arm",
                "Draw the bottom arm (Cross, T and Circle + cross)", true);
        public static final BoolOption ARM_LEFT = new BoolOption("crosshair.armLeft", "Left arm",
                "Draw the left arm (Cross, T and Circle + cross)", true);
        public static final BoolOption ARM_RIGHT = new BoolOption("crosshair.armRight", "Right arm",
                "Draw the right arm (Cross, T and Circle + cross)", true);
        public static final IntOption GAP = new IntOption("crosshair.gap", "Gap",
                "Empty space between the centre and each arm", 3, 0, 20, 1, v -> v + " px");
        public static final IntOption THICKNESS = new IntOption("crosshair.thickness", "Thickness",
                "How thick the arms or the ring are", 2, 1, 10, 1, v -> v + " px");
        public static final IntOption OUTLINE = new IntOption("crosshair.outline", "Outline",
                "A dark border around the crosshair so it shows on bright blocks", 1, 0, 3, 1, v -> v == 0 ? "Off" : v + " px");
        public static final ColorOption OUTLINE_COLOR = new ColorOption("crosshair.outlineColor", "Outline colour",
                "", 0xFF000000, false);
        public static final IntOption OUTLINE_OPACITY = new IntOption("crosshair.outlineOpacity", "Outline opacity",
                "How solid the outline is", 70, 10, 100, 5, Prefs::pct);
        public static final IntOption CENTER_DOT = new IntOption("crosshair.centerDot", "Centre dot",
                "A square dot in the middle", 0, 0, 10, 1, v -> v == 0 ? "Off" : v + " px");
        public static final BoolOption SCALE_WITH_GUI = new BoolOption("crosshair.scaleWithGui", "Scale with GUI scale",
                "Grow with Minecraft's GUI Scale. Off keeps the same pixel size at every GUI scale.", false);
        public static final ChoiceOption ATTACK_INDICATOR = new ChoiceOption("crosshair.attackIndicator", "Vanilla attack indicator",
                "The cooldown indicator vanilla draws under the crosshair (Options > Attack Indicator: Crosshair)", 0, "Keep", "Hide");
        public static final IntOption OPACITY = new IntOption("crosshair.opacity", "Opacity",
                "How solid the crosshair is. Lower lets the game show through it.", 100, 10, 100, 5, Prefs::pct);
        public static final BoolOption ON_PLAYER = new BoolOption("crosshair.onPlayer", "On a player in reach",
                "Change colour when your crosshair is on a player you can hit", true);
        public static final BoolOption CRIT = new BoolOption("crosshair.crit", "Crit ready",
                "Change colour when your next hit would be a critical hit", true);
        public static final BoolOption CRIT_ON_PLAYER = new BoolOption("crosshair.critOnPlayer", "Crit ready on a player",
                "Change colour when both are true. Off: shows Crit ready or On a player instead.", true);
        public static final ColorOption DEFAULT_COLOR = new ColorOption("crosshair.color", "Default",
                "", 0xFFFFFFFF, false);
        public static final ColorOption ON_PLAYER_COLOR = new ColorOption("crosshair.onPlayerColor", "On a player in reach",
                "", 0xFFFF4D4D, false);
        public static final ColorOption CRIT_COLOR = new ColorOption("crosshair.critColor", "Crit ready",
                "", 0xFF38D9FF, false);
        public static final ColorOption CRIT_ON_PLAYER_COLOR = new ColorOption("crosshair.critOnPlayerColor", "Crit ready on a player",
                "", 0xFFFF6BD6, false);
        public static final BoolOption TARGET_MOBS = new BoolOption("crosshair.targetMobs", "Mobs count as targets",
                "Use the on-player colours on any living mob in reach, not just players", false);
        public static final BoolOption HIT_FLASH = new BoolOption("crosshair.hitFlash", "Flash tier colour on hit",
                "When you land a hit, the crosshair briefly takes that hit tier's colour and opens up a little", true);
        public static final ChoiceOption FLASH_STYLE = new ChoiceOption("crosshair.flashStyle", "Flash colour",
                "The hit tier's colour (from the Combat page), or one colour of your own for every hit", 0, "Hit tier", "Custom");
        public static final ColorOption FLASH_COLOR = new ColorOption("crosshair.flashColor", "Custom flash colour",
                "Used when Flash colour is Custom", 0xFFFFD43B, false);
        public static final IntOption FLASH_MS = new IntOption("crosshair.flashMs", "Flash duration",
                "How long the hit flash lasts", 150, 50, 600, 25, v -> v + " ms");
    }

    /** Colour and sound per hit tier, in HitQuality order. */
    public static final class Tiers {
        public static final ColorOption[] COLOR = new ColorOption[7];
        public static final ChoiceOption[] SOUND = new ChoiceOption[7];
        static final String[] IDS = {"threeBlockCrit", "threeBlockSprint", "threeBlock", "crit", "sprint", "hit", "weak"};
        static final String[] LABELS = {"3-block crit", "3-block sprint", "3-block", "Crit", "Sprint", "Hit", "Weak"};
        static final int[] COLORS = {0xFFFFD43B, 0xFF3DDC97, 0xFFB794F6, 0xFFFF922B, 0xFF4DABF7, 0xFFE9ECEF, 0xFF868E96};
        static final int[] SOUNDS = {1, 2, 3, 4, 5, 0, 0};
        public static final String[] SOUND_NAMES = {"Off", "XP orb", "Pling", "Chime", "Bell", "Hat", "Snare", "Bass", "Click"};

        static {
            for (int i = 0; i < 7; i++) {
                COLOR[i] = new ColorOption("tier." + IDS[i] + ".color", LABELS[i] + " colour", "", COLORS[i], false);
                SOUND[i] = new ChoiceOption("tier." + IDS[i] + ".sound", LABELS[i] + " sound", "", SOUNDS[i], SOUND_NAMES);
            }
        }

        static void init() {}
    }

    public static final class HitReg {
        public static final BoolOption TCP_NODELAY = new BoolOption("hitreg.tcpNoDelay", "Send hits right away",
                "Keeps vanilla's TCP_NODELAY setting on your own connection if something turns it off, and sends hits first when your PC is busy. Changes nothing the server sees.", true);
        // 1.3.15
        public static final BoolOption LOW_PING = new BoolOption("hitreg.lowPing", "Low ping mode",
                "During a fight, asks the server for only 4 chunks around you, so slow internet has less to load. You see less far until 10 seconds after.", false);
        public static final BoolOption FAST_ADDRESS = new BoolOption("hitreg.fastAddress", "Fastest server address",
                "When a server has more than one address, joins the one that answers quickest. Most servers only have one.", true);
        /** 1.3.17-beta.10, the idea of HitDelayFixMod for 1.8 (ghast, MIT): the game still has the same wait. */
        public static final BoolOption NO_MISS_DELAY = new BoolOption("hitreg.noMissDelay", "No wait after a miss",
                "After you miss, Minecraft can ignore your clicks for up to half a second. This lets the next click through. Some servers may not allow it.", false);
    }

    public static final class Opponents {
        public static final BoolOption REMINDERS = new BoolOption("notes.reminders", "Reminders",
                "When you fight someone you've met before, show their tag, record and note in chat", true);
    }

    public static final class Replay {
        public static final IntOption CAPTURE_CHUNKS = new IntOption("replay.captureChunks", "Capture distance",
                "How far around the fight blocks are recorded for the 3D replay. Further costs more memory during fights", 4, 1, 8, 1, v -> v + (v == 1 ? " chunk" : " chunks"));
        public static final IntOption CAPTURE_BELOW = new IntOption("replay.below", "Capture depth",
                "How far below the fighters blocks are recorded", 32, 16, 64, 16, v -> v + " blocks");
        public static final IntOption CAPTURE_ABOVE = new IntOption("replay.above", "Capture height",
                "How far above the fighters blocks are recorded", 48, 16, 96, 16, v -> v + " blocks");
        public static final IntOption NEARBY = new IntOption("replay.nearby", "Nearby players",
                "Record other players within this distance of the fight", 32, 0, 64, 4, v -> v == 0 ? "Off" : v + " blocks");
        public static final ChoiceOption PLACE = new ChoiceOption("replay.place", "Where it plays",
                "On the real spot when the blocks there still match, or always rebuilt above you", 0, "Where it happened", "Above me");
        public static final ChoiceOption CAMERA = new ChoiceOption("replay.camera", "Starting camera",
                "The camera a 3D replay opens with (1-6 switch while watching)", 2,
                "Free camera", "Orbit", "Broadcast", "Your view", "Their view", "Camera path");
        public static final IntOption FLY_SPEED = new IntOption("replay.flySpeed", "Free camera speed",
                "Blocks per second when flying the free camera", 10, 2, 40, 2, v -> v + " b/s");
        public static final BoolOption SMOOTH_FLY = new BoolOption("replay.smoothFly", "Smooth free camera",
                "The free camera speeds up and glides to a stop, for smoother shots. Off: it starts and stops at once", true);
        public static final IntOption ORBIT = new IntOption("replay.orbit", "Orbit distance",
                "How far the orbit camera circles from the fight", 8, 3, 30, 1, v -> v + " blocks");
        public static final BoolOption NAMETAGS = new BoolOption("replay.nametags", "Names above players",
                "Show small names over the players in the 3D replay", true);
        public static final BoolOption SOUNDS = new BoolOption("replay.sounds", "Hit sounds in replays",
                "Play hit sounds as the replay reaches each hit", true);
        public static final ChoiceOption SOUND_STYLE = new ChoiceOption("replay.soundStyle", "Replay hit sounds",
                "The game's own combat sounds where each hit lands, or your hit tier sounds", 0,
                "Game sounds", "Hit tier sounds");
        public static final BoolOption HITBOXES = new BoolOption("replay.hitboxes", "Hitboxes",
                "Draw both fighters' hitboxes in the 3D replay (B while watching)", true);
        public static final BoolOption REACH_LINES = new BoolOption("replay.reachLines", "Reach lines",
                "On each hit, a line from the attacker's eyes to the closest point they could reach, with the distance", true);
        public static final BoolOption DISTANCE = new BoolOption("replay.distance", "Distance line",
                "A line between the fighters with how far apart they are (your eyes to their hitbox)", true);
        public static final IntOption SESSION_STORAGE = new IntOption("replay.sessionStorage", "Recording storage",
                "The most disk space recordings may use; the oldest are deleted past this", 10, 1, 100, 1, v -> v + " GB");
        public static final BoolOption SESSION_BADGE = new BoolOption("replay.sessionBadge", "Recording badge",
                "Show a small REC badge with the time while you are recording", true);
        public static final IntOption KEPT = new IntOption("replay.kept", "Replays kept",
                "Older fights keep their stats but lose their replay", 30, 5, 150, 5, v -> v + " fights");
        public static final ChoiceOption VIDEO_FPS = new ChoiceOption("replay.videoFps", "Video frame rate",
                "60 fps needs the game above 60 FPS while recording", 0, "30 fps", "60 fps");
        public static final ChoiceOption VIDEO_QUALITY = new ChoiceOption("replay.videoQuality", "Video quality",
                "Higher quality makes bigger files", 1, "Small", "Normal", "High");
        public static final TextOption FFMPEG = new TextOption("replay.ffmpeg", "ffmpeg path",
                "Set with /overglow ffmpeg <path> (empty: look in the usual places)", "");
    }

    public static final class Share {
        public static final TextOption PAGE_URL = new TextOption("share.pageUrl", "Stats page address",
                "Where shared links open. Empty: Overglow's own stats page. Set with /overglow site <address>.", "");
    }

    /** Updates and what the Vantage team sends to every client (General page; see vantage.remote). */
    public static final class Updates {
        public static final ChoiceOption AUTO_UPDATE = new ChoiceOption("updates.auto", "Auto-update",
                "When a new Overglow release is out: download it and swap it in when you close the game, just tell you, or do nothing",
                0, "Install on restart", "Just tell me", "Off");
        public static final BoolOption ANNOUNCEMENTS = new BoolOption("updates.announcements", "Overglow announcements",
                "Show news from the Overglow team in chat when you join a world", true);
        /** Staff only: the Mod Mode tag above your name. Not shown on any page except the Staff page. */
        public static final BoolOption MOD_MODE = new BoolOption("staff.modMode", "Mod Mode",
                "Show a MOD MODE tag above your name to every Overglow player (Overglow staff only)", false);
        /** Staff only: hidden from the Vantage online list, logos, tiers and the leaderboard. Staff page only. */
        public static final BoolOption VANISH = new BoolOption("staff.vanish", "Vanish",
                "Hide yourself from other Overglow players: no logo, tier or Mod Mode tag, and you're left out of the online list and leaderboard (Overglow staff only)", false);
        /** Staff only: staff chat lines show in your game chat. Staff page only. */
        public static final BoolOption STAFF_CHAT = new BoolOption("staff.chat", "Staff chat in game chat",
                "Show new Overglow staff chat messages in your game chat, on any server (Overglow staff only)", true);
        /** Staff and testers only. A new id in 1.3.17-beta.10: it's on now, and asks before it installs one ("updates.beta" was off). */
        public static final BoolOption BETA_CHANNEL = new BoolOption("updates.betaTell", "Tell me about new betas",
                "When a new beta is out, asks if you want to update or skip it. Only for staff, testers and players the owner lets in", true);
        /** The beta you skipped. Not on any page. */
        public static final TextOption BETA_SKIPPED = new TextOption("updates.betaSkipped", "", "", "");
        public static final BoolOption CRASH_REPORTS = new BoolOption("updates.crashReports", "Send crash reports",
                "When the game crashed because of Overglow, send the error (not your files or name) to the Overglow team at the next start", true);
        /** Popups and pushed settings already shown. Not on any page. */
        public static final TextOption HUB_SEEN = new TextOption("updates.hubSeen", "", "", "");
        /** The last crash report looked at. Not on any page. */
        public static final TextOption CRASH_SENT = new TextOption("updates.crashSent", "", "", "");
    }

    /** The Community page and what the owner makes for players (1.3.15-beta.4). */
    public static final class Community {
        public static final ChoiceOption SHOW = new ChoiceOption("community.show", "Friends can see",
                "What your Overglow friends see about you while you play", 1, "Nothing", "That I'm online", "My server too");
        public static final BoolOption BRING = new BoolOption("community.bring", "Bring my party along",
                "When you lead a party and join a server, the others are asked along: they get a countdown and join you unless they pick Stay here", true);
        public static final BoolOption FOLLOW = new BoolOption("community.follow", "Follow the party leader",
                "When your party's leader joins a server, you go there too after a short countdown. Stay here stops it", true);
        public static final BoolOption TIPS = new BoolOption("community.tips", "Tips after a loss",
                "A tip from the Overglow team in chat after you lose a fight", true);
        public static final BoolOption CAPES = new BoolOption("community.capes", "Overglow capes",
                "Show the capes other Overglow players picked, and yours", true);
        public static final BoolOption WAVE = new BoolOption("community.wave", "Waving cape",
                "Your Overglow cape moves like cloth, for everyone who sees it. For verified players", true);
        public static final BoolOption SHOW_WINGS = new BoolOption("community.showWings", "Overglow wings",
                "Show the wings other Overglow players picked, and yours", true);
        public static final BoolOption CLAN_TAGS = new BoolOption("community.clanTags", "Clan tags",
                "Show the clan tag next to an Overglow player's name", true);
        public static final BoolOption LOOKS = new BoolOption("community.looks", "Seasonal looks",
                "Snow and other seasonal looks in the menu, when the Overglow team turns one on", true);
        public static final BoolOption USAGE = new BoolOption("community.usage", "Count what I use",
                "Once a week, adds which Overglow mods are on and which settings you changed to totals for the Overglow team. The totals don't say who", true);
        /** Said once before anything is counted. Not on any page. */
        public static final BoolOption USAGE_TOLD = new BoolOption("community.usageTold", "", "", false);
        /** Said once before the replay of a leaderboard win is sent. Not on any page. */
        public static final BoolOption FIGHTS_TOLD = new BoolOption("community.fightsTold", "", "", false);
        // ids of things the owner made, picked on the Community page
        public static final TextOption CAPE = new TextOption("community.cape", "", "", "");
        public static final TextOption WINGS = new TextOption("community.wings", "", "", "");
        public static final TextOption THEME = new TextOption("community.theme", "", "", "");
        public static final TextOption SOUND_PACK = new TextOption("community.soundPack", "", "", "");
        public static final TextOption LANGUAGE = new TextOption("community.language", "", "", "");
        /** A random name for this install, so your account can warn you when it signs in from a new PC. */
        public static final TextOption INSTALL = new TextOption("community.install", "", "", "");
    }

    /** Live coaching (Coach page). Only reads what you could see or hear yourself. */
    public static final class Coach {
        public static final String[] FOCUS_NAMES = {"Everything", "Count their heals", "Never fight on an edge",
                "Only favoured fights", "Watch for third players", "Disengage early", "Sword mechanics"};
        public static final ChoiceOption MODE = new ChoiceOption("coach.mode", "Gamemode",
                "What you're playing. Picks which reads and tips the coach gives (heals, totems, pearls, mace drops...)",
                0, vantage.coach.CoachMode.labels());
        public static final BoolOption AUTO_MODE = new BoolOption("coach.autoMode", "Switch with what I play",
                "Picks the gamemode for the Coach and Skill Tier from your kit (armour, weapons, pots, crystals...) and the server's sidebar. Never mid-fight. A mode you pick yourself stays until your kit changes", true);
        public static final ChoiceOption FOCUS = new ChoiceOption("coach.focus", "Focus this session",
                "Train one habit at a time: only that kind of prompt shows, with a tally for the session", 0, FOCUS_NAMES);
        public static final BoolOption READS = new BoolOption("coach.reads", "Opponent reads",
                "Prompts when you see the opponent eat, drink, splash a potion or throw a pearl, with a running count", true);
        public static final BoolOption ENGAGE = new BoolOption("coach.engage", "Check before fighting",
                "Warns when a player comes at you while your health or armour is low, or they hold the high ground", true);
        public static final BoolOption EDGES = new BoolOption("coach.edges", "Edges, void and lava",
                "Warns when a fight drifts next to a big drop, the void or lava", true);
        public static final BoolOption THIRD = new BoolOption("coach.third", "Third players",
                "Warns when another player you can see or hear comes toward your fight", true);
        public static final BoolOption DISENGAGE = new BoolOption("coach.disengage", "Back off early",
                "Tells you to reset while it's still possible: losing the trade at low health, or chasing too far", true);
        public static final BoolOption CHAT = new BoolOption("coach.chat", "Coach messages in chat",
                "Also post the coach's after-fight lines (work on, why you lost, the breakdown, your tier) and gamemode switches in chat. Off: they stay on the Coach panel, the Coach page and replays", false);
        public static final BoolOption REVIEW = new BoolOption("coach.review", "Review after a loss",
                "After a lost fight, names the decision that most likely led to it, on the panel and in Replays", true);
        public static final IntOption LOW_HEALTH = new IntOption("coach.lowHealth", "Low health",
                "Below this much health a fight is not in your favour", 12, 4, 18, 1, v -> String.format("%.1f \u2764", v / 2.0));
        public static final IntOption LOW_ARMOR = new IntOption("coach.lowArmor", "Worn armour",
                "A piece of your armour below this durability counts as worn", 15, 5, 50, 5, v -> v + "%");
        public static final IntOption THIRD_RANGE = new IntOption("coach.thirdRange", "Third player range",
                "How close another player must be to count as joining your fight", 20, 8, 40, 2, v -> v + " blocks");
        public static final ChoiceOption AMOUNT = new ChoiceOption("coach.amount", "Tip amount",
                "How often live tips show in a fight. Few: only what needs an answer now. Normal: more kinds of tips. Lots: a tip whenever there's something to say, and advice in quiet moments",
                2, "Few", "Normal", "Lots");
        public static final BoolOption ADAPT = new BoolOption("coach.adapt", "Adapt to me",
                "Learns which tips you follow and which help: tips you've got show less, ones you skip and ones for your weakest skills show sooner", true);
        public static final BoolOption REPLAY_PAUSE = new BoolOption("coach.replayPause", "Pause on key moments",
                "On the replay's Coach tab, playback stops on big mistakes (getting comboed, crit out, swinging out of range, late jump resets) so you can look", true);
        public static final BoolOption SOUND = new BoolOption("coach.sound", "Warning sound",
                "A short sound with red warnings (edge, void, third player, back off)", true);
    }

    /**
     * Small game tweaks (1.3.3-beta.22): toggle sprint and sneak, the time and weather you see, the damage tint,
     * nametags, hitbox colours, chat and the scoreboard. Ideas from Polyfrost's mods, written fresh for Vantage.
     */
    public static final class Tweaks {
        // movement
        public static final BoolOption TOGGLE_SPRINT = new BoolOption("tweaks.toggleSprint", "Toggle sprint",
                "Sprint stays on without holding the key. The Toggle sprint key (Keybinds) flips it", false);
        /** Toggle sneak's on/off, kept across restarts like toggle sprint. Flipped with its key. */
        public static final BoolOption TOGGLE_SNEAK = new BoolOption("tweaks.toggleSneak", "Toggle sneak",
                "Sneak stays on without holding the key. The Toggle sneak key (Keybinds) flips it", false);
        public static final BoolOption SNEAK_OFF_FLYING = new BoolOption("tweaks.sneakOffFlying", "Stop sneaking to fly",
                "Toggle sneak turns itself off when you start flying, so you don't sink", true);

        // world look
        public static final BoolOption TIME = new BoolOption("tweaks.time", "Change the time",
                "Show a time of day you pick. Only what you see changes; the server's time stays the same", false);
        public static final IntOption TIME_OF_DAY = new IntOption("tweaks.timeOfDay", "Time of day",
                "The time you see. 6:00 is sunrise, 18:00 sunset", 720, 0, 1435, 15, Tweaks::clock);
        public static final BoolOption REAL_TIME = new BoolOption("tweaks.realTime", "Use my real time",
                "Follow your computer's clock instead of the slider", false);
        public static final ChoiceOption WEATHER = new ChoiceOption("tweaks.weather", "Weather",
                "The weather you see. Only you see it; the server's weather stays the same", 0,
                "Server's", "Clear", "Rain", "Thunder");
        public static final IntOption WEATHER_STRENGTH = new IntOption("tweaks.weatherStrength", "Weather strength",
                "How heavy the rain or storm you picked is", 100, 10, 100, 5, Prefs::pct);

        // damage tint
        public static final BoolOption TINT = new BoolOption("tweaks.tint", "Custom damage tint",
                "Change the red flash players and mobs get when they're hurt", false);
        public static final ColorOption TINT_COLOR = new ColorOption("tweaks.tintColor", "Tint colour",
                "The colour of the hurt flash", 0xFFFF0000, false);
        public static final IntOption TINT_STRENGTH = new IntOption("tweaks.tintStrength", "Tint strength",
                "How strong the hurt flash is. The game's own is 30%", 30, 0, 100, 5, Prefs::pct);
        public static final BoolOption TINT_FADE = new BoolOption("tweaks.tintFade", "Fade out",
                "The flash fades away instead of stopping at once", false);
        public static final BoolOption TINT_CAUSES = new BoolOption("tweaks.tintCauses", "A colour for each cause",
                "Another colour for your crits, arrows, explosions and everything that isn't a hit", false);
        public static final ColorOption TINT_CRIT = new ColorOption("tweaks.tintCrit", "Your crits", "When your critical hit lands", 0xFFFFD43B, false);
        public static final ColorOption TINT_ARROW = new ColorOption("tweaks.tintArrow", "Arrows and throws", "Arrows, tridents, snowballs and other projectiles", 0xFF4DABF7, false);
        public static final ColorOption TINT_BLAST = new ColorOption("tweaks.tintBlast", "Explosions", "Crystals, anchors, TNT and creepers", 0xFFB794F6, false);
        public static final ColorOption TINT_OTHER = new ColorOption("tweaks.tintOther", "Everything else", "Fire, poison, falling and drowning", 0xFFFF922B, false);

        // nametags
        public static final BoolOption TAGS = new BoolOption("tweaks.nametags", "Nametags",
                "Off: names look like Minecraft's own, without badges and tiers. Your settings are kept", true);
        public static final BoolOption OWN_NAMETAG = new BoolOption("tweaks.ownNametag", "Your own nametag",
                "Show your nametag above you in third person (F5)", false);
        public static final BoolOption HIDE_NAMETAGS = new BoolOption("tweaks.hideNametags", "Hide all nametags",
                "Hide the names above players and mobs", false);
        public static final IntOption TAG_SCALE = new IntOption("tweaks.tagScale", "Size",
                "How big nametags are", 100, 50, 200, 5, Prefs::pct);
        public static final IntOption TAG_BG_OPACITY = new IntOption("tweaks.tagBgOpacity", "Background opacity",
                "How see-through the box behind names is; 0 hides it", 25, 0, 100, 5, Prefs::pct);
        public static final ColorOption TAG_BG_COLOR = new ColorOption("tweaks.tagBgColor", "Background colour",
                "The colour of the box behind names", 0xFF000000, true);
        public static final BoolOption TAG_SHADOW = new BoolOption("tweaks.tagShadow", "Text shadow",
                "A shadow under nametag text, so it reads on any background", false);
        public static final BoolOption TAG_THROUGH_WALLS = new BoolOption("tweaks.tagThroughWalls", "See through walls",
                "Faintly show names behind blocks, like the game does", true);
        public static final BoolOption TAG_HEALTH = new BoolOption("tweaks.tagHealth", "Show health",
                "Players' health after their name", false);
        public static final BoolOption TAG_PING = new BoolOption("tweaks.tagPing", "Show ping",
                "Players' ping after their name", false);
        public static final BoolOption ROLE_BADGES = new BoolOption("tweaks.roleBadges", "Overglow badges",
                "The Overglow logo next to the names of Overglow players, coloured by their role", true);
        public static final BoolOption TAB_BADGES = new BoolOption("tweaks.tabBadges", "Badges in the tab list",
                "The Overglow logo before Overglow players' names in the tab list too", true);
        public static final BoolOption SHOW_TIERS = new BoolOption("tweaks.showTiers", "Tiers by names",
                "Show Overglow players' skill tier before their name, like \"HT3 | Name\", on nametags and in the tab list", true);
        public static final ChoiceOption TIER_SHOWN = new ChoiceOption("tweaks.tierShown", "Tier shown",
                "Which skill tier shows by names: their highest kit, their overall skill tier, or one kit", 0, vantage.badge.TierTags.choices());
        public static final ChoiceOption TIER_COLORS = new ChoiceOption("tweaks.tierColors", "Tier colour",
                "How tiers are coloured: gold, silver and bronze by tier, the player's role colour, or white", 0,
                "Tier colours", "Role colour", "White");
        public static final ChoiceOption TIER_SEPARATOR = new ChoiceOption("tweaks.tierSeparator", "Tier separator",
                "What goes between the tier and the name", 0, "HT3 | Name", "HT3 • Name", "[HT3] Name", "HT3 Name");
        public static final BoolOption SHARE_TIER = new BoolOption("tweaks.shareTier", "Share my tier",
                "Send your skill tiers with your check-in so other Overglow players can see your tier", true);
        public static final BoolOption CHECK_IN = new BoolOption("tweaks.checkIn", "Show others you use Overglow",
                "Check in with the Overglow server (your Minecraft UUID only) so Overglow players see each other's logo", true);
        public static final BoolOption NICK_HIDER = new BoolOption("tweaks.nickHider", "Nick hider",
                "Show a nick in place of your name everywhere on your screen. Only you see it", false);
        public static final TextOption NICK = new TextOption("tweaks.nick", "Your nick",
                "What your name turns into. Set with /overglow nick <name>", "");
        public static final TextOption SERVER_NICK = new TextOption("tweaks.serverNick", "Server nick",
                "A nick the server gave you, hidden too. Set with /overglow servernick <name>", "");
        public static final BoolOption HIDE_SKIN = new BoolOption("tweaks.hideSkin", "Hide your skin",
                "With the nick hider on, you wear the default skin on your own screen", false);

        // hitboxes
        public static final BoolOption HITBOX = new BoolOption("tweaks.hitbox", "Your own hitboxes",
                "Draw hitboxes your way instead of Minecraft's", false);
        public static final BoolOption HITBOX_ALWAYS = new BoolOption("tweaks.hitboxAlways", "Show without F3 + B",
                "Hitboxes are on all the time, without the debug keys", false);
        public static final ChoiceOption HITBOX_STYLE = new ChoiceOption("tweaks.hitboxStyle", "Lines", "What the box is drawn with", 0, "Solid", "Dashed", "Corners");
        public static final IntOption HITBOX_WIDTH = new IntOption("tweaks.hitboxWidth", "Line width", "How thick the lines are", 25, 10, 80, 5, v -> v / 10f + " px");
        public static final IntOption HITBOX_FILL = new IntOption("tweaks.hitboxFill", "Fill", "How solid the sides of the box are", 0, 0, 60, 5, v -> v == 0 ? "Off" : v + "%");
        public static final BoolOption HITBOX_EYE_LINE = new BoolOption("tweaks.hitboxEyeLine", "Eye height", "The ring at eye height", true);
        public static final BoolOption HITBOX_LOOK_LINE = new BoolOption("tweaks.hitboxLookLine", "Look direction", "The arrow that shows where they look", true);
        public static final ColorOption HITBOX_COLOR = new ColorOption("tweaks.hitboxColor", "Hitbox",
                "The outline of every hitbox", 0xFFFFFFFF, true);
        public static final ColorOption HITBOX_TARGET = new ColorOption("tweaks.hitboxTarget", "Looked at",
                "The hitbox of whatever is under your crosshair", 0xFF55FF55, false);
        public static final ColorOption HITBOX_HURT = new ColorOption("tweaks.hitboxHurt", "Can't be hit yet",
                "While a player or mob is still in its hurt time after a hit (i-frames)", 0xFFFF5555, false);
        public static final ColorOption HITBOX_EYES = new ColorOption("tweaks.hitboxEyes", "Eye height colour",
                "The ring at eye height", 0xFFFF0000, false);
        public static final ColorOption HITBOX_LOOK = new ColorOption("tweaks.hitboxLook", "Look direction colour",
                "The arrow that shows where they look", 0xFF0000FF, false);
        public static final BoolOption HITBOX_PLAYERS = new BoolOption("tweaks.hitboxOnPlayers", "Players", "Hitboxes of other players, and yours in third person", true);
        public static final BoolOption HITBOX_MOBS = new BoolOption("tweaks.hitboxOnMobs", "Mobs and animals", "Hitboxes of everything else that's alive", true);
        public static final BoolOption HITBOX_CRYSTALS = new BoolOption("tweaks.hitboxOnCrystals", "End crystals", "Hitboxes of end crystals", true);
        public static final BoolOption HITBOX_THROWN = new BoolOption("tweaks.hitboxOnThrown", "Arrows and throws", "Hitboxes of arrows, pearls and other projectiles", true);
        public static final BoolOption HITBOX_OTHER = new BoolOption("tweaks.hitboxOnOther", "Items and the rest", "Hitboxes of dropped items, boats, item frames and so on", true);
        public static final BoolOption HITBOX_ONLY_TARGET = new BoolOption("tweaks.hitboxOnlyTarget", "Only what you look at", "Just the one under your crosshair", false);
        public static final IntOption HITBOX_RANGE = new IntOption("tweaks.hitboxRange", "Within", "Boxes farther away aren't drawn", 0, 0, 64, 1, v -> v == 0 ? "Any distance" : v + " blocks");

        // chat and scoreboard
        // 1.3.6-beta.20: the sound-only parts of Mace Optimizer and Anchor Optimizer (ideas only)
        public static final BoolOption INSTANT_MACE = new BoolOption("tweaks.instantMace", "Instant mace smash sound",
                "Hear a mace smash the moment you hit, not after your ping. Only the sound: the hit itself is still the server's call", false);
        public static final BoolOption INSTANT_ANCHOR = new BoolOption("tweaks.instantAnchor", "Instant anchor charge sound",
                "Hear a respawn anchor charge the moment you add glowstone, not after your ping. Only the sound: the anchor changes when the server says", false);
        public static final BoolOption STACK_CHAT = new BoolOption("tweaks.stackChat", "Stack repeated messages",
                "The same message twice in a row shows once with a count, like \"Hello (x3)\"", true);
        public static final BoolOption HIDE_SCORES = new BoolOption("tweaks.hideScores", "Hide scoreboard numbers",
                "Hide the red numbers on the right of the sidebar scoreboard", false);
        // 1.3.13: more for the Chat, Scoreboard, Hitboxes, Time & Weather and Damage tint cards
        public static final ChoiceOption STACK_STYLE = new ChoiceOption("tweaks.stackStyle", "Count style",
                "How the count after a stacked message looks", 0, "(x3)", "[x3]", "x3", "[3]");
        public static final ColorOption STACK_COLOR = new ColorOption("tweaks.stackColor", "Count colour",
                "The colour of the count after a stacked message", 0xFFAAAAAA, false);
        public static final BoolOption CHAT_TIMESTAMPS = new BoolOption("tweaks.chatTimestamps", "Timestamps",
                "The time each message came in, in front of it", false);
        public static final ChoiceOption CHAT_TIME_FORMAT = new ChoiceOption("tweaks.chatTimeFormat", "Timestamp format",
                "How the time in front of messages is written", 0, "14:05", "2:05 PM", "14:05:09");
        public static final ColorOption CHAT_TIME_COLOR = new ColorOption("tweaks.chatTimeColor", "Timestamp colour",
                "The colour of the time in front of messages", 0xFF808080, false);
        public static final BoolOption HIDE_SCOREBOARD = new BoolOption("tweaks.hideScoreboard", "Hide the scoreboard",
                "Hide the sidebar scoreboard completely", false);
        public static final BoolOption HIDE_SCOREBOARD_FIGHT = new BoolOption("tweaks.hideScoreboardFight", "Hide during fights",
                "Hide the sidebar scoreboard while you're fighting, so it doesn't get in the way", false);
        public static final BoolOption HITBOX_HURT_ON = new BoolOption("tweaks.hitboxHurtOn", "Show i-frames",
                "Another colour while someone can't be hit yet", true);
        public static final ChoiceOption TIME_SPEED = new ChoiceOption("tweaks.timeSpeed", "Moving time",
                "Let your picked time move on: the sun and moon travel across the sky", 0, "Stays still", "Slow", "Normal", "Fast");
        public static final BoolOption TINT_RAINBOW = new BoolOption("tweaks.tintRainbow", "Rainbow tint",
                "The hurt flash cycles through every colour", false);
        public static final IntOption TINT_RAINBOW_SPEED = new IntOption("tweaks.tintRainbowSpeed", "Rainbow speed",
                "How fast the rainbow tint changes colour", 5, 1, 20, 1, String::valueOf);

        static {
            // off means Minecraft's own nametags. The nick hider and what you share have their own switches
            for (BoolOption o : new BoolOption[]{OWN_NAMETAG, HIDE_NAMETAGS, TAG_SHADOW, TAG_HEALTH, TAG_PING, ROLE_BADGES, TAB_BADGES, SHOW_TIERS}) o.under(TAGS, false);
            TAG_THROUGH_WALLS.under(TAGS, true);
            TAG_SCALE.under(TAGS, 100);
        }

        /** 0..1439 minutes as "06:30". */
        static String clock(int minutes) { return String.format("%02d:%02d", minutes / 60, minutes % 60); }
    }

    /** How Vantage's own HUD is drawn (1.3.6-beta.19). */
    public static final class Performance {
        // 1.3.6-beta.19: HUD caching. Index 0 is every frame; the rest are refreshes per second
        public static final ChoiceOption HUD_REFRESH = new ChoiceOption("perf.hudRefresh", "HUD refresh rate",
                "How often Overglow's HUD is drawn again. It's drawn as one picture, and in between the game just shows that picture, which costs almost nothing",
                2, "Every frame", "240 a second", "120 a second", "60 a second");
        // 1.3.6-beta.25: switches for the optimizations that used to be always on
        public static final BoolOption HUD_PICTURE = new BoolOption("perf.hudPicture", "Draw the HUD as one picture",
                "Draw Overglow's HUD into one picture at the refresh rate below and show that picture in between. Off draws every element every frame", true);
        public static final BoolOption HUD_BATCH = new BoolOption("perf.hudBatch", "Batch HUD boxes",
                "Keep every rounded box Overglow draws in one shared texture, so the game draws them all at once instead of one by one (the idea of GUI batching mods like ImmediatelyFast)", true);
        public static final BoolOption TEXT_CACHE = new BoolOption("perf.textCache", "Keep HUD text layout",
                "Remember how each piece of HUD text is laid out instead of working it out again every frame", true);
        public static final BoolOption NAMETAG_REUSE = new BoolOption("perf.nametagReuse", "Reuse nametag layout",
                "When a player's nametag hasn't changed, hand the game last frame's copy so it keeps its text layout instead of redoing it", true);
        public static final BoolOption MOVING_CAPES = new BoolOption("perf.movingCapes", "Animated capes and wings",
                "Off shows animated Overglow capes and wings without their animation, which uses less graphics memory", true);
        public static int hudRefreshHz() { return switch (HUD_REFRESH.i()) { case 1 -> 240; case 2 -> 120; case 3 -> 60; default -> 0; }; }
    }
}
