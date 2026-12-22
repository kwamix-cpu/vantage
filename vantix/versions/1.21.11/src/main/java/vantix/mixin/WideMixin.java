package vantix.mixin;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.look.Wide;

/** The wide-angle view goes on the world, and not on the hand or the screen. */
@Mixin(GameRenderer.class)
public abstract class WideMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private Camera mainCamera;
    @Shadow @Final private CrossFrameResourcePool resourcePool;

    @Shadow private float getFov(Camera camera, float time, boolean world) { throw new AssertionError(); }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V"))
    private void vantix$wide(DeltaTracker time, CallbackInfo ci) {
        if (Wide.on()) Wide.draw(minecraft.getMainRenderTarget(), resourcePool, (float) Math.tan(Math.toRadians(getFov(mainCamera, time.getGameTimeDeltaPartialTick(true), true) / 2)));
    }
}
