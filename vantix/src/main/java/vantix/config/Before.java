package vantix.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.util.HashMap;
import java.util.Map;

/**
 * Settings that belonged to a mod packed in Vantix until Vantix did the same itself. The first time, they keep the value
 * they had in that mod's file.
 */
final class Before {
    private Before() {}

    private static final String PATHS = "sodium-shadowy-path-blocks-options.json";

    /** Vantix's option, the file it was in, and its names there from the outside in. */
    private static final String[][] FROM = {
            {"world.blockShadows", PATHS, "shadowyness_percent"}, {"world.pathsOnly", PATHS, "only_affect_path_blocks"},
            {"world.exactPaths", PATHS, "vanilla_path_block_lighting"}};

    static void use(Map<String, Option<?>> options, JsonObject saved) {
        Map<String, JsonObject> files = new HashMap<>();
        for (String[] from : FROM) {
            if (saved.has(from[0])) continue;
            JsonElement value = files.computeIfAbsent(from[1], f -> {
                JsonObject o = Settings.read(FabricLoader.getInstance().getConfigDir().resolve(f));
                return o == null ? new JsonObject() : o;
            });
            for (int i = 2; i < from.length && value != null; i++) value = value instanceof JsonObject o ? o.get(from[i]) : null;
            if (value != null) options.get(from[0]).fromJson(value);
        }
    }
}
