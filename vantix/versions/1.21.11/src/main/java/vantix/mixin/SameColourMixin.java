package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.DynamicUniforms;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** What a draw says about its colour, place and texture is copied before it's sent. Usual values need no copy of their own. */
@Mixin(DynamicUniforms.class)
public abstract class SameColourMixin {
    @Unique private static final Vector4f vantix$white = new Vector4f(1, 1, 1, 1);
    @Unique private static final Vector3f vantix$here = new Vector3f();
    @Unique private static final Matrix4f vantix$still = new Matrix4f();

    @WrapOperation(method = "writeTransform", at = @At(value = "NEW", target = "(Lorg/joml/Vector4fc;)Lorg/joml/Vector4f;"))
    private Vector4f vantix$colour(Vector4fc c, Operation<Vector4f> copy) { return c.equals(1, 1, 1, 1) ? vantix$white : copy.call(c); }

    @WrapOperation(method = "writeTransform", at = @At(value = "NEW", target = "(Lorg/joml/Vector3fc;)Lorg/joml/Vector3f;"))
    private Vector3f vantix$place(Vector3fc p, Operation<Vector3f> copy) { return p.equals(0, 0, 0) ? vantix$here : copy.call(p); }

    @WrapOperation(method = "writeTransform", at = @At(value = "NEW", ordinal = 1, target = "(Lorg/joml/Matrix4fc;)Lorg/joml/Matrix4f;"))
    private Matrix4f vantix$texture(Matrix4fc m, Operation<Matrix4f> copy) { return (m.properties() & Matrix4fc.PROPERTY_IDENTITY) != 0 ? vantix$still : copy.call(m); }
}
