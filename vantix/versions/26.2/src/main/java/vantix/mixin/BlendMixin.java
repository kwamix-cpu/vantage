package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.opengl.GlStateManager;
import org.lwjgl.opengl.GL33C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.still.Shaders;

/**
 * When several pictures are drawn at once each can mix colors or not. The game keeps note of each but always switches
 * all of them, so the notes go wrong. Shader packs count on that, and get the game's way.
 */
@Mixin(GlStateManager.class)
public abstract class BlendMixin {
    @Unique private static final int vantix$BLEND = 3042;
    /** One bit for each picture that's known to be as noted. */
    @Unique private static int vantix$right;

    @Unique
    private static boolean vantix$one(int picture, boolean on) {
        GlStateManager.BooleanState note = GlStateManager.BLEND[picture].mode;
        if (Shaders.inUse()) {
            // Whatever is noted, the next switch has to happen.
            if (vantix$right != 0) note.enabled = !on;
            vantix$right = 0;
            return false;
        }
        int bit = 1 << picture;
        if ((vantix$right & bit) != 0 && note.enabled == on) return true;
        vantix$right |= bit;
        note.enabled = on;
        if (on) GL33C.glEnablei(vantix$BLEND, picture);
        else GL33C.glDisablei(vantix$BLEND, picture);
        return true;
    }

    @WrapMethod(method = "_enableBlend")
    private static void vantix$on(int picture, Operation<Void> all) { if (!vantix$one(picture, true)) all.call(picture); }

    @WrapMethod(method = "_disableBlend")
    private static void vantix$off(int picture, Operation<Void> all) { if (!vantix$one(picture, false)) all.call(picture); }
}
