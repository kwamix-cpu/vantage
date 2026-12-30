package vantage.config;

/**
 * Settings of the small mods Vantage has its own version of (1.3.14-beta.7), so they work the same on every Minecraft
 * version. The ideas come from the mods credited in THIRD_PARTY_NOTICES.md; the code is Vantage's. All off by default.
 */
public final class Extras {
    private Extras() {}

    static void init() {
        Light.FULLBRIGHT.get();
        Overlays.VIGNETTE.get();
        World.LIGHTNING.get();
        Shake.WORLD_BOB.get();
        Hand.ENABLED.get();
        Chat.FILTER.get();
        Slots.ENABLED.get();
        Cues.ENABLED.get();
        Stream.ENABLED.get();
        Shots.BUTTONS.get();
        Quit.CONFIRM.get();
        Zoom.ENABLED.get();
        Points.ENABLED.get();
        Maps.ENABLED.get();
        Blur.ENABLED.get();
    }

    /** Puts options whose defaults are Minecraft's own look under their card's switch. */
    private static void card(BoolOption card, Option<?>... options) { for (Option<?> o : options) under(o, card); }

    private static <T> void under(Option<T> o, BoolOption card) { o.under(card, o.defaultValue); }

    private static String pct(int v) { return v + "%"; }

    private static String off(int v) { return v == 0 ? "Hidden" : v + "%"; }

    /** After Zoomify (1.3.14-beta.11). */
    public static final class Zoom {
        public static final int HOLD = 0, SMOOTH = 0, INSTANT = 3;
        public static final BoolOption ENABLED = new BoolOption("extra.zoom", "Zoom", "Look closer while you hold the zoom key", true);
        public static final ChoiceOption MODE = new ChoiceOption("extra.zoomMode", "Zoom key", "Hold it, or press once to zoom in and again to zoom out", HOLD, "Hold", "Press");
        public static final IntOption AMOUNT = new IntOption("extra.zoomAmount", "Zoom amount", "How close it gets", 40, 15, 200, 5, v -> v / 10f + "x");
        public static final BoolOption SCROLL = new BoolOption("extra.zoomScroll", "Scroll to zoom more", "The mouse wheel zooms while you're zoomed in, instead of changing your slot", true);
        public static final BoolOption REMEMBER = new BoolOption("extra.zoomRemember", "Remember the scroll", "The next zoom starts where you left the wheel", false);
        public static final ChoiceOption STYLE = new ChoiceOption("extra.zoomStyle", "Movement", "How the zoom moves in and out", SMOOTH, "Smooth", "Quick start", "Even", "Instant");
        public static final IntOption TIME_IN = new IntOption("extra.zoomIn", "Zoom in time", "How long zooming in takes", 200, 50, 1500, 50, v -> v + " ms");
        public static final IntOption TIME_OUT = new IntOption("extra.zoomOut", "Zoom out time", "How long zooming out takes", 150, 50, 1500, 50, v -> v + " ms");
        public static final IntOption SENSITIVITY = new IntOption("extra.zoomSensitivity", "Slower mouse", "How much the mouse slows down with the zoom. At 100% aiming feels the same as without it", 100, 0, 100, 5, v -> v == 0 ? "Off" : v + "%");
        public static final BoolOption CINEMATIC = new BoolOption("extra.zoomCinematic", "Cinematic camera", "The view glides after your mouse while zoomed in", false);
        public static final BoolOption STEADY = new BoolOption("extra.zoomSteady", "Steady view", "Walking and damage shake get smaller the closer you zoom", true);
        public static final BoolOption HIDE_HAND = new BoolOption("extra.zoomHand", "Hide your hand", "Your hand isn't drawn while zoomed in", false);
        public static final BoolOption HIDE_HUD = new BoolOption("extra.zoomHud", "Hide the Overglow HUD", "Overglow's HUD isn't drawn while zoomed in", false);
        public static final BoolOption LEVEL = new BoolOption("extra.zoomLevel", "Show the zoom", "The zoom above your crosshair when you scroll, like 6.5x", true);
    }

    /** After Aurora Client's map (2.0.0). */
    public static final class Maps {
        public static final BoolOption ENABLED = new BoolOption("extra.map", "World map", "Remembers the land you've seen in each world and server", true);
    }

