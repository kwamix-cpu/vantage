package vantix.look;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import vantix.config.IntOption;
import vantix.config.Looks;

/** Changes the fog the game worked out to what you picked, by moving where it starts and ends. */
public final class Fogs {
    private Fogs() {}

    private static final int UPRIGHT = 1, ROUND = 2, FLAT = 3;
    /** Farther than anything that's drawn. */
    private static final float NEVER = 1e9f;

    /** The settings in use where you are. */
    public static Looks.Fog here() {
        var level = Minecraft.getInstance().level;
        return level == null || !Looks.Fog.BY_PLACE.on() ? Looks.Fog.ALL : Looks.Fog.place(level.dimension().identifier().toString());
    }

    /**
     * Flat fog needs the distance straight ahead, which the game's shaders don't work out, so they're changed while they
     * are read. That's for all dimensions at once; in those with another shape it's off.
     */
    public static boolean flat() { return Looks.Fog.BY_PLACE.on() ? here().shape.i() == FLAT : Looks.Fog.ALL.shape.i() == FLAT; }

    public static void change(FogData fog, Camera camera) {
        IntOption hides = hides(camera);
        if (hides != null) {
            if (hides.i() != 0 && fair()) hide(fog, hides.i() == hides.max ? NEVER : hides.i());
            return;
        }
        Looks.Fog here = here();
        int chunks = here.distance.i();
        float start = here.start.pct();
        if (chunks != 0) {
            fog.environmentalStart = fog.environmentalEnd = NEVER;
            boolean none = chunks == here.distance.max;
            fog.renderDistanceEnd = none ? NEVER : chunks * 16;
            fog.renderDistanceStart = none ? NEVER : fog.renderDistanceEnd - Math.clamp(fog.renderDistanceEnd / 10, 4, 64);
        } else if (fog.environmentalStart > 0) fog.environmentalStart *= start;
        fog.renderDistanceStart *= start;
        fog.cloudEnd *= here.clouds.pct();
        shape(fog, here.shape.i());
    }

    /** The game measures one of its two fogs around you and the other sideways, so either can be made the other. */
    private static void shape(FogData fog, int shape) {
        if (shape == UPRIGHT && fog.environmentalEnd < fog.renderDistanceEnd) {
            fog.renderDistanceStart = fog.environmentalStart;
            fog.renderDistanceEnd = fog.environmentalEnd;
            fog.environmentalStart = fog.environmentalEnd = NEVER;
        } else if (shape == ROUND) {
            if (fog.renderDistanceEnd <= fog.environmentalEnd) {
                fog.environmentalStart = fog.renderDistanceStart;
                fog.environmentalEnd = fog.renderDistanceEnd;
            }
            fog.renderDistanceStart = fog.renderDistanceEnd = NEVER;
        }
    }

    private static void hide(FogData fog, float blocks) {
        fog.environmentalStart = blocks == NEVER ? NEVER : fog.environmentalEnd > 0 ? blocks * fog.environmentalStart / fog.environmentalEnd : 0;
        fog.environmentalEnd = fog.skyEnd = fog.cloudEnd = blocks;
    }

    /** The setting for the fog you're in, in the order the game looks for it, or null out in the open. */
    private static IntOption hides(Camera camera) {
        FogType in = camera.getFluidInCamera();
        if (in == FogType.LAVA) return Looks.Fog.LAVA;
        if (in == FogType.POWDER_SNOW) return Looks.Fog.SNOW;
        if (camera.entity() instanceof LivingEntity e) {
            if (e.hasEffect(MobEffects.BLINDNESS)) return Looks.Fog.BLINDNESS;
            if (e.hasEffect(MobEffects.DARKNESS)) return Looks.Fog.DARKNESS;
        }
        return in == FogType.WATER ? Looks.Fog.WATER : null;
    }

    /** Seeing through blindness or lava is cheating against others, so it's for worlds of your own, or shared ones with cheats. */
    private static boolean fair() {
        if (!Looks.Fog.BLINDING_ON.on()) return false;
        var world = Minecraft.getInstance().getSingleplayerServer();
        return world != null && (!world.isPublished() || world.getWorldData().isAllowCommands());
    }

    /** A vertex shader that measures fog straight ahead: how far that is comes with the position of a point on screen. */
    public static String flat(String path, String source) {
        if (source == null || path.contains("cloud") || path.endsWith("sky") || path.endsWith("/position")) return source;
        return source.replaceAll("fog_(?:spherical|cylindrical)_distance\\(\\w+\\)", "gl_Position.w")
                .replace("getFragDistance(position)", "vec2(-(u_ModelViewMatrix * vec4(position, 1.0)).z)");
    }

    /** Whether shaders are to be changed for smooth fog. Sodium's own can't be, and its world would stand out. */
    public static boolean smooth() { return Looks.Fog.SMOOTH.on() && !SODIUM; }

    private static final boolean SODIUM = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium");

    /** A shader whose fog grows slowly at both ends. It starts and is full where it was, so nothing more or less is seen. */
    public static String smooth(String source) {
        if (source == null) return null;
        var main = java.util.regex.Pattern.compile("(?m)^\\s*void\\s+main\\s*\\(").matcher(source);
        if (!main.find() || !source.substring(main.start()).contains("apply_fog(")) return source;
        return source.substring(0, main.start()) + """
                float vantix_ramp(float far, float start, float end) {
                    if (far <= start) return 0.0;
                    if (far >= end) return 1.0;
                    float t = (far - start) / (end - start);
                    return t * t * (3.0 - 2.0 * t);
                }
                vec4 vantix_fog(vec4 color, float around, float across, float start, float end, float farStart, float farEnd, vec4 fog) {
                    return vec4(mix(color.rgb, fog.rgb, max(vantix_ramp(around, start, end), vantix_ramp(across, farStart, farEnd)) * fog.a), color.a);
                }
                #define apply_fog vantix_fog
                """ + source.substring(main.start());
    }
}
