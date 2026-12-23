package vantix.mixin.with.cwb;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Overlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import vantix.perf.Cubes;

@Mixin(Minecraft.class)
public abstract class CubesLoadedMixin {
    @Inject(method = "setOverlay", at = @At("RETURN"))
    private void vantix$loaded(Overlay overlay, CallbackInfo ci) { if (overlay == null) Cubes.loaded(); }
}
