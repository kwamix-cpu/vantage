package vantix.speed.mixin.blocks;

import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Stamped;

@Mixin(BlockEntity.class)
abstract class StampMixin implements Stamped {
    @Unique private int vantix$stamp;

    @Override public int vantix$stamp() { return vantix$stamp; }

    @Override public void vantix$touch() { vantix$stamp++; }

    @Inject(method = "setChanged()V", at = @At("HEAD"))
    private void vantix$changed(CallbackInfo ci) { vantix$stamp++; }
}
