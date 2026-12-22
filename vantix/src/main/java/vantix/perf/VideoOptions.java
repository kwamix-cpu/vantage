package vantix.perf;

import net.caffeinemc.mods.sodium.client.config.ConfigManager;
import net.caffeinemc.mods.sodium.client.config.structure.BooleanOption;
import net.caffeinemc.mods.sodium.client.config.structure.EnumOption;
import net.caffeinemc.mods.sodium.client.config.structure.ExternalButtonOption;
import net.caffeinemc.mods.sodium.client.config.structure.ExternalPage;
import net.caffeinemc.mods.sodium.client.config.structure.IntegerOption;
import net.caffeinemc.mods.sodium.client.config.structure.ModOptions;
import net.caffeinemc.mods.sodium.client.config.structure.Option;
import net.caffeinemc.mods.sodium.client.config.structure.OptionGroup;
import net.caffeinemc.mods.sodium.client.config.structure.Page;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.debug.DebugOptionsScreen;

import vantix.compat.Mc;
import vantix.config.Looks;
import vantix.config.Prefs;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Every video setting Vantix has, sorted by what it does. They're registered in Sodium's settings, which this
 * reads and changes; a change counts straight away.
 */
public final class VideoOptions {
    private VideoOptions() {}

    /** The chips of the Vantix page that these settings are on. */
    public enum Part { GENERAL, QUALITY, DETAILS, PERFORMANCE }

    /** Settings that belong together, under a title of their own. */
    public record Section(Part part, String title, List<Setting> settings) {}

    /** One setting. What it can do depends on its kind. */
    public sealed interface Setting permits Toggle, Choice, Number, Link, Own, Saved {
        String name();

        /** What it does, in the game's language. */
        default String about() { return ""; }
    }

    private static String about(Option o) {
        var text = o.getTooltip();
        return text == null ? "" : text.getString();
    }

    public record Toggle(String name, BooleanOption option) implements Setting {
        @Override public String about() { return VideoOptions.about(option); }

        public boolean on() { return option.getValidatedValue(); }

        public void set(boolean on) {
            option.modifyValue(on);
            apply();
        }
    }

    public record Choice(String name, EnumOption<?> option) implements Setting {
        @Override public String about() { return VideoOptions.about(option); }

        public String text() { return text(option); }

        private static <E extends Enum<E>> String text(EnumOption<E> o) { return o.getElementName(o.getValidatedValue()).getString(); }

        public void step(int by) { step(option, by); }

        private static <E extends Enum<E>> void step(EnumOption<E> o, int by) {
            E[] all = o.getEnumClass().getEnumConstants();
            int at = o.getValidatedValue().ordinal();
            for (int i = 1; i <= all.length; i++) {
                E next = all[Math.floorMod(at + by * i, all.length)];
                if (!o.isValueAllowed(next)) continue;
                o.modifyValue(next);
                apply();
                return;
            }
        }
    }

    public record Number(String name, IntegerOption option) implements Setting {
        @Override public String about() { return VideoOptions.about(option); }

        public int value() { return option.getValidatedValue(); }

        public int min() { return option.getSteppedValidator().min(); }

        public int max() { return option.getSteppedValidator().max(); }

        public String text() { return option.formatValue(value()).getString(); }

        /** How far along it is, 0 to 1. */
        public float share() { return max() == min() ? 0 : (value() - min()) / (float) (max() - min()); }

        /** Shows the value without using it yet: some rebuild the world, so that waits until you let go. */
        public void show(double share) {
            var range = option.getSteppedValidator();
            int steps = (int) Math.round(share * (range.max() - range.min()) / range.step());
            option.modifyValue(Math.min(range.max(), range.min() + steps * range.step()));
        }

        public void use() { apply(); }
    }

    /** Opens a screen, such as a shader mod's list of packs. */
    public record Link(String name, Consumer<Screen> open) implements Setting {}

    /** One of Vantix's own, stepped through its values. */
    public record Own(String name, String about, java.util.function.Supplier<String> text, java.util.function.IntConsumer step) implements Setting {}

    /** One that's saved with Vantix's other settings. */
    public record Saved(vantix.config.Option<?> option) implements Setting {
        @Override public String name() { return option.label; }

        @Override public String about() { return option.description; }
    }

    public static boolean there() { return FabricLoader.getInstance().isModLoaded("sodium"); }

    /** Reads the settings again, as opening the video settings does. */
    public static void refresh() {
        ConfigManager.CONFIG.resetAllOptionsFromBindings();
        ConfigManager.CONFIG.invalidateGlobalRebuildDependents();
    }

    private static void apply() { ConfigManager.CONFIG.applyAllOptions(); }

    private record Place(Part part, String title) {}