    /** After Waypoints Plus (1.3.14-beta.11). */
    public static final class Points {
        public static final BoolOption ENABLED = new BoolOption("extra.points", "Waypoints", "Shows the places you saved", true);
        public static final ChoiceOption NAMES = new ChoiceOption("extra.pointsNames", "Names", "When a waypoint's name shows", 0, "Always", "When you look at it", "Never");
        public static final BoolOption DISTANCE = new BoolOption("extra.pointsDistance", "Distance", "How far away it is, next to the name", true);
        public static final IntOption SIZE = new IntOption("extra.pointsSize", "Size", "How big the markers and names are", 100, 50, 200, 10, Extras::pct);
        public static final IntOption OPACITY = new IntOption("extra.pointsOpacity", "Strength", "How solid they look", 90, 20, 100, 5, Extras::pct);
        public static final BoolOption BEAM = new BoolOption("extra.pointsBeam", "Beam", "A line that rises from the place", true);
        public static final BoolOption EDGE = new BoolOption("extra.pointsEdge", "Keep at the screen's edge", "Places you're not facing wait at the edge of the screen", false);
        public static final IntOption FAR = new IntOption("extra.pointsFar", "Hide beyond", "Places farther away than this don't show", 0, 0, 10000, 100, v -> v == 0 ? "Never" : v + " blocks");
        public static final IntOption NEAR = new IntOption("extra.pointsNear", "Hide within", "Places you've reached don't show", 5, 0, 50, 1, v -> v == 0 ? "Never" : v + " blocks");
        public static final BoolOption FIGHTS = new BoolOption("extra.pointsFights", "Hide during fights", "No waypoints while you fight", true);
        public static final BoolOption DEATH = new BoolOption("extra.pointsDeath", "Save where you die", "Keeps one waypoint at the last place you died in each world", false);
        public static final BoolOption NETHER = new BoolOption("extra.pointsNether", "Link the Nether", "In the Nether, Overworld places show where their portal would be, and the other way round", false);
    }

    /** After Natural Motion Blur (1.3.14-beta.11); the kinds since 1.3.14-beta.13, Smooth since 2.0.2-beta.2. */
    public static final class Blur {
        public static final int SMOOTH = 0, CAMERA = 1, FILM = 2, ECHO = 3, SPEED = 4;
        public static final BoolOption ENABLED = new BoolOption("extra.blur", "Motion blur", "Everything that moves blurs smoothly", false);
        public static final ChoiceOption KIND = new ChoiceOption("extra.blurType", "Kind", "What the blur looks like", SMOOTH, "OV1", "OV2", "OV3", "OV4", "OV5");
        public static final String[] ABOUT = {
                "The main one, frame blending: each picture melts into the next one: turns, players, mobs and your hand all blur. The HUD stays sharp.",
                "Camera: smears the picture the way you turn, like a real camera. Only turns blur, not players or mobs.",
                "Film: OV2 and a short trail together, for smooth videos.",
                "Echo: separate after-images that follow your turns.",
                "Speed: the edges of the screen rush by when you move fast: sprinting, riding or flying."};
        public static final IntOption STRENGTH = new IntOption("extra.blurStrength", "Strength", "How much blur there is. It looks the same at any frame rate", 50, 5, 100, 5, Extras::pct);

        // Smooth
        public static final BoolOption LONG = new BoolOption("extra.blurLong", "Long fade", "The blur takes longer to fade, so it looks smokier", false);
        public static final BoolOption HAND_TOO = new BoolOption("extra.blurHandToo", "Blur your hand", "Your hand and what you hold blur along with the world", true);

