package vantix.base.mixin.memory;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the thread that draws go before the world's own, see {@link WorkerPriorityMixin}. */
@Mixin(IntegratedServer.class)
abstract class ServerPriorityMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$after(CallbackInfo ci, @Local(argsOnly = true) Thread server) {
        server.setPriority(Thread.NORM_PRIORITY - 1);
    }
}
