package vantix.mixin;

import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.still.Still;

/** Room on every block entity for the Vantix buffer it is in. */
@Mixin(BlockEntity.class)
public abstract class StillHolderMixin implements Still.Holder {
    @Unique private Still.@Nullable Mesh vantix$mesh;

    @Override public Still.@Nullable Mesh vantix$mesh() { return vantix$mesh; }
    @Override public void vantix$mesh(Still.@Nullable Mesh mesh) { vantix$mesh = mesh; }
}
