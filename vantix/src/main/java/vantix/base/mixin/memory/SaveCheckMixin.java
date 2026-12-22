package vantix.base.mixin.memory;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.types.Type;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skips a check for the game's developers: for every kind of mob and block it asks the converter for older saves whether
 * it knows them, only to log it if not. That alone would set the converter up at every start.
 */
@Mixin(Util.class)
abstract class SaveCheckMixin {
    @Inject(method = "fetchChoiceType", at = @At("HEAD"), cancellable = true)
    private static void vantix$skip(DSL.TypeReference kind, String name, CallbackInfoReturnable<Type<?>> cir) {
        cir.setReturnValue(null);
    }
}
