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

import java.util.List;
import java.util.Map;

/** The video settings as they are when Sodium is there: it has all of the game's and its own, and other mods add to them. */
final class SodiumOptions {
    private SodiumOptions() {}

    static void refresh() {
        ConfigManager.CONFIG.resetAllOptionsFromBindings();
        ConfigManager.CONFIG.invalidateGlobalRebuildDependents();
    }

    private static void apply() { ConfigManager.CONFIG.applyAllOptions(); }

    private static String about(Option o) {
        var text = o.getTooltip();
        return text == null ? "" : text.getString();
    }

    private static VideoOptions.Setting toggle(String name, BooleanOption o) {
        return new VideoOptions.Toggle(name, about(o), o::getValidatedValue, on -> {
            o.modifyValue(on);
            apply();
        });
    }

    private static <E extends Enum<E>> VideoOptions.Setting choice(String name, EnumOption<E> o) {
        return new VideoOptions.Choice(name, about(o), () -> o.getElementName(o.getValidatedValue()).getString(), by -> {
            E[] all = o.getEnumClass().getEnumConstants();
            int at = o.getValidatedValue().ordinal();
            for (int i = 1; i <= all.length; i++) {
                E next = all[Math.floorMod(at + by * i, all.length)];
                if (!o.isValueAllowed(next)) continue;
                o.modifyValue(next);
                apply();
                return;
            }
        });
    }

    private static VideoOptions.Setting number(String name, IntegerOption o) {
        return new VideoOptions.Number(name, about(o), () -> {
            var range = o.getSteppedValidator();
            return range.max() == range.min() ? 0 : (o.getValidatedValue() - range.min()) / (double) (range.max() - range.min());
        }, () -> o.formatValue(o.getValidatedValue()).getString(), share -> {
            var range = o.getSteppedValidator();
            int steps = (int) Math.round(share * (range.max() - range.min()) / range.step());
            o.modifyValue(Math.min(range.max(), range.min() + steps * range.step()));
        }, SodiumOptions::apply);
    }

    /** Where settings go: by the id they're registered under, the number of their page there, and for some the group on it. */
    private static final Map<String, VideoOptions.Place> PLACES = Map.ofEntries(
            Map.entry("sodium/0", new VideoOptions.Place(VideoOptions.Part.GENERAL, "Screen")),
            Map.entry("sodium/1", new VideoOptions.Place(VideoOptions.Part.QUALITY, "Graphics")),
            Map.entry("sodium/2", new VideoOptions.Place(VideoOptions.Part.PERFORMANCE, "Terrain")),
            Map.entry("sodium/3", new VideoOptions.Place(VideoOptions.Part.PERFORMANCE, "Graphics card")));

    static void add(Map<VideoOptions.Place, List<VideoOptions.Setting>> out) {
        for (ModOptions mod : ConfigManager.CONFIG.getModOptions()) {
            int number = 0;
            for (Page page : mod.pages()) {
                String key = mod.configId() + "/" + number++;
                VideoOptions.Place place = PLACES.getOrDefault(key, new VideoOptions.Place(VideoOptions.Part.GENERAL, mod.name()));
                if (page instanceof ExternalPage external)
                    VideoOptions.add(out, place, new VideoOptions.Link(page.name().getString(), external.currentScreenConsumer()));
                int g = 0;
                for (OptionGroup group : page.groups()) {
                    VideoOptions.Place here = PLACES.getOrDefault(key + "/" + g++, place);
                    for (Option o : group.options()) {
                        if (Fullscreen.pointless(o.getName())) continue;
                        if (Fullscreen.replaces(o.getName())) {
                            VideoOptions.add(out, here, Fullscreen.setting());
                            VideoOptions.add(out, here, Fullscreen.pause());
                            continue;
                        }
                        String name = o.getName().getString();
                        // off means that it does nothing here, or not until another setting is on
                        if (!o.isEnabled()) continue;
                        if (o instanceof BooleanOption b) VideoOptions.add(out, here, toggle(name, b));
                        else if (o instanceof EnumOption<?> e) VideoOptions.add(out, here, choice(name, e));
                        else if (o instanceof IntegerOption i) VideoOptions.add(out, here, number(name, i));
                        else if (o instanceof ExternalButtonOption x) VideoOptions.add(out, here, new VideoOptions.Link(name, x.getCurrentScreenConsumer()));
                    }
                }
            }
        }
    }
}
