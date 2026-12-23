package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Nearly every draw is white, isn't moved and leaves its texture where it is, and made three new objects to say so. */
@Mixin(RenderType.class)
public abstract class PlainTextureMixin {
    @Unique private static final Matrix4f vantix$still = new Matrix4f();
    @Unique private static final Vector4f vantix$white = new Vector4f(1, 1, 1, 1);
    @Unique private static final Vector3f vantix$here = new Vector3f();

    @WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/TextureTransform;getMatrix()Lorg/joml/Matrix4f;"))
    private Matrix4f vantix$same(TextureTransform t, Operation<Matrix4f> make) { return t == TextureTransform.DEFAULT_TEXTURING ? vantix$still : make.call(t); }

    @WrapOperation(method = "draw", at = @At(value = "NEW", target = "(FFFF)Lorg/joml/Vector4f;"), require = 0)
    private Vector4f vantix$colour(float r, float g, float b, float a, Operation<Vector4f> make) {
        return r == 1 && g == 1 && b == 1 && a == 1 ? vantix$white : make.call(r, g, b, a);
    }

    @WrapOperation(method = "draw", at = @At(value = "NEW", target = "()Lorg/joml/Vector3f;"), require = 0)
    private Vector3f vantix$place(Operation<Vector3f> make) { return vantix$here; }
}
