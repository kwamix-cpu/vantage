package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** To see who holds its lead, the game looks for entity number 0 in the world for every mob, twice a frame. Without a number there's nothing to look for. */
@Mixin(EntityRenderer.class)
public abstract class LeashMixin {
    @WrapOperation(method = {"shouldRender", "extractRenderState"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Leashable;getLeashHolder()Lnet/minecraft/world/entity/Entity;"))
    private Entity vantix$holder(Leashable mob, Operation<Entity> look) {
        Leashable.LeashData lead = mob.getLeashData();
        if (lead == null) return mob instanceof Entity ? null : look.call(mob);
        return lead.delayedLeashHolderId == 0 ? lead.leashHolder : look.call(mob);
    }
}
