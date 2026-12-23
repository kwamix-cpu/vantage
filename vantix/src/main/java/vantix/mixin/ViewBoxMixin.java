package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.Between;

/** Whether a mob is in view is decided where it's drawn, without a new box for each mob in each frame. */
@Mixin(EntityRenderer.class)
public abstract class ViewBoxMixin {
    @WrapOperation(method = "shouldRender", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/AABB;inflate(D)Lnet/minecraft/world/phys/AABB;"))
    private AABB vantix$drawn(AABB box, double by, Operation<AABB> grow, @Local(argsOnly = true) Entity entity) {
        return RenderSystem.isOnRenderThread() ? Between.grown(entity, box, by) : grow.call(box, by);
    }

    // the box of whoever holds the lead
    @ModifyExpressionValue(method = "shouldRender", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Leashable;getLeashHolder()Lnet/minecraft/world/entity/Entity;"))
    private Entity vantix$holder(Entity holder, @Share("holder") LocalRef<Entity> kept) {
        kept.set(holder);
        return holder;
    }

    @ModifyExpressionValue(method = "shouldRender", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getBoundingBoxForCulling", ordinal = 1))
    private AABB vantix$holderDrawn(AABB box, @Share("holder") LocalRef<Entity> kept) {
        return Between.at(kept.get(), box);
    }
}
