package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormatElement;
import java.util.IdentityHashMap;
import java.util.Map;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Every new list of corners looks up by name what a corner holds. Each layout is looked up once here. */
@Mixin(BufferBuilder.class)
public abstract class FormatPartsMixin {
    @Shadow @Final private static String[] elementNames;

    /** Replaced whole when a layout is added, so chunk threads can read it without waiting. */
    @Unique private static volatile Map<VertexFormat, VertexFormatElement[]> vantix$known = new IdentityHashMap<>();

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/vertex/VertexFormat;getElement(Ljava/lang/String;)Lcom/mojang/renderpearl/api/vertex/VertexFormatElement;"))
    private VertexFormatElement vantix$part(VertexFormat format, String name, Operation<VertexFormatElement> look, @Local(ordinal = 1) int i) {
        VertexFormatElement[] parts = vantix$known.get(format);
        if (parts == null) parts = vantix$learn(format);
        return i >= 0 && i < parts.length && elementNames[i] == name ? parts[i] : look.call(format, name);
    }

    @Unique private static synchronized VertexFormatElement[] vantix$learn(VertexFormat format) {
        VertexFormatElement[] parts = new VertexFormatElement[elementNames.length];
        for (int i = 0; i < parts.length; i++) parts[i] = format.getElement(elementNames[i]);
        Map<VertexFormat, VertexFormatElement[]> more = vantix$known.size() > 256 ? new IdentityHashMap<>() : new IdentityHashMap<>(vantix$known);
        more.put(format, parts);
        vantix$known = more;
        return parts;
    }
}
