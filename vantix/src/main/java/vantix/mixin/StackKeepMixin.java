package vantix.mixin;

import net.minecraft.client.Minecraft;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.RenderStack;

/** See {@link RenderStack}. */
@Mixin(Minecraft.class)
public abstract class StackKeepMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$keep(CallbackInfo ci) { RenderStack.keep(MemoryStack.stackGet()); }
}
