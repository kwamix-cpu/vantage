package vantix.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.terrain.Tints;

@Mixin(ClientLevel.class)
public abstract class TintsMixin {
    @Inject(method = "calculateBlockTint", at = @At("HEAD"), cancellable = true)
    private void vantix$layer(BlockPos pos, ColorResolver what, CallbackInfoReturnable<Integer> cir) {
        int reach = Minecraft.getInstance().options.biomeBlendRadius().get();
        if (reach <= 0) return;
        int color = Tints.at((Level) (Object) this, pos, what, reach);
        if (color != 0) cir.setReturnValue(color);
    }

    @Inject(method = {"onChunkLoaded", "clearTintCaches"}, at = @At("HEAD"))
    private void vantix$forget(CallbackInfo ci) { Tints.forget(); }
}
