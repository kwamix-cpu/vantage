package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** After every frame the game lets other programs go first, which can cost a whole turn of the processor. */
@Mixin(Minecraft.class)
public abstract class NoYieldMixin {
    @WrapWithCondition(method = "runTick", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;yield()V"))
    private boolean vantix$stay() { return false; }
}
