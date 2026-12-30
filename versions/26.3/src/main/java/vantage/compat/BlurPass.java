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
                Map<Identifier, RenderTarget> kept = draw(name, pool);
                if (kept == null) continue;
                if (name.equals("blur_frames") || name.equals("motion_blur")) show(kept, mc.gameRenderer.mainRenderTarget());
                else if (name.equals("blur_even")) showEven(kept, mc.gameRenderer.mainRenderTarget(), pool);
            }
        } catch (Throwable t) {
            failed = true; // not again every frame
            vantage.Vantage.LOG.warn("Motion blur doesn't work here", t);
        }
    }

    /** Runs one post effect with this frame's numbers. The pictures it keeps, or null when it isn't there. */
    private static Map<Identifier, RenderTarget> draw(String name, GraphicsResourceAllocator pool) {
        Minecraft mc = Minecraft.getInstance();
        PostChain chain = mc.getShaderManager().getPostChain(Mc.id(name), LevelTargetBundle.MAIN_TARGETS);
        if (chain == null) return null;
        for (PostPass pass : ((PostChainAccessor) chain).vantage$passes()) {
            Map<String, GpuBuffer> uniforms = ((PostPassAccessor) pass).vantage$uniforms();
            GpuBuffer was = uniforms.get("BlurConfig");
            if (was == null || was == settings) continue;
            uniforms.put("BlurConfig", settings);
            if (!was.isClosed()) was.close(); // the one made from the json file
        }
        chain.process(mc.gameRenderer.mainRenderTarget(), pool);
        return ((PostChainAccessor) chain).vantage$kept();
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

    /**
     * The same for OV3. First this frame is put away for the next ones: at a normal frame rate as a copy of the screen, and only
     * when more frames have to go in one picture it's blended into it. A picture that's full then moves up one place.
     */
    private static void showEven(Map<Identifier, RenderTarget> kept, RenderTarget screen, GraphicsResourceAllocator pool) {
        RenderTarget blended = kept.get(FILLING.withPath("blended")), filling = kept.get(FILLING);
        if (blended == null || filling == null) return;
        if (MotionBlur.gathers()) {
            if (gathering != null) trade(gathering, FILLING, kept, FILLING);
            gathering = draw("blur_gather", pool);
            if (gathering != null) trade(gathering, NEXT, kept, FILLING);
        } else {
            copy(screen, filling);
        }
        copy(blended, screen);
        if (!MotionBlur.packed()) return;
        String[] places = {"filling", "third", "second", "first"};   // the oldest one is filled anew
        for (int i = 0; i < 3; i++) trade(kept, FILLING.withPath(places[i]), kept, FILLING.withPath(places[i + 1]));
    }

    private static final Identifier FILLING = Identifier.withDefaultNamespace("filling"), NEXT = Identifier.withDefaultNamespace("next");
    private static Map<Identifier, RenderTarget> gathering;

    private static void copy(RenderTarget from, RenderTarget to) {
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(from.getColorTexture(), to.getColorTexture(), 0, 0, 0, 0, 0, to.width, to.height);
    }

    /** Swaps two pictures, so that each one always belongs to one effect only. */
    private static void trade(Map<Identifier, RenderTarget> one, Identifier a, Map<Identifier, RenderTarget> two, Identifier b) {
        RenderTarget x = one.get(a), y = two.get(b);
        if (x == null || y == null) return;
        one.put(a, y);
        two.put(b, x);
    }
}
