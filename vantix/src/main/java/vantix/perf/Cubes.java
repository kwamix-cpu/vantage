package vantix.perf;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;
import vantix.compat.Mc;
import vantix.mixin.with.cwb.OptionValueAccessor;

import java.nio.file.Files;

/**
 * Cubes Without Borders keeps the fullscreen setting for itself. The first time it takes over the game's one, and the
 * game's file always has what you picked, so nothing is lost when you take that mod out.
 */
public final class Cubes {
    /** The window only goes full once the game has loaded, and until then the game's setting says it isn't meant to. */
    private static @Nullable Boolean meant;
    private static boolean off;

    private Cubes() {}

    private static Object config() throws ReflectiveOperationException { return Class.forName("dev.kirant.cwb.CWB").getField("CONFIG").get(null); }

    private static String mode(Object from, String name) throws ReflectiveOperationException { return ((Enum<?>) from.getClass().getMethod(name).invoke(from)).name(); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void mode(Object config, String name, String mode) throws ReflectiveOperationException {
        Class kind = Class.forName("dev.kirant.cwb.FullscreenMode");
        config.getClass().getMethod(name, kind).invoke(config, Enum.valueOf(kind, mode));
    }

    /** The game has read its settings. */
    public static void start(Options options) {
        try {
            Object config = config();
            if (!Files.exists(FabricLoader.getInstance().getConfigDir().resolve("cwb.json"))) {
                OptionInstance<Boolean> exclusive = Mc.exclusive(options);
                String full = exclusive != null && exclusive.get() ? "EXCLUSIVE" : "BORDERLESS";
                mode(config, "setPreferredFullscreenMode", full);
                mode(config, "setFullscreenMode", options.fullscreen().get() ? full : "OFF");
            }
            meant = !mode(config, "getFullscreenMode").equals("OFF");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    public static void loaded() { meant = null; }

    /** Saves the game's settings with what's really picked. */
    public static void save(Options options, Runnable game) {
        if (off) {
            game.run();
            return;
        }
        OptionInstance<Boolean> full = options.fullscreen(), exclusive = Mc.exclusive(options);
        Object wasFull = full.get(), wasExclusive = exclusive == null ? null : exclusive.get();
        try {
            if (meant != null) value(full, meant);
            if (exclusive != null) value(exclusive, exclusiveNow());
            game.run();
        } finally {
            value(full, wasFull);
            if (exclusive != null) value(exclusive, wasExclusive);
        }
    }

    private static boolean exclusiveNow() {
        try {
            Object window = Minecraft.getInstance() == null ? null : Minecraft.getInstance().getWindow();
            if (window != null) {
                String now = ((Enum<?>) Class.forName("dev.kirant.cwb.FullscreenManager").getMethod("getFullscreenMode").invoke(window)).name();
                if (!now.equals("OFF")) return now.equals("EXCLUSIVE");
            }
            return mode(config(), "getPreferredFullscreenMode").equals("EXCLUSIVE");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    /** Without what else happens when it's set. */
    private static void value(OptionInstance<Boolean> option, Object value) { ((OptionValueAccessor) (Object) option).vantix$value(value); }

    private static void fail(Throwable e) {
        off = true;
        meant = null;
        LoggerFactory.getLogger("Vantix").warn("Couldn't share the fullscreen setting with Cubes Without Borders", e);
    }
}
