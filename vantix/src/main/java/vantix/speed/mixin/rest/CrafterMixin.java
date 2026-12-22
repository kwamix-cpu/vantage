package vantix.speed.mixin.rest;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Rests;

/** A crafter that isn't crafting. */
@Mixin(CrafterBlockEntity.class)
abstract class CrafterMixin {
    @Shadow private int craftingTicksRemaining;

    @Inject(method = "serverTick", at = @At("RETURN"))
    private static void vantix$done(CallbackInfo ci, @Local(argsOnly = true) CrafterBlockEntity entity) {
        if (((CrafterMixin) (Object) entity).craftingTicksRemaining <= 0) ((Rests) entity).vantix$rest();
    }

    @Inject(method = "setCraftingTicksRemaining", at = @At("RETURN"))
    private void vantix$starts(CallbackInfo ci) { ((Rests) this).vantix$wake(); }
}