        // the smear (Camera, Film, Speed)
        public static final ChoiceOption QUALITY = new ChoiceOption("extra.blurQuality", "Smoothness", "How fine the smear is. Finer costs a few frames", 1, "Fast", "Normal", "Finest");
        public static final IntOption LIMIT = new IntOption("extra.blurLimit", "Longest smear", "The most a fast turn can smear, as a share of the screen", 20, 5, 50, 5, Extras::pct);
        public static final ChoiceOption WAY = new ChoiceOption("extra.blurWay", "Turns that blur", "Which way you have to turn", 0, "Every way", "Left and right", "Up and down");
        public static final IntOption TRAIL = new IntOption("extra.blurTrail", "Trail length", "How long OV3's trail is next to its smear", 50, 10, 100, 10, Extras::pct);
        public static final IntOption ECHO_GAP = new IntOption("extra.blurEchoGap", "Time between echoes", "Longer puts them further apart", 50, 20, 200, 10, v -> v + " ms");
        public static final IntOption ECHO_FADE = new IntOption("extra.blurEchoFade", "Older echoes", "How much of each older echo is left. More means more of them", 50, 0, 80, 5, Extras::pct);
        public static final IntOption SPEED_FROM = new IntOption("extra.blurSpeedFrom", "Starts at", "How fast you have to move. Walking is 4, sprinting is 6 and flying with an elytra is about 30", 5, 0, 30, 1, v -> v + " blocks/s");

        // where and when
        public static final IntOption MIDDLE = new IntOption("extra.blurMiddle", "Clear middle", "Keeps the area around your crosshair sharp, as a share of the screen's height", 0, 0, 100, 5, v -> v == 0 ? "Off" : v + "%");
        public static final BoolOption HAND = new BoolOption("extra.blurHand", "Clear hand", "Your hand and what you hold stay sharp", true);
        public static final IntOption TURN_FROM = new IntOption("extra.blurTurnFrom", "Only fast turns", "Turning slower than this doesn't blur", 0, 0, 720, 30, v -> v == 0 ? "Off" : v + "\u00b0/s");
        public static final BoolOption FIGHTS = new BoolOption("extra.blurFights", "Clear during fights", "No blur while you fight", false);
        public static final BoolOption ZOOM = new BoolOption("extra.blurZoom", "Clear while zoomed", "No blur while you zoom in", true);
        public static final IntOption LOW_FPS = new IntOption("extra.blurLowFps", "Off below", "No blur while your frame rate is lower than this", 0, 0, 240, 10, v -> v == 0 ? "Never" : v + " FPS");

        /** One click for a whole look. */
        public static final String[] LOOKS = {"Light", "Normal", "Heavy", "PvP", "Cinematic", "Dream", "Rush"};
        private static final int[][] LOOK = {   // kind, strength, clear middle, only fast turns
                {SMOOTH, 30, 0, 0}, {SMOOTH, 50, 0, 0}, {SMOOTH, 75, 0, 0}, {SMOOTH, 40, 40, 120}, {FILM, 60, 0, 0}, {ECHO, 70, 0, 0}, {SPEED, 70, 0, 0}};
        private static final IntOption[] SLIDERS = {STRENGTH, MIDDLE, TURN_FROM};

        /** The look the settings are on, or -1. */
        public static int look() {
            for (int l = 0; l < LOOK.length; l++) {
                boolean same = KIND.i() == LOOK[l][0];
                for (int i = 0; i < SLIDERS.length; i++) same &= SLIDERS[i].i() == LOOK[l][i + 1];
                if (same) return l;
            }
            return -1;
        }

        public static void use(int look) {
            KIND.set(LOOK[look][0]);
            for (int i = 0; i < SLIDERS.length; i++) SLIDERS[i].set(LOOK[look][i + 1]);
        }
    }

    /** After BetterGamma and Better Night Vision. */
    public static final class Light {
        public static final BoolOption FULLBRIGHT = new BoolOption("extra.fullbright", "Fullbright", "See in the dark without changing Minecraft's brightness", false);
        public static final IntOption STRENGTH = new IntOption("extra.fullbrightStrength", "Fullbright strength", "How bright the dark gets", 100, 10, 100, 5, Extras::pct);
        public static final BoolOption FADE = new BoolOption("extra.fullbrightFade", "Fade in and out", "Fullbright turns up and down smoothly", true);
        public static final BoolOption NO_FLASH = new BoolOption("extra.nightVisionSteady", "Steady night vision", "Night vision doesn't flash when it's about to run out", false);
        public static final IntOption NIGHT_VISION = new IntOption("extra.nightVisionStrength", "Night vision strength", "How bright the night vision effect is", 100, 0, 100, 5, Extras::pct);
    }

