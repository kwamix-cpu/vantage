package vantix.mixin;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.still.Shaders;

/** The shine of enchanted things is drawn over them, so it can't be seen in their shadow. */
@Mixin(ItemStack.class)
public abstract class ShadowGlintMixin {
    @Inject(method = "hasFoil", at = @At("HEAD"), cancellable = true)
    private void vantix$noShine(CallbackInfoReturnable<Boolean> cir) { if (Shaders.plainShadows()) cir.setReturnValue(false); }
}
