package vantix.perf;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** Minecraft's own video settings that cost the most frames, so the Performance page can change them (1.3.14). */
public final class GameSettings {
    private GameSettings() {}

    /** One of the game's settings: its name, its value as text, and a step forward (1) or back (-1). */
    public record Row(String name, Supplier<String> value, IntConsumer step) {}

    private static Options o() { return Minecraft.getInstance().options; }

    /** Max frame rate and VSync. */
    public static List<Row> frameRows() {
        return List.of(
                number("Max frame rate", o().framerateLimit(), new int[]{30, 60, 90, 120, 144, 160, 180, 200, 240, 360, 500, FrameTop.NONE}, v -> v >= FrameTop.NONE ? "Unlimited" : v + " FPS"),
                toggle("VSync", o().enableVsync()));
    }

    public static List<Row> rows() {
        return List.of(
                number("Render distance", o().renderDistance(), new int[]{2, 3, 4, 5, 6, 7, 8, 10, 12, 14, 16, 20, 24, 28, 32, 40, 48, 64, 80, 96}, v -> v + " chunks"),
                number("Simulation distance", o().simulationDistance(), new int[]{5, 6, 7, 8, 10, 12, 16, 20, 24, 32}, v -> v + " chunks"),
                new Row("Entity distance", () -> Math.round(o().entityDistanceScaling().get() * 100) + "%", d ->
                        put(o().entityDistanceScaling(), Math.max(0.5, Math.min(5.0, Math.round(o().entityDistanceScaling().get() * 4 + d) / 4.0)))),
                choice("Particles", o().particles(), ParticleStatus.values(), "All", "Fewer", "Fewest"),
                choice("Clouds", o().cloudStatus(), CloudStatus.values(), "Off", "Fast", "Fancy"),
                toggle("Entity shadows", o().entityShadows()),
                number("Biome blend", o().biomeBlendRadius(), new int[]{0, 1, 2, 3, 4, 5, 6, 7}, v -> v == 0 ? "Off" : (v * 2 + 1) + "x" + (v * 2 + 1)));
    }

    private static Row toggle(String name, OptionInstance<Boolean> s) {
        return new Row(name, () -> s.get() ? "On" : "Off", d -> put(s, !s.get()));
    }

    /** Steps through the values given; one between them goes to the nearest in that direction. Stops at the ends. */
    private static Row number(String name, OptionInstance<Integer> s, int[] steps, java.util.function.IntFunction<String> text) {
        return new Row(name, () -> text.apply(s.get()), d -> put(s, next(steps, s.get(), d)));
    }

    static int next(int[] steps, int now, int dir) {
        if (dir > 0) {
            for (int v : steps) if (v > now) return v;
            return now;
        }
        for (int i = steps.length - 1; i >= 0; i--) if (steps[i] < now) return steps[i];
        return now;
    }

    private static <E extends Enum<E>> Row choice(String name, OptionInstance<E> s, E[] all, String... names) {
        return new Row(name, () -> names[Math.min(names.length - 1, s.get().ordinal())], d -> put(s, all[Math.floorMod(s.get().ordinal() + d, all.length)]));
    }

    private static <T> void put(OptionInstance<T> s, T v) {
        if (s.get().equals(v)) return;
        s.set(v);
        o().save();
    }
}
