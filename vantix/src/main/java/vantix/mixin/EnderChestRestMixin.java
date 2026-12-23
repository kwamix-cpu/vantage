package vantix.mixin;

import net.minecraft.world.level.block.entity.ChestLidController;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.draw.Resting;

@Mixin(EnderChestBlockEntity.class)
public abstract class EnderChestRestMixin implements Resting {
    @Shadow @Final private ChestLidController chestLidController;

    @Override public boolean vantix$resting() { return ((Resting) chestLidController).vantix$resting(); }
}
