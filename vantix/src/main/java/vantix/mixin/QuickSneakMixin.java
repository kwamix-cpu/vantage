package vantix.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.config.Looks;

@Mixin(Camera.class)
public abstract class QuickSneakMixin {
    @Shadow private Entity entity;
    @Shadow private float eyeHeight, eyeHeightOld;

    @Inject(method = "tick", at = @At("TAIL"))
    private void vantix$now(CallbackInfo ci) { if (Looks.Screen.QUICK_SNEAK.on() && entity != null) eyeHeight = eyeHeightOld = entity.getEyeHeight(); }
}
