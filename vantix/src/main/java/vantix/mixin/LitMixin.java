package vantix.mixin;

import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.draw.Lit;

@Mixin(BlockEntity.class)
public abstract class LitMixin implements Lit {
    @Unique private Light vantix$light, vantix$both;

    @Override public Light vantix$light() { return vantix$light == null ? vantix$light = new Light() : vantix$light; }

    @Override public Light vantix$both() { return vantix$both == null ? vantix$both = new Light() : vantix$both; }
}
