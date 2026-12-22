package vantix.speed.mixin.look;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A world has the same border object for as long as it's open, so it isn't looked up in the save data each time. */
@Mixin(ServerLevel.class)
abstract class BorderMixin {
    @Unique private WorldBorder vantix$border;

    @Inject(method = "getWorldBorder", at = @At("HEAD"), cancellable = true)
    private void vantix$same(CallbackInfoReturnable<WorldBorder> ci) {
        if (vantix$border != null) ci.setReturnValue(vantix$border);
    }

    @Inject(method = "getWorldBorder", at = @At("RETURN"))
    private void vantix$keep(CallbackInfoReturnable<WorldBorder> ci) { vantix$border = ci.getReturnValue(); }
}
