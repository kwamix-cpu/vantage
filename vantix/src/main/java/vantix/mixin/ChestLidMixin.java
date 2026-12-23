package vantix.mixin;

import net.minecraft.world.level.block.entity.ChestLidController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.draw.Resting;

@Mixin(ChestLidController.class)
public abstract class ChestLidMixin implements Resting {
    @Shadow private boolean shouldBeOpen;
    @Shadow private float openness;
    @Shadow private float oOpenness;

    @Override public boolean vantix$resting() { return openness == oOpenness && openness == (shouldBeOpen ? 1.0F : 0.0F); }
}
