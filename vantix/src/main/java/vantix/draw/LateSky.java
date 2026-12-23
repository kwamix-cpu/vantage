package vantix.draw;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import vantix.compat.FarView;
import vantix.still.Shaders;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The sky is drawn after the ground instead of before it, so what the ground hides is never worked out. For that the
 * whole sky is put as far away as anything can be, by changing how the world is put on the screen and nothing else:
 * the sky's own shaders stay as the game or a pack made them.
 */
public final class LateSky {
    private LateSky() {}

    /** These draw a sky of their own, or things behind the ground, and count on the game's order. */
    private static final boolean OTHERS = Set.of("nuit", "cirrus", "atmospherics", "skyboxify", "optiboxes", "vitrail", "immersivevfx",
            "overflowanimations", "fabricskyboxes", "distanthorizons", "voxy").stream().anyMatch(FabricLoader.getInstance()::isModLoaded);

    /** The shaders the sky is drawn with, and whether each puts things on the screen the usual way. */
    private static final Set<String> NAMES = Set.of("sky", "stars", "position_color", "position_tex");
    private static final Map<String, Boolean> PLAIN = new ConcurrentHashMap<>();
    private static final String USUAL = "gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);";

    private static final Matrix4f view = new Matrix4f();
    private static @Nullable Object from;
    private static @Nullable Runnable waiting;
    private static boolean drawing;

    /** What the sky is to be drawn into, where the game has something open for that already. */
    public static @Nullable Object into;

    /** A shader was read, from the game or a pack. */
    public static void read(Identifier file, String text) {
        String path = file.getPath();
        if (!file.getNamespace().equals("minecraft") || !path.startsWith("shaders/core/")) return;
        String name = path.substring(13);
        int dot = name.lastIndexOf('.');
        if (dot < 0 || !NAMES.contains(name.substring(0, dot))) return;
        PLAIN.put(name, name.endsWith(".vsh") ? text.contains(USUAL) && !text.contains("inverse(")
                : !text.contains("ProjMat") && !text.contains("gl_FragDepth"));
    }

    /** At the start of a world's picture. */
    public static void start(Matrix4fc projection) {
        view.set(projection);
        from = RenderSystem.getProjectionMatrixBuffer();
        waiting = null;
    }

    /** Keeps the sky for later, if it can be drawn then. */
    public static boolean keep(DimensionType.Skybox kind, Runnable sky) {
        if (OTHERS || kind != DimensionType.Skybox.OVERWORLD || from != RenderSystem.getProjectionMatrixBuffer()
                || PLAIN.size() < NAMES.size() * 2 || PLAIN.containsValue(false) || Shaders.inUse()) return false;
        FarView.set(view);
        waiting = sky;
        return true;
    }

    /** The ground is there: draws the sky around it. */
    public static void draw() {
        Runnable sky = waiting;
        if (sky == null) return;
        waiting = null;
        var fog = RenderSystem.getShaderFog();
        RenderSystem.backupProjectionMatrix();
        FarView.use();
        drawing = true;
        try {
            sky.run();
        } finally {
            drawing = false;
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.setShaderFog(fog);
        }
    }

    public static boolean waiting() { return waiting != null; }

    public static boolean drawing() { return drawing; }
}
