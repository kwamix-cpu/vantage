package vantix.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.fabricmc.loader.api.FabricLoader;

import java.util.HashMap;
import java.util.Map;

/**
 * Settings that belonged to a mod packed in Vantix until Vantix did the same itself. The first time, they keep the value
 * they had in that mod's file.
 */
final class Before {
    private Before() {}

    private static final String PATHS = "sodium-shadowy-path-blocks-options.json", EXTRA = "sodium-extra-options.json", JOINED = "continuity.json";

    /** Vantix's option, the file it was in, and its names there from the outside in. */
    private static final String[][] FROM = {
            {"world.blockShadows", PATHS, "shadowyness_percent"}, {"world.pathsOnly", PATHS, "only_affect_path_blocks"},
            {"world.exactPaths", PATHS, "vanilla_path_block_lighting"},
            {"world.connected", JOINED, "connected_textures"}, {"world.glowing", JOINED, "emissive_textures"},
            {"look.moving", EXTRA, "animation_settings", "animation"},
            {"look.movingWater", EXTRA, "animation_settings", "water"},
            {"look.movingLava", EXTRA, "animation_settings", "lava"},
            {"look.movingFire", EXTRA, "animation_settings", "fire"},
            {"look.movingPortal", EXTRA, "animation_settings", "portal"},
            {"look.movingSculk", EXTRA, "animation_settings", "sculk_sensor"},
            {"look.movingBlocks", EXTRA, "animation_settings", "block_animations"},
            {"look.particles", EXTRA, "particle_settings", "particles"},
            {"look.particlesRain", EXTRA, "particle_settings", "rain_splash"},
            {"look.particlesBreak", EXTRA, "particle_settings", "block_break"},
            {"look.particlesBreaking", EXTRA, "particle_settings", "block_breaking"},
            {"look.sky", EXTRA, "detail_settings", "sky"},
            {"look.sun", EXTRA, "detail_settings", "sun"},
            {"look.moon", EXTRA, "detail_settings", "moon"},
            {"look.stars", EXTRA, "detail_settings", "stars"},
            {"look.weather", EXTRA, "detail_settings", "rain_snow"},
            {"look.biomeColors", EXTRA, "detail_settings", "biome_colors"},
            {"look.skyColors", EXTRA, "detail_settings", "sky_colors"},
            {"look.fogByPlace", EXTRA, "render_settings", "fog_settings", "multi_dimension_fog_control"},
            {"look.fogBlindingOn", EXTRA, "render_settings", "fog_settings", "protected_gameplay", "enabled_when_allowed"},
            {"look.fogBlindness", EXTRA, "render_settings", "fog_settings", "protected_gameplay", "blindness_distance_blocks"},
            {"look.fogDarkness", EXTRA, "render_settings", "fog_settings", "protected_gameplay", "darkness_distance_blocks"},
            {"look.fogLava", EXTRA, "render_settings", "fog_settings", "protected_gameplay", "lava_distance_blocks"},
            {"look.fogPowderSnow", EXTRA, "render_settings", "fog_settings", "protected_gameplay", "powder_snow_distance_blocks"},
            {"look.fogWater", EXTRA, "render_settings", "fog_settings", "protected_gameplay", "water_distance_blocks"},
            {"look.fog.all", EXTRA, "render_settings", "fog_settings", "atmospheric", "distance_chunks"},
            {"look.fogStart.all", EXTRA, "render_settings", "fog_settings", "atmospheric", "start_percent"},
            {"look.fogShape.all", EXTRA, "render_settings", "fog_settings", "atmospheric", "shape_mode"},
            {"look.fogClouds.all", EXTRA, "render_settings", "fog_settings", "atmospheric", "cloud_fog_percent"},
            {"look.frames", EXTRA, "render_settings", "item_frame"},
            {"look.stands", EXTRA, "render_settings", "armor_stand"},
            {"look.paintings", EXTRA, "render_settings", "painting"},
            {"look.pistons", EXTRA, "render_settings", "piston"},
            {"look.beams", EXTRA, "render_settings", "beacon_beam"},
            {"look.shortBeams", EXTRA, "render_settings", "limit_beacon_beam_height"},
            {"look.books", EXTRA, "render_settings", "enchanting_table_book"},
            {"look.frameNames", EXTRA, "render_settings", "item_frame_name_tag"},
            {"look.playerNames", EXTRA, "render_settings", "player_name_tag"},
            {"look.light", EXTRA, "render_settings", "light_updates"},
            {"look.cloudHeightOn", EXTRA, "extra_settings", "cloud_height_override"},
            {"look.cloudHeight", EXTRA, "extra_settings", "cloud_height"},
            {"look.fps", EXTRA, "extra_settings", "show_fps"},
            {"look.fpsMore", EXTRA, "extra_settings", "show_f_p_s_extended"},
            {"look.coords", EXTRA, "extra_settings", "show_coords"},
            {"look.corner", EXTRA, "extra_settings", "overlay_corner"},
            {"look.cornerText", EXTRA, "extra_settings", "text_contrast"},
            {"look.toasts", EXTRA, "extra_settings", "toasts"},
            {"look.toastAdvancements", EXTRA, "extra_settings", "advancement_toast"},
            {"look.toastRecipes", EXTRA, "extra_settings", "recipe_toast"},
            {"look.toastSystem", EXTRA, "extra_settings", "system_toast"},
            {"look.toastTutorial", EXTRA, "extra_settings", "tutorial_toast"},
            {"look.wide", EXTRA, "extra_settings", "panini_projection"},
            {"look.wideStrength", EXTRA, "extra_settings", "panini_projection_strength"},
            {"look.quickSneak", EXTRA, "extra_settings", "instant_sneak"},
            {"look.noEffects", EXTRA, "extra_settings", "prevent_shaders"},
            {"look.steadyF3", EXTRA, "extra_settings", "steady_debug_hud"},
            {"look.f3Ticks", EXTRA, "extra_settings", "steady_debug_hud_refresh_interval"},
            {"look.adaptiveSync", EXTRA, "extra_settings", "use_adaptive_sync"},
            {"look.macHalf", EXTRA, "extra_settings", "reduce_resolution_on_mac"}};

