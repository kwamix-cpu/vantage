package vantix.base.mixin.mouse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.input.RawMouse;

/** Turns the player by all waiting mouse movements at once, see {@link RawMouse}. */
@Mixin(MouseHandler.class)
abstract class MouseMoveMixin implements RawMouse.Mover {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private double accumulatedDX, accumulatedDY;

    @Override
    public void vantix$move(double x, double y) {
        if (!minecraft.isWindowActive()) return;
        accumulatedDX += x;
        accumulatedDY += y;
    }

    @Inject(method = "grabMouse", at = @At("HEAD"))
    private void vantix$grab(CallbackInfo ci) {
        RawMouse.grabbed();
    }
}