    /** After Overlay Tweaks and Vignette Tweaks. */
    public static final class Overlays {
        public static final BoolOption ENABLED = new BoolOption("extra.overlays", "Screen overlays", "Off: they look like Minecraft's own. Your settings are kept", true);
        public static final IntOption FIRE_HEIGHT = new IntOption("extra.fireHeight", "Fire lower by", "Moves the fire on your screen down", 0, 0, 100, 5, Extras::pct);
        public static final IntOption FIRE = new IntOption("extra.fireOpacity", "Fire", "How strong the fire on your screen is", 100, 0, 100, 5, Extras::off);
        public static final BoolOption FIRE_RESISTANT = new BoolOption("extra.fireResistant", "No fire with Fire Resistance", "Hides the fire on your screen while it can't hurt you", false);
        public static final BoolOption WATER = new BoolOption("extra.waterOverlay", "Hide water overlay", "No texture on your screen under water", false);
        public static final BoolOption BLOCK = new BoolOption("extra.blockOverlay", "Hide block overlay", "No texture on your screen when your head is in a block", false);
        public static final IntOption PUMPKIN = new IntOption("extra.pumpkin", "Pumpkin", "How strong the carved pumpkin's view is", 100, 0, 100, 5, Extras::off);
        public static final IntOption SNOW = new IntOption("extra.powderSnow", "Powder snow", "How strong the frost on your screen is", 100, 0, 100, 5, Extras::off);
        public static final IntOption PORTAL = new IntOption("extra.portal", "Portal", "How strong the nether portal is on your screen", 100, 0, 100, 5, Extras::off);
        public static final IntOption TOTEM = new IntOption("extra.totemPop", "Totem pop size", "How big the totem is when it pops", 100, 0, 150, 5, Extras::off);
        public static final ColorOption COOLDOWN = new ColorOption("extra.cooldownColor", "Item cooldown", "The colour over an item that's cooling down", 0x7FFFFFFF, true);
        public static final ChoiceOption VIGNETTE = new ChoiceOption("extra.vignette", "Vignette", "The dark edges of the screen", 0, "Minecraft's", "Hidden", "Your own");
        public static final IntOption VIGNETTE_STRENGTH = new IntOption("extra.vignetteStrength", "Vignette strength", "How dark the edges are", 50, 0, 100, 5, Extras::pct);
        public static final ColorOption VIGNETTE_COLOR = new ColorOption("extra.vignetteColor", "Vignette colour", "The colour of the edges", 0xFF000000, false);
        public static final IntOption VIGNETTE_HEALTH = new IntOption("extra.vignetteHealth", "Red when low below", "The edges turn red under this much health", 0, 0, 20, 1, v -> v == 0 ? "Off" : v / 2f + " hearts");

        static {
            card(ENABLED, FIRE_HEIGHT, FIRE, FIRE_RESISTANT, WATER, BLOCK, PUMPKIN, SNOW, PORTAL, TOTEM, COOLDOWN, VIGNETTE, VIGNETTE_STRENGTH,
                    VIGNETTE_COLOR, VIGNETTE_HEALTH);
        }
    }

    /** After Render Tweaks. */
    public static final class World {
        public static final BoolOption ENABLED = new BoolOption("extra.world", "World", "Off: the world looks like Minecraft's own. Your settings are kept", true);
        public static final BoolOption LIGHTNING = new BoolOption("extra.hideLightning", "Hide lightning bolts", "Lightning isn't drawn", false);
        public static final BoolOption FOLIAGE = new BoolOption("extra.hideFoliage", "Hide grass and ferns", "Short and tall grass, ferns and dead bushes aren't drawn", false);
        public static final ChoiceOption BOBBER = new ChoiceOption("extra.bobber", "Fishing bobbers", "Which bobbers are drawn", 0, "Shown", "Not when stuck on you", "Hidden");
        public static final ColorOption LINE = new ColorOption("extra.fishingLine", "Fishing line", "The colour of fishing lines", 0xFF000000, false);
        public static final BoolOption BORDER = new BoolOption("extra.hideBorder", "Hide the world border", "The border isn't drawn. It still stops you", false);
        public static final BoolOption BORDER_COLORED = new BoolOption("extra.borderColored", "Your own border colour", "Use the colour below for the world border", false);
        public static final ColorOption BORDER_COLOR = new ColorOption("extra.borderColor", "Border colour", "The colour of the world border", 0xFF20A0FF, false);

