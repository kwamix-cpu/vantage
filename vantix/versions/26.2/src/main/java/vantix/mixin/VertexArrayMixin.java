package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

/** How corners are laid out in memory is mostly the same as for the last draw, and needn't be looked up by its content. */
@Mixin(targets = {"com.mojang.blaze3d.opengl.VertexArrayCache$Separate", "com.mojang.blaze3d.opengl.VertexArrayCache$Emulated"})
public abstract class VertexArrayMixin {
    @Unique private VertexFormat @Nullable [] vantix$layout;
    @Unique private @Nullable Object vantix$array;

    @WrapOperation(method = "bindVertexArray", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object vantix$last(Map<?, ?> all, Object key, Operation<Object> find, VertexFormat[] layout) {
        if (layout == vantix$layout && vantix$array != null) return vantix$array;
        vantix$layout = layout;
        return vantix$array = find.call(all, key);
    }
}
