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
    }

    private static String pct(int v) { return v + "%"; }

    private static String off(int v) { return v == 0 ? "Hidden" : v + "%"; }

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
    }

    /** After Render Tweaks. */
    public static final class World {
        public static final BoolOption LIGHTNING = new BoolOption("extra.hideLightning", "Hide lightning bolts", "Lightning isn't drawn", false);
        public static final BoolOption FOLIAGE = new BoolOption("extra.hideFoliage", "Hide grass and ferns", "Short and tall grass, ferns and dead bushes aren't drawn", false);
        public static final ChoiceOption BOBBER = new ChoiceOption("extra.bobber", "Fishing bobbers", "Which bobbers are drawn", 0, "Shown", "Not when stuck on you", "Hidden");
        public static final ColorOption LINE = new ColorOption("extra.fishingLine", "Fishing line", "The colour of fishing lines", 0xFF000000, false);
        public static final BoolOption BORDER = new BoolOption("extra.hideBorder", "Hide the world border", "The border isn't drawn. It still stops you", false);
        public static final BoolOption BORDER_COLORED = new BoolOption("extra.borderColored", "Your own border colour", "Use the colour below for the world border", false);
        public static final ColorOption BORDER_COLOR = new ColorOption("extra.borderColor", "Border colour", "The colour of the world border", 0xFF20A0FF, false);
    }

    /** After Shake Tweaks. */
    public static final class Shake {
        public static final BoolOption WORLD_BOB = new BoolOption("extra.noWorldBob", "Steady view", "The world doesn't bob when you walk", false);
        public static final BoolOption HAND_BOB = new BoolOption("extra.noHandBob", "Steady hand", "Your hand doesn't bob when you walk", false);
        public static final BoolOption WORLD_HURT = new BoolOption("extra.noWorldHurt", "No view shake when hit", "The world doesn't tilt when you take damage", false);
        public static final BoolOption HAND_HURT = new BoolOption("extra.noHandHurt", "No hand shake when hit", "Your hand doesn't tilt when you take damage", false);
        public static final BoolOption SWAY = new BoolOption("extra.noSway", "No hand sway", "Your hand doesn't trail behind when you look around", false);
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
        public static final BoolOption FILTER = new BoolOption("extra.chatFilter", "Hide messages", "Chat messages with any of your words aren't shown", false);
        public static final TextOption WORDS = new TextOption("extra.chatWords", "Words", "Separated by commas", "");
        public static final BoolOption SEND_FILTER = new BoolOption("extra.sendFilter", "Stop my own messages", "A message with any of these words isn't sent", false);
        public static final TextOption SEND_WORDS = new TextOption("extra.sendWords", "Words", "Separated by commas", "");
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
        public static final BoolOption COORDS = new BoolOption("extra.streamCoords", "Hide coordinates", "The coordinates on the F3 screen and Vantage's HUD are blanked", true);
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