        static {
            card(ENABLED, LIGHTNING, FOLIAGE, BOBBER, LINE, BORDER, BORDER_COLORED, BORDER_COLOR);
        }
    }

    /** After Shake Tweaks: how much of each of the game's shakes is left, on the Old Animations page. */
    public static final class Shake {
        public static final IntOption WORLD_BOB = shake("extra.shakeWorldBob", "Walking, your view", "How much the world bobs when you walk");
        public static final IntOption HAND_BOB = shake("extra.shakeHandBob", "Walking, your hand", "How much your hand bobs when you walk");
        public static final IntOption SWAY = shake("extra.shakeSway", "Looking around, your hand", "How far your hand trails behind when you turn");
        public static final IntOption WORLD_HURT = shake("extra.shakeWorldHurt", "Getting hit, your view", "How much the world tilts when you take damage");
        public static final IntOption HAND_HURT = shake("extra.shakeHandHurt", "Getting hit, your hand", "How much your hand tilts when you take damage");
        public static final IntOption[] ALL = {WORLD_BOB, HAND_BOB, SWAY, WORLD_HURT, HAND_HURT};

        /** One click for all of them, in the order of {@link #ALL}. */
        public static final String[] PRESETS = {"Minecraft", "Light", "PvP", "Still"};
        private static final int[][] PRESET = {{100, 100, 100, 100, 100}, {40, 60, 100, 40, 40}, {0, 100, 100, 0, 0}, {0, 0, 0, 0, 0}};

        /** The preset the sliders are on, or -1. */
        public static int preset() {
            for (int p = 0; p < PRESET.length; p++) {
                boolean same = true;
                for (int i = 0; i < ALL.length; i++) same &= ALL[i].i() == PRESET[p][i];
                if (same) return p;
            }
            return -1;
        }

        public static void use(int preset) { for (int i = 0; i < ALL.length; i++) ALL[i].set(PRESET[preset][i]); }

        private static IntOption shake(String id, String label, String description) {
            return new IntOption(id, label, description, 100, 0, 150, 5, v -> v == 0 ? "Off" : v + "%");
        }
    }

    /** After Held Item Tweaks: where your items sit, for everything and on their own for some kinds. */
    public static final class Hand {
        public static final String[] KINDS = {"Everything", "Weapons and tools", "Shield", "Totem", "Bow and crossbow", "Food and potions", "Blocks", "Empty hand"};
        public static final BoolOption ENABLED = new BoolOption("extra.hand", "Held items", "Move, turn and resize what you hold", false);
        public static final IntOption SWING = new IntOption("extra.handSwing", "Swing time", "How long a swing looks. Your attack speed stays the same", 100, 25, 300, 5, Extras::pct);
        /** Whether a kind has its own numbers instead of "Everything"'s. */
        public static final BoolOption[] OWN = new BoolOption[KINDS.length];
        /** Per kind: x, y, z (hundredths of a block), size (percent), and the three turns (degrees). */
        public static final IntOption[][] POSE = new IntOption[KINDS.length][];

        static {
            for (int k = 0; k < KINDS.length; k++) {
                String id = "extra.hand" + k + ".";
                OWN[k] = new BoolOption(id + "own", "Own position", KINDS[k] + " gets its own numbers", false);
                POSE[k] = new IntOption[]{
                        new IntOption(id + "x", "Left / right", "", 0, -100, 100, 1, v -> String.valueOf(v)),
                        new IntOption(id + "y", "Down / up", "", 0, -100, 100, 1, v -> String.valueOf(v)),
                        new IntOption(id + "z", "Closer / further", "", 0, -100, 100, 1, v -> String.valueOf(v)),
                        new IntOption(id + "size", "Size", "", 100, 10, 200, 5, Extras::pct),
                        new IntOption(id + "rx", "Tilt", "", 0, -180, 180, 5, v -> v + "\u00b0"),
                        new IntOption(id + "ry", "Turn", "", 0, -180, 180, 5, v -> v + "\u00b0"),
                        new IntOption(id + "rz", "Roll", "", 0, -180, 180, 5, v -> v + "\u00b0")};
            }
        }
    }

