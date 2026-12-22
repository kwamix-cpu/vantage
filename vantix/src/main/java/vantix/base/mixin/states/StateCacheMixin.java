package vantix.base.mixin.states;

import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.memory.ShapePool;
import vantix.memory.Shared;

@Mixin(targets = "net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase$Cache")
public abstract class StateCacheMixin {
    @Mutable @Shadow @Final public VoxelShape collisionShape;
    @Mutable @Shadow @Final private boolean[] faceSturdy;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$once(CallbackInfo ci) {
        collisionShape = ShapePool.of(collisionShape);
        faceSturdy = Shared.flags(faceSturdy);
    }
}
