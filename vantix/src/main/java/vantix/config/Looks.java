package vantix.config;

import net.minecraft.core.registries.BuiltInRegistries;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What the game shows and moves, each with a switch of its own (2.0.0-beta.6). Everything starts the way the game has it. */
public final class Looks {
    private Looks() {}

    static void init() { Particles.ALL.get(); Sky.SKY.get(); Fog.ALL.distance.get(); Things.FRAMES.get(); Screen.FPS.get(); Moving.ALL.get(); }

    private static BoolOption shown(String id, String label, String description) { return new BoolOption("look." + id, label, description, true); }

    private static BoolOption off(String id, String label, String description) { return new BoolOption("look." + id, label, description, false); }

    /** Textures that move. */
    public static final class Moving {
        public static final BoolOption ALL = shown("moving", "Moving textures", "Turn off to stop every one of these at once");
        public static final BoolOption WATER = shown("movingWater", "Water", "Water moves");
        public static final BoolOption LAVA = shown("movingLava", "Lava", "Lava moves");
        public static final BoolOption FIRE = shown("movingFire", "Fire", "Fire and campfires move");
        public static final BoolOption PORTAL = shown("movingPortal", "Nether portals", "Portals swirl");
        public static final BoolOption SCULK = shown("movingSculk", "Sculk", "Sculk and its sensors move");
        public static final BoolOption BLOCKS = shown("movingBlocks", "Other blocks", "Sea lanterns, magma, stonecutters and every other block that moves");
    }

    public static final class Particles {
        public static final BoolOption ALL = shown("particles", "Particles", "Turn off to hide every one of these at once");
        public static final BoolOption RAIN = shown("particlesRain", "Rain splashes", "Drops where rain hits the ground");
        public static final BoolOption BREAK = shown("particlesBreak", "Broken blocks", "The pieces when a block breaks");
        public static final BoolOption BREAKING = shown("particlesBreaking", "Blocks being broken", "The pieces while you mine");

        /** One for each kind there is, by id, once the game and its mods have added theirs. */
        public static final Map<String, BoolOption> KINDS = new LinkedHashMap<>();

        public static void find() {
            BuiltInRegistries.PARTICLE_TYPE.keySet().stream().sorted().forEach(id -> {
                BoolOption o = shown("particle." + id, words(id.getPath()), id.getNamespace().equals("minecraft") ? "" : "From " + id.getNamespace());
                KINDS.put(id.toString(), o);
                Settings.late(o);
            });
        }
    }

