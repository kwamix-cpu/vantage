package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The two sets of debug shapes, twelve lists in all, were made new in every frame though they're nearly always empty. Empty ones are used again. */
@Mixin(LevelRenderer.class)
public abstract class GizmoKeepMixin {
    @Unique private final DrawableGizmoPrimitives[] vantix$kept = new DrawableGizmoPrimitives[2];
    @Unique private int vantix$turn;

    // asked for twice a frame: the usual shapes, then the ones on top
    @WrapOperation(method = "finalizeGizmoCollection", at = @At(value = "NEW", target = "()Lnet/minecraft/client/renderer/gizmos/DrawableGizmoPrimitives;"))
    private DrawableGizmoPrimitives vantix$again(Operation<DrawableGizmoPrimitives> make) {
        int i = vantix$turn ^= 1;
        DrawableGizmoPrimitives d = vantix$kept[i];
        if (d == null || !d.isEmpty) vantix$kept[i] = d = make.call();
        return d;
    }
}
