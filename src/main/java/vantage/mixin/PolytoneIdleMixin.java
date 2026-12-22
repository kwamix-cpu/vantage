package vantage.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Polytone works out its coloured light around you every frame, even when no resource pack has any, which halves FPS on
 * some computers. This leaves it off until a pack with Polytone files is on.
 */
@Pseudo
@Mixin(targets = "net.mehvahdjukaar.polytone.content.shaders.voxel.VoxelVolumeManager", remap = false)
public abstract class PolytoneIdleMixin {
    @Unique private boolean vantage$used;
    @Unique private long vantage$checked;

    @Inject(method = "isSupportedByGpu", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$onlyWhenUsed(CallbackInfoReturnable<Boolean> cir) {
        long now = System.nanoTime();
        if (vantage$checked == 0 || now - vantage$checked > 5_000_000_000L) {
            vantage$checked = now;
            vantage$used = !Minecraft.getInstance().getResourceManager().listResources("polytone", id -> true).isEmpty();
        }
        if (!vantage$used) cir.setReturnValue(false);
    }
}
