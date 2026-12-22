package vantix.perf;

import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;

import vantix.compat.Resolutions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The game's own video settings, with the game's names and words. */
final class GameOption {
    private GameOption() {}

    private static Options o() { return Minecraft.getInstance().options; }

    static void add(Map<VideoOptions.Place, List<VideoOptions.Setting>> out) {
        Options o = o();
        Set<OptionInstance<?>> done = Collections.newSetFromMap(new IdentityHashMap<>());
        if (!Fullscreen.HANDLED_ELSEWHERE) {
            for (OptionInstance<?> x : VideoSettingsScreen.displayOptions(o)) if (Fullscreen.replaces(x.caption)) done.add(x);
        }
        var screen = new VideoOptions.Place(VideoOptions.Part.GENERAL, "Screen");
        some(out, screen, done, o.renderDistance(), o.simulationDistance(), o.gamma(), o.guiScale());
        if (!Fullscreen.HANDLED_ELSEWHERE) VideoOptions.add(out, screen, Fullscreen.setting());
        if (Fullscreen.resolutionCounts()) VideoOptions.add(out, screen, resolution());
        VideoOptions.add(out, screen, Fullscreen.pause());
        some(out, screen, done, o.enableVsync(), o.framerateLimit(), o.inactivityFpsLimit(), o.bobView(), o.attackIndicator(), o.showAutosaveIndicator());
        var graphics = new VideoOptions.Place(VideoOptions.Part.QUALITY, "Graphics");
        some(out, graphics, done, o.graphicsPreset(), o.cloudStatus(), o.cloudRange(), o.weatherRadius(), o.cutoutLeaves(), o.particles(), o.ambientOcclusion(),
                o.biomeBlendRadius(), o.entityDistanceScaling(), o.entityShadows(), o.vignette(), o.chunkSectionFadeInTime(), o.mipmapLevels(), o.textureFiltering());
        if (o.textureFiltering().get() == TextureFilteringMethod.ANISOTROPIC) some(out, graphics, done, o.maxAnisotropyBit());
        done.add(o.maxAnisotropyBit());
        some(out, graphics, done, o.improvedTransparency(), o.menuBackgroundBlurriness());
        some(out, new VideoOptions.Place(VideoOptions.Part.PERFORMANCE, "Terrain"), done, o.prioritizeChunkUpdates());
        // what this version or another mod has on top of those
        some(out, screen, done, VideoSettingsScreen.displayOptions(o));
        some(out, graphics, done, VideoSettingsScreen.qualityOptions(o));
        some(out, screen, done, VideoSettingsScreen.preferenceOptions(o));
    }

    private static void some(Map<VideoOptions.Place, List<VideoOptions.Setting>> out, VideoOptions.Place place, Set<OptionInstance<?>> done, OptionInstance<?>... all) {
        for (OptionInstance<?> x : all) if (done.add(x)) VideoOptions.add(out, place, of(x));
    }

    private static <T> VideoOptions.Setting of(OptionInstance<T> x) {
        String name = x.caption.getString();
        var values = x.values();
        boolean steps = values instanceof OptionInstance.CycleableValueSet<T> && !(values instanceof OptionInstance.SliderableOrCyclableValueSet<T> both && !both.createCycleButton());
        if (x.get() instanceof Boolean) {
            @SuppressWarnings("unchecked") var b = (OptionInstance<Boolean>) x;
            return new VideoOptions.Toggle(name, about(x), b::get, on -> put(b, on));
        }
        if (steps) return new VideoOptions.Choice(name, about(x), () -> text(x, x.get()), by -> {
            List<T> all = ((OptionInstance.CycleableValueSet<T>) values).valueListSupplier().getSelectedList();
            put(x, all.get(Math.floorMod(all.indexOf(x.get()) + by, all.size())));
        });
        if (values instanceof OptionInstance.SliderableValueSet<T> bar) {
            var held = new ArrayList<T>(List.of(x.get()));
            return new VideoOptions.Number(name, about(x), () -> bar.toSliderValue(held.get(0)), () -> text(x, held.get(0)),
                    share -> held.set(0, bar.fromSliderValue(Math.clamp(share, 0, 1))), () -> put(x, held.get(0)));
        }
        return new VideoOptions.Choice(name, about(x), () -> text(x, x.get()), by -> {});
    }

    private static <T> String about(OptionInstance<T> x) {
        var tip = x.tooltip.apply(x.get());
        return tip == null ? "" : tip.message.getString();
    }

    /** The game writes the name in front of values on a bar, but here it's already next to them. */
    private static <T> String text(OptionInstance<T> x, T value) {
        String all = x.toString.apply(value).getString();
        int colon = all.indexOf(": ");
        if (colon < 0) colon = all.indexOf('\uFF1A');
        return colon < 0 ? all : all.substring(colon + 1).strip();
    }

    /** What the textures have to be made again for. */
    private static List<Object> textures() { return Arrays.asList(o().mipmapLevels().get(), o().textureFiltering().get(), o().maxAnisotropyBit().get()); }

    private static <T> void put(OptionInstance<T> x, T value) {
        if (x.get().equals(value)) return;
        var before = textures();
        x.set(value);
        o().save();
        if (before.equals(textures())) return;
        Minecraft.getInstance().updateMaxMipLevel(o().mipmapLevels().get());
        Minecraft.getInstance().delayTextureReload();
    }

    /** Which of the screen's resolutions exclusive fullscreen uses. */
    private static VideoOptions.Setting resolution() {
        var held = new int[]{Resolutions.now()};
        int all = Resolutions.count();
        return new VideoOptions.Number("Fullscreen resolution", "What the screen is set to in exclusive fullscreen", () -> all == 0 ? 0 : (held[0] + 1) / (double) all,
                () -> held[0] < 0 ? "Current" : Resolutions.text(held[0]), share -> held[0] = (int) Math.round(share * all) - 1, () -> {
            Resolutions.use(held[0]);
            o().save();
        });
    }
}
