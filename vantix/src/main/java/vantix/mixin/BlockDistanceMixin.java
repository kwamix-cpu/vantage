package vantix.mixin;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whether a chest or sign is near enough to draw, worked out without a new object for each of them in every frame. */
@Mixin(BlockEntityRenderer.class)
public interface BlockDistanceMixin {
    @Shadow int getViewDistance();

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void vantix$near(BlockEntity block, Vec3 camera, CallbackInfoReturnable<Boolean> cir) {
        BlockPos p = block.getBlockPos();
        double x = p.getX() + 0.5 - camera.x, y = p.getY() + 0.5 - camera.y, z = p.getZ() + 0.5 - camera.z, far = getViewDistance();
        cir.setReturnValue(x * x + y * y + z * z < far * far);
    }
}
