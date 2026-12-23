package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.state.gui.GlyphRenderState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The letters of a menu share one matrix to work with, instead of a new one for each letter. */
@Mixin(GlyphRenderState.class)
public abstract class MenuGlyphMixin {
    @Unique private static final Matrix4f vantix$work = new Matrix4f();

    @WrapOperation(method = "buildVertices", at = @At(value = "NEW", target = "()Lorg/joml/Matrix4f;"))
    private Matrix4f vantix$matrix(Operation<Matrix4f> make) { return vantix$work.identity(); }
}