    /** The start of the ids of settings there's one of for each dimension, and what those were called. */
    private static final Map<String, String> BY_PLACE = Map.of("look.fog.", "distance_chunks", "look.fogStart.", "start_percent",
            "look.fogShape.", "shape_mode", "look.fogClouds.", "cloud_fog_percent");

    /** Choices that had another name. */
    private static final Map<String, String> WORDS = Map.of("NONE", "Plain", "CYLINDRICAL", "Upright", "RADIAL", "Round", "PLANAR", "Flat");

    static void use(Map<String, Option<?>> options, JsonObject saved) {
        Map<String, JsonObject> files = new HashMap<>();
        for (String[] from : FROM) use(options.get(from[0]), saved, files, from);
        for (Option<?> o : options.values()) {
            if (o.id.startsWith("look.particle.")) use(o, saved, files, o.id, EXTRA, "particle_settings", "other", o.id.substring(14));
            int place = o.id.indexOf('.', 5) + 1;
            String what = place > 0 ? BY_PLACE.get(o.id.substring(0, place)) : null;
            if (what != null && o.id.indexOf(':') > 0) use(o, saved, files, o.id, EXTRA, "render_settings", "fog_settings", "dimension_overrides", o.id.substring(place), what);
        }
    }

    private static void use(Option<?> o, JsonObject saved, Map<String, JsonObject> files, String... from) {
        if (o == null || saved.has(o.id)) return;
        JsonElement value = files.computeIfAbsent(from[1], f -> {
            JsonObject json = Settings.read(FabricLoader.getInstance().getConfigDir().resolve(f));
            return json == null ? new JsonObject() : json;
        });
        for (int i = 2; i < from.length && value != null; i++) value = value instanceof JsonObject in ? in.get(from[i]) : null;
        if (!(value instanceof JsonPrimitive p)) return;
        if (o instanceof ChoiceOption) p = new JsonPrimitive(WORDS.getOrDefault(p.getAsString(), p.getAsString().replace('_', ' ')));
        // no fog was -1, and is now one past the farthest
        else if (o instanceof IntOption i && o.id.startsWith("look.fog") && p.isNumber() && p.getAsInt() < 0) p = new JsonPrimitive(i.max);
        o.fromJson(p);
    }
}
