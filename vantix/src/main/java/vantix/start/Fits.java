package vantix.start;

import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import vantix.perf.Engine;

import java.util.List;

/** Which mods a Vulkan that isn't the game's works with. */
final class Fits {
    private Fits() {}

    /** These draw with OpenGL themselves, or are a Vulkan of their own. */
    private static final List<String> NOT = List.of("vulkanmod", "modernui", "longview", "photonics", "physicsmod", "catlean", "streamproof", "shine", "bloom", "voxy");

    /** Why it can't be used with the mods that are here, or null when it can. */
    static @Nullable String not() {
        for (String id : NOT) if (there(id)) return name(id) + (id.equals("vulkanmod") ? " is installed" : " needs OpenGL");
        if (there("distanthorizons") && version("distanthorizons").startsWith("2.")) return "Distant Horizons needs OpenGL before version 3";
        // others are made in a different way inside
        if (there("sodium") && !version("sodium").startsWith("0.8.")) return "this version of Sodium needs OpenGL";
        return null;
    }

    /** Whether it's the engine's. Only to compare ours with. */
    static boolean engine() { return Engine.there() && "engine".equals(System.getProperty("vantix.vulkan")); }

    private static boolean there(String id) { return FabricLoader.getInstance().isModLoaded(id); }

    private static String name(String id) { return FabricLoader.getInstance().getModContainer(id).orElseThrow().getMetadata().getName(); }

    private static String version(String id) { return FabricLoader.getInstance().getModContainer(id).orElseThrow().getMetadata().getVersion().getFriendlyString(); }
}
