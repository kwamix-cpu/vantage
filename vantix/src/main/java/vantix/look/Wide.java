package vantix.look;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import vantix.compat.WideGpu;
import vantix.config.Looks;
import vantix.mixin.PostChainAccessor;
import vantix.mixin.PostPassAccessor;
import vantix.still.Shaders;

/**
 * Bends the finished picture of the world as if it were on a cylinder (2.0.0-beta.6), so a wide field of view doesn't
 * stretch what's at the sides and shrink what's in the middle.
 */
public final class Wide {
    private Wide() {}

    private static final Identifier ID = Identifier.fromNamespaceAndPath("vantix", "wide");

    private static PostChain setFor;
    private static float up, across, strength;

    public static boolean on() { return Looks.Screen.WIDE.on() && Looks.Screen.WIDE_STRENGTH.i() > 0 && !Shaders.inUse(); }

    /** With the tangent of half the view from top to bottom. */
    public static void draw(RenderTarget world, GraphicsResourceAllocator memory, float newUp) {
        PostChain chain = Minecraft.getInstance().getShaderManager().getPostChain(ID, LevelTargetBundle.MAIN_TARGETS);
        if (chain == null) return;
        float newAcross = newUp * world.width / world.height, d = Looks.Screen.WIDE_STRENGTH.i() / 100f;
        if (chain != setFor || newUp != up || newAcross != across || d != strength) {
            // where the side of the flat picture ends up, which is where the side of the screen has to be
            double edge = Math.cos(Math.atan(newAcross)), fit = (d + 1) / (d + edge) * edge;
            WideGpu.set(((PostPassAccessor) ((PostChainAccessor) chain).vantix$passes().getFirst()).vantix$uniforms(), newAcross, newUp, d, (float) fit);
            setFor = chain;
            up = newUp;
            across = newAcross;
            strength = d;
        }
        chain.process(world, memory);
    }
}
