package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Moving textures take their next step at the start of the frame after a tick, so the frame that already has the tick to do isn't the slow one. */
@Mixin(Minecraft.class)
public abstract class TextureTurnMixin {
    @Shadow public abstract TextureManager getTextureManager();

    @Unique private boolean vantix$due;

    @Inject(method = "runTick", at = @At("HEAD"))
    private void vantix$step(CallbackInfo ci) {
        if (!vantix$due) return;
        vantix$due = false;
        getTextureManager().tick();
    }

    @WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureManager;tick()V"))
    private void vantix$later(TextureManager all, Operation<Void> step) {
        if (vantix$due) step.call(all); // a second tick in one frame
        vantix$due = true;
    }
}
