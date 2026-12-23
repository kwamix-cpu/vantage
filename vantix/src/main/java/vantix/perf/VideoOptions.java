package vantix.perf;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.debug.DebugOptionsScreen;
import vantix.compat.Mc;
import vantix.config.Looks;
import vantix.config.Prefs;
import vantix.input.VulkanSetup;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Every video setting Vantix has, sorted by what it does. The game's own come from
 * {@link GameOption}, or from Sodium when that's there; a change counts straight away.
 */
public final class VideoOptions {
    private VideoOptions() {}

    /** The chips of the Vantix page that these settings are on. */
    public enum Part { GENERAL, QUALITY, DETAILS, PERFORMANCE }

    /** Settings that belong together, under a title of their own. */
    public record Section(Part part, String title, List<Setting> settings) {}

    /** One setting. What it can do depends on its kind. */
    public sealed interface Setting permits Toggle, Choice, Number, Link, Saved {
        String name();

        /** What it does, in the game's language. */
        default String about() { return ""; }
    }

    public record Toggle(String name, String about, BooleanSupplier value, Consumer<Boolean> change) implements Setting {
        public boolean on() { return value.getAsBoolean(); }

        public void set(boolean on) { change.accept(on); }
    }

    /** Stepped through its values. */
    public record Choice(String name, String about, Supplier<String> value, IntConsumer move) implements Setting {
        public String text() { return value.get(); }

        public void step(int by) { move.accept(by); }
    }

    /**
     * On a bar.
     *
     * @param along how far along it is, 0 to 1
     * @param look shows the value without using it yet: some rebuild the world, so that waits until you let go
     */
    public record Number(String name, String about, DoubleSupplier along, Supplier<String> value, DoubleConsumer look, Runnable done) implements Setting {
        public String text() { return value.get(); }

        public float share() { return (float) along.getAsDouble(); }

        public void show(double share) { look.accept(share); }

        public void use() { done.run(); }
    }

    /** Opens a screen, such as a shader mod's list of packs. */
    public record Link(String name, Consumer<Screen> open) implements Setting {}

    /** One that's saved with Vantix's other settings. */
    public record Saved(vantix.config.Option<?> option) implements Setting {
        @Override public String name() { return option.label; }

        @Override public String about() { return option.description; }
    }

    /** Reads the settings again, as opening the video settings does. */
    public static void refresh() { if (SODIUM) SodiumOptions.refresh(); }

    private static final boolean SODIUM = FabricLoader.getInstance().isModLoaded("sodium");

    record Place(Part part, String title) {}