    static String words(String id) {
        String s = id.substring(id.lastIndexOf('/') + 1).replace('_', ' ');
        return s.isEmpty() ? id : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public static final class Sky {
        public static final BoolOption SKY = shown("sky", "Sky", "Draw the sky; without it you see the color of the fog");
        public static final BoolOption SUN = shown("sun", "Sun", "Draw the sun");
        public static final BoolOption MOON = shown("moon", "Moon", "Draw the moon");
        public static final BoolOption STARS = shown("stars", "Stars", "Draw the stars");
        public static final BoolOption WEATHER = shown("weather", "Rain and snow", "Draw falling rain and snow");
        public static final BoolOption BIOME_COLORS = shown("biomeColors", "Biome colors", "Grass, leaves and water have the color of their biome; off gives them the same color everywhere");
        public static final BoolOption SKY_COLORS = shown("skyColors", "Sky colors", "The sky has the color of the biome; off makes it the same blue everywhere");
        public static final BoolOption CLOUD_HEIGHT_ON = off("cloudHeightOn", "Own cloud height", "Put the clouds at the height below");
        public static final IntOption CLOUD_HEIGHT = new IntOption("look.cloudHeight", "Cloud height", "How high the clouds are", 192, -64, 384, 4, v -> "Y " + v);
    }

    /** Fog for one place, or for all of them. */
    public static final class Fog {
        public static final Fog ALL = new Fog("all", "");
        public static final BoolOption BY_PLACE = off("fogByPlace", "Fog for each dimension", "Use the settings of each dimension in place of the ones above");
        public static final BoolOption SMOOTH = off("fogSmooth", "Smooth fog", "Fog comes in and closes softly, without a line where it starts");
        /** Those of each dimension there is, by its id. */
        public static final Map<String, Fog> PLACES = new LinkedHashMap<>();
        static {
            for (String place : List.of("overworld", "the_nether", "the_end")) place("minecraft:" + place);
        }

        public final IntOption distance, start, clouds;
        public final ChoiceOption shape;

        private Fog(String id, String before) {
            distance = new IntOption("look.fog." + id, before + "Fog distance", "How far away the world fades into fog. All the way down is the game's own fog, all the way up is none",
                    0, 0, 33, 1, v -> v == 0 ? "Minecraft's" : v == 33 ? "No fog" : v + (v == 1 ? " chunk" : " chunks"));
            start = new IntOption("look.fogStart." + id, before + "Fog start", "How close to you the fog starts. 100% is where it would without this", 100, 0, 100, 5, v -> v + "%");
            shape = new ChoiceOption("look.fogShape." + id, before + "Fog shape", "Round measures from you in every direction, upright mostly sideways, and flat straight ahead, so it moves as you turn",
                    0, "Minecraft's", "Upright", "Round", "Flat");
            clouds = new IntOption("look.fogClouds." + id, before + "Cloud fog", "How far away the clouds have faded. 100% is the game's own", 100, 10, 400, 10, v -> v + "%");
        }

        /** The settings for a dimension; one from a mod or a server gets its own once you've been there. */
        public static Fog place(String id) {
            Fog had = PLACES.get(id);
            if (had != null) return had;
            Fog made = new Fog(id, words(id.substring(id.indexOf(':') + 1).replace("the_", "")) + ": ");
            PLACES.put(id, made);
            made.options().forEach(Settings::late);
            return made;
        }

        public List<Option<?>> options() { return List.of(distance, start, shape, clouds); }

        // Fog that's there to keep you from seeing. Only used where that's fair (vantix.look.Fogs)
        public static final BoolOption BLINDING_ON = off("fogBlindingOn", "Change fog that hides things",
                "Lets you change the fog below in your own worlds, in shared ones with cheats, and nowhere else");
        public static final IntOption BLINDNESS = blinding("Blindness"), DARKNESS = blinding("Darkness"), LAVA = blinding("Lava"),
                SNOW = blinding("Powder snow"), WATER = blinding("Water");

        private static IntOption blinding(String what) {
            return new IntOption("look.fog" + what.replace(" s", "S"), what + " fog", "How many blocks you can see. All the way down is the game's own fog, all the way up is none",
                    0, 0, 129, 1, v -> v == 0 ? "Minecraft's" : v == 129 ? "No fog" : v + (v == 1 ? " block" : " blocks"));
        }
    }

    public static final class Things {
        public static final BoolOption FRAMES = shown("frames", "Item frames", "Draw item frames and what's in them");
        public static final BoolOption STANDS = shown("stands", "Armor stands", "Draw armor stands");
        public static final BoolOption PAINTINGS = shown("paintings", "Paintings", "Draw paintings");
        public static final BoolOption PISTONS = shown("pistons", "Moving pistons", "Draw pistons and blocks while they move");
        public static final BoolOption BEAMS = shown("beams", "Beacon beams", "Draw the beams of beacons");
        public static final BoolOption SHORT_BEAMS = off("shortBeams", "Stop beams at build height", "Beacon beams end at the highest place you can build");
        public static final BoolOption BOOKS = shown("books", "Enchanting table books", "Draw the book over enchanting tables");
        public static final BoolOption FRAME_NAMES = shown("frameNames", "Names of framed items", "Show the name of a renamed item in the frame you look at");
        public static final BoolOption PLAYER_NAMES = shown("playerNames", "Names of players", "Show the names over players");
        public static final BoolOption HELD_LIGHT = off("heldLight", "Light from what you hold", "Torches, lanterns, lava buckets and other bright things light up what's around you while you hold them. Only you see it, and mobs don't care");
        public static final BoolOption LIGHT = shown("light", "Light changes", "Work out light again when blocks change. Off is faster near machines that flash, but new and broken light sources look wrong until you come back");
    }

    public static final class Screen {
        public static final BoolOption FPS = off("fps", "Show FPS", "Your frame rate in a corner");
        public static final BoolOption FPS_MORE = shown("fpsMore", "Average and lows", "Next to the frame rate: the average, and what the slowest 1% and 0.1% of frames get");
        public static final BoolOption COORDS = off("coords", "Show coordinates", "Where you are, in a corner");
        public static final ChoiceOption CORNER = new ChoiceOption("look.corner", "Corner", "Where the frame rate and coordinates go", 0, "Top left", "Top right", "Bottom left", "Bottom right");
        public static final ChoiceOption TEXT = new ChoiceOption("look.cornerText", "Corner text", "What helps you read it", 0, "Plain", "Background", "Shadow");
        public static final BoolOption TOASTS = shown("toasts", "Pop-up messages", "Turn off to hide every one of these at once");
        public static final BoolOption ADVANCEMENTS = shown("toastAdvancements", "Advancements", "Pop-ups for advancements");
        public static final BoolOption RECIPES = shown("toastRecipes", "Recipes", "Pop-ups for new recipes");
        public static final BoolOption SYSTEM = shown("toastSystem", "Game messages", "Pop-ups such as a failed resource pack");
        public static final BoolOption TUTORIAL = shown("toastTutorial", "Tutorial", "Pop-ups that teach you to play");
        public static final BoolOption WIDE = off("wide", "Wide-angle view", "Bends the picture so a high field of view doesn't stretch the sides of the screen. Not while a shader pack is on");
        public static final IntOption WIDE_STRENGTH = new IntOption("look.wideStrength", "Wide-angle strength", "How much it bends", 25, 0, 100, 5, v -> v == 0 ? "Off" : v + "%");
        public static final BoolOption QUICK_SNEAK = off("quickSneak", "Sneak at once", "The camera goes down and up at once when you sneak");
        public static final BoolOption NO_EFFECTS = off("noEffects", "No mob views", "Watching through a creeper, spider or enderman looks like it does for you");
        public static final BoolOption STEADY_F3 = shown("steadyF3", "Steady F3 screen", "The F3 text changes only as often as set below, so you can read it");
        public static final IntOption F3_TICKS = new IntOption("look.f3Ticks", "F3 changes every", "How many ticks between changes of the F3 text; 20 is a second", 1, 1, 20, 1, v -> v + (v == 1 ? " tick" : " ticks"));
        public static final BoolOption ADAPTIVE = off("adaptiveSync", "Adaptive VSync", "While VSync is on, a frame that's late shows at once in place of waiting for the next one");
        public static final BoolOption QUIET_LOAD = shown("quietLoad", "Play while packs load", "Changing resource packs shows a thin bar on top, and you can go on playing. Off brings back the full loading screen");
        public static final BoolOption MAC_HALF = off("macHalf", "Half resolution on Mac", "Draw at half the size of a Retina screen for a lot more FPS. Needs a restart");
    }
}
