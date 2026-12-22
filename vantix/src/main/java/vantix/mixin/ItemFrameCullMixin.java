package vantix.mixin;

import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.perf.Performance;

/** Items and maps in frames seen from behind or far away aren't drawn (Performance page, 1.3.6-beta.22). */
@Mixin(ItemFrameRenderer.class)
public abstract class ItemFrameCullMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void vantix$cullFrame(ItemFrame frame, ItemFrameRenderState state, float partialTicks, CallbackInfo ci) {
        Performance.trimFrame(frame, state);
    }

    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/decoration/ItemFrame;D)Z", at = @At("HEAD"), cancellable = true)
    private void vantix$name(ItemFrame frame, double distance, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (!vantix.config.Looks.Things.FRAME_NAMES.on()) cir.setReturnValue(false);
    }
}