    /** After ChatBlock. */
    public static final class Chat {
        public static final BoolOption ENABLED = new BoolOption("extra.chat", "Chat", "Off: chat works like Minecraft's own. Your settings are kept", true);
        public static final BoolOption FILTER = new BoolOption("extra.chatFilter", "Hide messages", "Chat messages with any of your words aren't shown", false);
        public static final TextOption WORDS = new TextOption("extra.chatWords", "Words", "Separated by commas", "");
        public static final BoolOption SEND_FILTER = new BoolOption("extra.sendFilter", "Stop my own messages", "A message with any of these words isn't sent", false);
        public static final TextOption SEND_WORDS = new TextOption("extra.sendWords", "Words", "Separated by commas", "");

        static {
            FILTER.under(ENABLED, false);
            SEND_FILTER.under(ENABLED, false);
            Prefs.Tweaks.STACK_CHAT.under(ENABLED, false);
            Prefs.Tweaks.CHAT_TIMESTAMPS.under(ENABLED, false);
        }
    }

    /** After Favorita. */
    public static final class Slots {
        public static final BoolOption ENABLED = new BoolOption("extra.slotLock", "Lock inventory slots", "Hold Left Alt and click a slot to lock it: its item can't be moved or dropped", false);
        public static final BoolOption SOUND = new BoolOption("extra.slotLockSound", "Sound when it's locked", "A click when a lock stopped you", true);
        public static final ColorOption COLOR = new ColorOption("extra.slotLockColor", "Lock colour", "The mark on locked slots", ColorOption.ACCENT, false);
        /** The locked slots of your inventory, by number. */
        public static final TextOption LOCKED = new TextOption("extra.slotsLocked", "", "", "");
    }

    /** After OofMod. */
    public static final class Cues {
        public static final String[] SOUNDS = {"Off", "XP orb", "Pling", "Chime", "Bell", "Hat", "Snare", "Bass", "Click", "Your file"};
        public static final BoolOption ENABLED = new BoolOption("extra.cues", "Kill, death and win sounds", "Plays a sound when a fight is decided", false);
        public static final ChoiceOption KILL = new ChoiceOption("extra.cueKill", "Kill", "config/vantage/sounds/kill.ogg or kill.wav for your own", 4, SOUNDS);
        public static final ChoiceOption DEATH = new ChoiceOption("extra.cueDeath", "Death", "config/vantage/sounds/death.ogg or death.wav for your own", 7, SOUNDS);
        public static final IntOption VOLUME = new IntOption("extra.cueVolume", "Your files' volume", "How loud your own files play", 80, 5, 100, 5, Extras::pct);
    }

    /** After StreamHider. */
    public static final class Stream {
        public static final BoolOption ENABLED = new BoolOption("extra.stream", "Stream mode", "Hides private things on your screen while you record or stream", false);
        public static final BoolOption OWN = new BoolOption("extra.streamOwn", "Hide my name", "Your name shows as You", true);
        public static final BoolOption OTHERS = new BoolOption("extra.streamOthers", "Hide other names", "Other players show as Player 1, Player 2 and so on", false);
        public static final BoolOption ADDRESSES = new BoolOption("extra.streamAddresses", "Hide server addresses", "IP addresses and server addresses are blanked", true);
        public static final BoolOption COORDS = new BoolOption("extra.streamCoords", "Hide coordinates", "The coordinates on the F3 screen and Overglow's HUD are blanked", true);
    }

    /** After Screencapper. */
    public static final class Shots {
        public static final BoolOption BUTTONS = new BoolOption("extra.shotButtons", "Buttons after a screenshot", "Copy, open the folder or delete it straight from chat", true);
        public static final BoolOption COPY = new BoolOption("extra.shotCopy", "Copy every screenshot", "Puts each screenshot on your clipboard, ready to paste", false);
        public static final BoolOption SOUND = new BoolOption("extra.shotSound", "Shutter sound", "A click when you take one", false);
    }

    /** After Confirm Disconnect. */
    public static final class Quit {
        public static final BoolOption CONFIRM = new BoolOption("extra.confirmQuit", "Ask before disconnecting", "The Disconnect button asks first", false);
    }
}