    /** Where settings go: by the id they're registered under, the number of their page there, and for some the group on it. */
    private static final Map<String, Place> PLACES = Map.ofEntries(
            Map.entry("sodium/0", new Place(Part.GENERAL, "Screen")),
            Map.entry("sodium/1", new Place(Part.QUALITY, "Graphics")),
            Map.entry("sodium/2", new Place(Part.PERFORMANCE, "Terrain")),
            Map.entry("sodium/3", new Place(Part.PERFORMANCE, "Graphics card")));

    /** The ones that are Vantix's own, under the title of the section they're in. */
    private static void own(Map<Place, List<Setting>> out) {
        saved(out, Part.GENERAL, "Screen", Looks.Screen.ADAPTIVE);
        if (MAC) saved(out, Part.GENERAL, "Screen", Looks.Screen.MAC_HALF);
        saved(out, Part.GENERAL, "On screen", Looks.Screen.FPS, Looks.Screen.FPS_MORE, Looks.Screen.COORDS, Looks.Screen.CORNER, Looks.Screen.TEXT,
                Looks.Screen.WIDE, Looks.Screen.WIDE_STRENGTH, Looks.Screen.QUICK_SNEAK, Looks.Screen.NO_EFFECTS, Looks.Screen.STEADY_F3, Looks.Screen.F3_TICKS);
        add(out, new Place(Part.GENERAL, "On screen"), new Link("Lines of the F3 screen", s -> Mc.setScreen(new DebugOptionsScreen())));
        saved(out, Part.GENERAL, "Pop-ups", Looks.Screen.TOASTS, Looks.Screen.ADVANCEMENTS, Looks.Screen.RECIPES, Looks.Screen.SYSTEM, Looks.Screen.TUTORIAL);
        saved(out, Part.QUALITY, "Connected textures", Prefs.World.CONNECTED, Prefs.World.OWN_TILES, Prefs.World.PANES, Prefs.World.GLOWING);
        saved(out, Part.QUALITY, "Lighting", Prefs.World.BLOCK_SHADOWS, Prefs.World.PATHS_ONLY, Prefs.World.EXACT_PATHS);
        saved(out, Part.DETAILS, "Animations", Looks.Moving.ALL, Looks.Moving.WATER, Looks.Moving.LAVA, Looks.Moving.FIRE, Looks.Moving.PORTAL, Looks.Moving.SCULK, Looks.Moving.BLOCKS);
        saved(out, Part.DETAILS, "Sky and weather", Looks.Sky.SKY, Looks.Sky.SUN, Looks.Sky.MOON, Looks.Sky.STARS, Looks.Sky.WEATHER, Looks.Sky.BIOME_COLORS,
                Looks.Sky.SKY_COLORS, Looks.Sky.CLOUD_HEIGHT_ON, Looks.Sky.CLOUD_HEIGHT);
        saved(out, Part.DETAILS, "Fog", Looks.Fog.ALL.options().toArray(vantix.config.Option<?>[]::new));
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
        for (ModOptions mod : ConfigManager.CONFIG.getModOptions()) {
            int number = 0;
            for (Page page : mod.pages()) {
                String key = mod.configId() + "/" + number++;
                Place place = PLACES.getOrDefault(key, new Place(Part.GENERAL, mod.name()));
                if (page instanceof ExternalPage external)
                    add(out, place, new Link(page.name().getString(), external.currentScreenConsumer()));
                int g = 0;
                for (OptionGroup group : page.groups()) {
                    Place here = PLACES.getOrDefault(key + "/" + g++, place);
                    for (Option o : group.options()) {
                        if (Fullscreen.pointless(o.getName())) continue;
                        if (Fullscreen.replaces(o.getName())) {
                            add(out, here, Fullscreen.setting());
                            add(out, here, Fullscreen.pause());
                            continue;
                        }
                        String name = o.getName().getString();
                        // off means that it does nothing here, or not until another setting is on
                        if (!o.isEnabled()) continue;
                        if (o instanceof BooleanOption b) add(out, here, new Toggle(name, b));
                        else if (o instanceof EnumOption<?> e) add(out, here, new Choice(name, e));
                        else if (o instanceof IntegerOption i) add(out, here, new Number(name, i));
                        else if (o instanceof ExternalButtonOption x) add(out, here, new Link(name, x.getCurrentScreenConsumer()));
                    }
                }
            }
        }
        own(out);
        List<Section> sections = new ArrayList<>();
        out.forEach((place, settings) -> sections.add(new Section(place.part, place.title, settings)));
        return sections;
    }

    private static void add(Map<Place, List<Setting>> out, Place place, Setting s) { out.computeIfAbsent(place, p -> new ArrayList<>()).add(s); }
}
