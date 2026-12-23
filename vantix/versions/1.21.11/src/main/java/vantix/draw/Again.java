package vantix.draw;

import com.mojang.blaze3d.opengl.GlDevice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.RenderPipelines;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ways of drawing that were first met while playing, from mods or from Vantix. When packs are loaded again the game gets
 * its own ready and leaves these until they're needed, each with a stutter; here they are got ready along with the rest.
 */
public final class Again {
    private Again() {}

    /** More than this is something that makes new ones all the time. */
    private static final int MOST = 256;

    private static List<RenderPipeline> met = List.of();

    @SuppressWarnings("unchecked")
    private static Map<RenderPipeline, ?> ready() {
        var device = RenderSystem.getDevice();
        if (device instanceof GlDevice gl) return gl.pipelineCache;
        // The other way of drawing isn't the game's own, so its class isn't known here.
        try {
            Field cache = device.getClass().getDeclaredField("pipelineCache");
            cache.setAccessible(true);
            return (Map<RenderPipeline, ?>) cache.get(device);
        } catch (ReflectiveOperationException | ClassCastException e) {
            return Map.of();
        }
    }

    /** Before the old ones are thrown away. */
    public static void remember() {
        Set<RenderPipeline> own = new HashSet<>(RenderPipelines.getStaticPipelines());
        List<RenderPipeline> others = new ArrayList<>();
        for (RenderPipeline way : ready().keySet()) if (!own.contains(way)) others.add(way);
        met = others.size() > MOST ? List.of() : others;
    }

    public static List<RenderPipeline> take() {
        List<RenderPipeline> all = met;
        met = List.of();
        return all;
    }
}