    /** The ones that are Vantix's own, under the title of the section they're in. */
    private static void own(Map<Place, List<Setting>> out) {
        saved(out, Part.GENERAL, "Screen", Looks.Screen.ADAPTIVE);
        if (VulkanSetup.recordable()) saved(out, Part.GENERAL, "Screen", Prefs.Video.RECORDABLE);
        if (MAC) saved(out, Part.GENERAL, "Screen", Looks.Screen.MAC_HALF);
        saved(out, Part.GENERAL, "On screen", Looks.Screen.FPS, Looks.Screen.FPS_MORE, Looks.Screen.COORDS, Looks.Screen.CORNER, Looks.Screen.TEXT,
                Looks.Screen.WIDE, Looks.Screen.WIDE_STRENGTH, Looks.Screen.QUICK_SNEAK, Looks.Screen.NO_EFFECTS, Looks.Screen.STEADY_F3, Looks.Screen.F3_TICKS, Looks.Screen.QUIET_LOAD);
        add(out, new Place(Part.GENERAL, "On screen"), new Link("Lines of the F3 screen", s -> Mc.setScreen(new DebugOptionsScreen())));
        saved(out, Part.GENERAL, "Pop-ups", Looks.Screen.TOASTS, Looks.Screen.ADVANCEMENTS, Looks.Screen.RECIPES, Looks.Screen.SYSTEM, Looks.Screen.TUTORIAL);
        saved(out, Part.QUALITY, "Connected textures", Prefs.World.CONNECTED, Prefs.World.OWN_TILES, Prefs.World.PANES, Prefs.World.GLOWING);
        saved(out, Part.QUALITY, "Lighting", Prefs.World.BLOCK_SHADOWS, Prefs.World.PATHS_ONLY, Prefs.World.EXACT_PATHS);
        // Sodium draws the world with shaders of its own, which this can't reach
        if (!SODIUM) saved(out, Part.QUALITY, "Lighting", Looks.Things.HELD_LIGHT);
        saved(out, Part.DETAILS, "Animations", Looks.Moving.ALL, Looks.Moving.WATER, Looks.Moving.LAVA, Looks.Moving.FIRE, Looks.Moving.PORTAL, Looks.Moving.SCULK, Looks.Moving.BLOCKS);
        saved(out, Part.DETAILS, "Sky and weather", Looks.Sky.SKY, Looks.Sky.SUN, Looks.Sky.MOON, Looks.Sky.STARS, Looks.Sky.WEATHER, Looks.Sky.BIOME_COLORS,
                Looks.Sky.SKY_COLORS, Looks.Sky.CLOUD_HEIGHT_ON, Looks.Sky.CLOUD_HEIGHT);
        saved(out, Part.DETAILS, "Fog", Looks.Fog.ALL.options().toArray(vantix.config.Option<?>[]::new));
        if (!SODIUM) saved(out, Part.DETAILS, "Fog", Looks.Fog.SMOOTH);
        saved(out, Part.DETAILS, "Fog", Looks.Fog.BY_PLACE);
        if (Looks.Fog.BY_PLACE.on()) Looks.Fog.PLACES.values().forEach(f -> saved(out, Part.DETAILS, "Fog for each dimension", f.options().toArray(vantix.config.Option<?>[]::new)));
        saved(out, Part.DETAILS, "Fog that hides things", Looks.Fog.BLINDING_ON);
        if (Looks.Fog.BLINDING_ON.on()) saved(out, Part.DETAILS, "Fog that hides things", Looks.Fog.BLINDNESS, Looks.Fog.DARKNESS, Looks.Fog.LAVA, Looks.Fog.SNOW, Looks.Fog.WATER);
        saved(out, Part.DETAILS, "Objects", Looks.Things.FRAMES, Looks.Things.STANDS, Looks.Things.PAINTINGS, Looks.Things.PISTONS, Looks.Things.BEAMS, Looks.Things.SHORT_BEAMS,
                Looks.Things.BOOKS, Looks.Things.FRAME_NAMES, Looks.Things.PLAYER_NAMES, Looks.Things.LIGHT);
        saved(out, Part.DETAILS, "Particles", Looks.Particles.ALL, Looks.Particles.RAIN, Looks.Particles.BREAK, Looks.Particles.BREAKING);
        saved(out, Part.DETAILS, "Kinds of particles", Looks.Particles.KINDS.values().toArray(vantix.config.Option<?>[]::new));
    }

    private static final boolean MAC = System.getProperty("os.name", "").startsWith("Mac");

    private static void saved(Map<Place, List<Setting>> out, Part part, String title, vantix.config.Option<?>... options) {
        for (vantix.config.Option<?> o : options) add(out, new Place(part, title), new Saved(o));
    }

    /** The sections in order. A mod of your own that adds video settings gets a section with its name. */
    public static List<Section> sections() {
        Map<Place, List<Setting>> out = new LinkedHashMap<>();
        if (SODIUM) SodiumOptions.add(out);
        else GameOption.add(out);
        own(out);
        List<Section> sections = new ArrayList<>();
        out.forEach((place, settings) -> sections.add(new Section(place.part, place.title, settings)));
        return sections;
    }

    static void add(Map<Place, List<Setting>> out, Place place, Setting s) { out.computeIfAbsent(place, p -> new ArrayList<>()).add(s); }
}
