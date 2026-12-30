package vantage.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import vantage.mixin.PostChainAccessor;
import vantage.mixin.PostPassAccessor;
import vantage.tweaks.MotionBlur;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;

/** Runs the motion blur shaders (post_effect/) over the world, with the numbers {@link MotionBlur} has for this frame. */
public final class BlurPass {
    /** What Minecraft clears the depth to before it draws your hand. */
    private static final float EMPTY = 0;

    private BlurPass() {}

    /** The numbers for the shaders, shared by all of them. A resource reload closes it along with the shaders. */
    private static GpuBuffer settings;
    private static final ByteBuffer DATA = ByteBuffer.allocateDirect(MotionBlur.NUMBERS * 4).order(ByteOrder.nativeOrder());
    private static boolean failed;

    public static void run(GraphicsResourceAllocator pool) {
        if (failed) return;
        try {
            Minecraft mc = Minecraft.getInstance();
            float[] numbers = MotionBlur.frame(mc.gameRenderer.mainCamera().rotation(), EMPTY);
            if (numbers == null) return;
            for (int i = 0; i < numbers.length; i++) DATA.putFloat(i * 4, numbers[i]);
            if (settings == null || settings.isClosed()) {
                settings = RenderSystem.getDevice().createBuffer(() -> "Vantage motion blur", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, DATA);
            } else {
                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(settings.slice(), DATA);
            }
            for (String name : MotionBlur.shaders()) {
                PostChain chain = mc.getShaderManager().getPostChain(Mc.id(name), LevelTargetBundle.MAIN_TARGETS);
                if (chain == null) continue;
                for (PostPass pass : ((PostChainAccessor) chain).vantage$passes()) {
                    Map<String, GpuBuffer> uniforms = ((PostPassAccessor) pass).vantage$uniforms();
                    GpuBuffer was = uniforms.get("BlurConfig");
                    if (was == null || was == settings) continue;
                    uniforms.put("BlurConfig", settings);
                    if (!was.isClosed()) was.close(); // the one made from the json file
                }
                chain.process(mc.gameRenderer.mainRenderTarget(), pool);
                if (name.equals("blur_frames")) show(((PostChainAccessor) chain).vantage$kept(), mc.gameRenderer.mainRenderTarget());
            }
        } catch (Throwable t) {
            failed = true; // not again every frame
            vantage.Vantage.LOG.warn("Motion blur doesn't work here", t);
        }
    }

    /** Puts the picture just made on the screen, and keeps it as the old one for the next frame by trading places. */
    private static void show(Map<Identifier, RenderTarget> kept, RenderTarget screen) {
        Identifier next = Identifier.withDefaultNamespace("next"), history = Identifier.withDefaultNamespace("history");
        RenderTarget made = kept.get(next), old = kept.get(history);
        if (made == null || old == null) return;
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(made.getColorTexture(), screen.getColorTexture(), 0, 0, 0, 0, 0, screen.width, screen.height);
        kept.put(next, old);
        kept.put(history, made);
    }
}
