package vantage.compat;

import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import vantage.mixin.PostChainAccessor;
import vantage.mixin.PostPassAccessor;
import vantage.tweaks.MotionBlur;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;

/** Runs the motion blur shader (post_effect/motion_blur.json) over the world, telling it how much of the last picture to keep. */
public final class BlurPass {
    private static final int USAGE_UNIFORM = 128, STEPS = 128;

    private BlurPass() {}

    private static PostChain chain;
    /** The shader's settings with each share to keep, made when first needed. They belong to this chain: a resource reload makes a new one. */
    private static GpuBuffer[] settings = new GpuBuffer[STEPS];
    private static boolean failed;

    public static void run(GraphicsResourceAllocator pool) {
        if (failed) return;
        float keep = MotionBlur.keep();
        if (keep < 0) return;
        try {
            Minecraft mc = Minecraft.getInstance();
            PostChain now = mc.getShaderManager().getPostChain(Mc.id("motion_blur"), LevelTargetBundle.MAIN_TARGETS);
            if (now == null) return;
            if (now != chain) {
                for (GpuBuffer b : settings) if (b != null && !b.isClosed()) b.close();
                settings = new GpuBuffer[STEPS];
                chain = now;
            }
            int step = Math.min(STEPS - 1, Math.round(keep * STEPS));
            for (PostPass pass : ((PostChainAccessor) now).vantage$passes()) {
                Map<String, GpuBuffer> uniforms = ((PostPassAccessor) pass).vantage$uniforms();
                GpuBuffer was = uniforms.get("BlurConfig");
                if (was == null) continue;
                if (settings[step] == null) settings[step] = make(step / (float) STEPS);
                uniforms.put("BlurConfig", settings[step]);
                boolean ours = false;
                for (GpuBuffer b : settings) ours |= b == was;
                if (!ours) was.close(); // the one made from the json file
            }
            now.process(mc.gameRenderer.mainRenderTarget(), pool);
        } catch (Throwable t) {
            failed = true; // not again every frame
            vantage.Vantage.LOG.warn("Motion blur doesn't work here", t);
        }
    }

    private static GpuBuffer make(float keep) {
        ByteBuffer data = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());
        data.putFloat(0, keep);
        return RenderSystem.getDevice().createBuffer(() -> "Vantage motion blur", USAGE_UNIFORM, data);
    }
}
