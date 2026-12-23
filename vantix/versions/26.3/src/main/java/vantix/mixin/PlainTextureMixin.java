package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Nearly every draw leaves its texture where it is, and made a new matrix to say so. */
@Mixin(RenderType.class)
public abstract class PlainTextureMixin {
    @Unique private static final Matrix4f vantix$still = new Matrix4f();

    @WrapOperation(method = "writeDynamicTransforms", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/TextureTransform;createMatrix()Lorg/joml/Matrix4f;"))
    private Matrix4f vantix$same(TextureTransform t, Operation<Matrix4f> make) { return t == TextureTransform.DEFAULT_TEXTURING ? vantix$still : make.call(t); }
}
