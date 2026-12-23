package vantix.draw;

import com.mojang.blaze3d.opengl.GlDevice;
import com.mojang.blaze3d.vulkan.VulkanDevice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.RenderPipelines;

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

    private static Map<RenderPipeline, ?> ready() {
        var backend = RenderSystem.getDevice().backend;
        if (backend instanceof GlDevice gl) return gl.pipelineCache;
        return backend instanceof VulkanDevice vulkan ? vulkan.pipelineCache : Map.of();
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
